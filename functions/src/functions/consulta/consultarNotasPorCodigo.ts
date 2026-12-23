import * as logger from "firebase-functions/logger";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";
import { enviarNotificacaoParaUsuario } from "../notificacoes/enviarPush";

const REGION = "us-central1";

interface ConsultaRequest {
  codigoAluno: string;
}

interface DisciplinaComNotasResponse {
  disciplinaId: number;
  codigoUnicoDisciplina: string;
  nomeDisciplina: string;
  professor: string;
  notas: Record<string, string>;
}

interface ConsultaResponse {
  alunoNome: string;
  alunoNumero: number;
  turmaNome: string;
  disciplinas: DisciplinaComNotasResponse[];
}

function normalizarCodigo(codigo: string): string {
  return (codigo || "").replace(/-/g, "").replace(/\s/g, "").toUpperCase();
}

export const consultarNotasPorCodigo = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
  async (request): Promise<ConsultaResponse> => {

    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário fazer login com sua conta Google para consultar notas."
      );
    }

    const uid = request.auth.uid;
    const data = request.data as ConsultaRequest;
    const codigoLimpo = normalizarCodigo(data?.codigoAluno);

    if (codigoLimpo.length !== 10) {
      throw new HttpsError(
        "invalid-argument",
        "O código do aluno deve ter 10 caracteres."
      );
    }

    const db = admin.firestore();

    const indexSnap = await db.collection("alunos_codigo").doc(codigoLimpo).get();
    if (!indexSnap.exists) {
      logger.warn("Tentativa de consulta com código inexistente", { uid, codigoLimpo });
      throw new HttpsError("not-found", "Nenhum aluno encontrado com o código informado.");
    }

    const indexData    = indexSnap.data()!;
    const alunoNome    = (indexData.alunoNome  as string) ?? "";
    const alunoNumero  = (indexData.alunoNumero as number) ?? 0;
    const turmaNome    = (indexData.turmaNome  as string) ?? "";
    const codigoTurma  = (indexData.codigoTurma as string) ?? "";

    if (!alunoNome || !codigoTurma) {
      throw new HttpsError("data-loss", "Os dados do aluno estão incompletos no sistema.");
    }

    const codigoTurmaLimpo  = codigoTurma.replace(/-/g, "");
    const backupCodigoRef   = db.collection("backups_codigo").doc(codigoTurmaLimpo);
    const backupCodigoSnap  = await backupCodigoRef.get();
    const professorUid      = (backupCodigoSnap.data()?.userId as string) ?? null;

    const disciplinasSnap = await backupCodigoRef.collection("disciplinas").get();
    const disciplinasComNotas: DisciplinaComNotasResponse[] = [];
    const alunoRefsParaVincular: FirebaseFirestore.DocumentReference[] = [];

    if (!disciplinasSnap.empty) {
      const formatado = `${codigoLimpo.slice(0, 4)}-${codigoLimpo.slice(4)}`;
      const encontrados = await Promise.all(
        disciplinasSnap.docs.map(async (discDoc) => {
          const alunos = discDoc.ref.collection("alunos");
          const direto = await alunos
            .where("codigoUnicoAluno", "in", [codigoLimpo, formatado])
            .limit(1)
            .get();
          const alunoDoc = !direto.empty
            ? direto.docs[0]
            : (await alunos.get()).docs.find(
                (doc) => normalizarCodigo((doc.data().codigoUnicoAluno as string) ?? "") === codigoLimpo
              );
          return { discDoc, alunoDoc };
        })
      );

      for (const { discDoc, alunoDoc } of encontrados) {
        const discData       = discDoc.data();
        const nomeDisciplina = (discData.nome as string) ?? "";
        const codigoDisc     = (discData.codigoUnico as string) ?? discDoc.id;

        if (!alunoDoc) continue;

        alunoRefsParaVincular.push(alunoDoc.ref);

        if (professorUid) {
          const alunoRefPrivado = db
            .collection("backups").doc(professorUid)
            .collection("turmas").doc(codigoTurmaLimpo)
            .collection("disciplinas").doc(normalizarCodigo(codigoDisc))
            .collection("alunos").doc(codigoLimpo);
          alunoRefsParaVincular.push(alunoRefPrivado);
        }

        const alunoData = alunoDoc.data();
        const notasRaw  = (alunoData.notas as Record<string, unknown>) ?? {};
        const notas: Record<string, string> = {};

        for (const [campo, valor] of Object.entries(notasRaw)) {
          if (valor !== null && valor !== undefined && String(valor).length > 0) {
            // Normaliza a chave para o padrão "campo_X" caso tenha sido gravada sem o prefixo
            const campoChave = campo.startsWith("campo_") ? campo : `campo_${campo}`;
            notas[campoChave] = String(valor);
          }
        }

        disciplinasComNotas.push({
          disciplinaId: disciplinasComNotas.length,
          codigoUnicoDisciplina: normalizarCodigo(codigoDisc),
          nomeDisciplina,
          professor: (discData.professorNome as string) ?? "Não informado",
          notas,
        });
      }
    }

    // Salva ou atualiza o vínculo permanente do encarregado SEMPRE
    let primeiraVinculacao = false;
    try {
      const vinculoRef = db
        .collection("alunos_vinculados")
        .doc(uid)
        .collection("filhos")
        .doc(codigoLimpo);

      const vinculoExistenteSnap = await vinculoRef.get();
      primeiraVinculacao = !vinculoExistenteSnap.exists;

      const batch = db.batch();

      batch.set(
        vinculoRef,
        {
          alunoNome,
          alunoNumero,
          turmaNome,
          codigoTurma,
          codigoAluno: codigoLimpo,
          vinculadoEm: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      for (const alunoRef of alunoRefsParaVincular) {
        batch.set(
          alunoRef,
          {
            encarregadosVinculados: admin.firestore.FieldValue.arrayUnion(uid),
          },
          { merge: true }
        );
      }

      if (primeiraVinculacao) {
        const notifRef = db.collection("notificacoesAluno").doc();
        batch.set(notifRef, {
          uid,
          codigoAluno: codigoLimpo,
          codigoTurma: codigoTurmaLimpo,
          turmaNome,
          disciplina: disciplinasComNotas.length > 0 ? "Boletim de Notas" : "Vínculo de Aluno",
          professorNome: "Sistema Pauta",
          tipo: "NOTA_LANCADA",
          valorNota: "",
          lida: false,
          timestamp: admin.firestore.FieldValue.serverTimestamp(),
        });
      }

      await batch.commit();
    } catch (err) {
      logger.error("Falha ao salvar vínculo (não bloqueante)", { uid, codigoLimpo, err });
    }

    if (professorUid && primeiraVinculacao) {
      await enviarNotificacaoParaUsuario(
        professorUid,
        "Novo encarregado vinculado",
        `${alunoNome} (Nº ${alunoNumero}) foi consultado pela primeira vez por um encarregado.`,
        { tipo: "primeira_consulta", turmaNome, alunoNome }
      );
    }

    logger.info("Consulta de notas realizada", { uid, codigoLimpo, turmaNome, totalDisciplinas: disciplinasComNotas.length });

    return { alunoNome, alunoNumero, turmaNome, disciplinas: disciplinasComNotas };
  }
);

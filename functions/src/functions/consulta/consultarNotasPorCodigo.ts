import * as logger from "firebase-functions/logger";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";
import { enviarNotificacaoParaUsuario } from "../notificacoes/enviarPush";

const REGION           = "us-central1";
const LIMITE_TENTATIVAS = 10;
const JANELA_MINUTOS    = 60;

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

async function verificarRateLimit(db: FirebaseFirestore.Firestore, uid: string): Promise<void> {
  const ref = db.collection("rate_limits").doc(uid);

  await db.runTransaction(async (tx) => {
    const snap   = await tx.get(ref);
    const agora  = Date.now();
    const janelaMs = JANELA_MINUTOS * 60 * 1000;

    if (!snap.exists) {
      tx.set(ref, { tentativas: 1, inicioJanela: agora });
      return;
    }

    const dados       = snap.data()!;
    const inicioJanela = dados.inicioJanela as number;
    const tentativas   = dados.tentativas  as number;

    if (agora - inicioJanela > janelaMs) {
      tx.set(ref, { tentativas: 1, inicioJanela: agora });
      return;
    }

    if (tentativas >= LIMITE_TENTATIVAS) {
      throw new HttpsError(
        "resource-exhausted",
        `Muitas tentativas. Tente novamente em ${JANELA_MINUTOS} minutos.`
      );
    }

    tx.update(ref, { tentativas: tentativas + 1 });
  });
}


export const consultarNotasPorCodigo = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
  async (request): Promise<ConsultaResponse> => {

    logger.info("AUTH", request.auth);
    logger.info("APPCHECK", request.app);

    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário fazer login com sua conta Google para consultar notas."
      );
    }

    const uid = request.auth.uid;
    const data       = request.data as ConsultaRequest;
    const codigoLimpo = normalizarCodigo(data?.codigoAluno);

    if (codigoLimpo.length !== 10) {
      throw new HttpsError(
        "invalid-argument",
        "O código do aluno deve ter 10 caracteres."
      );
    }

    const db = admin.firestore();
    await verificarRateLimit(db, uid);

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
    if (disciplinasSnap.empty) {
      throw new HttpsError("not-found", "As notas desta turma não estão disponíveis no momento.");
    }

    const disciplinasComNotas: DisciplinaComNotasResponse[] = [];
    // Guarda a referência do documento do aluno em CADA disciplina onde ele
    // aparece — normalmente uma só, mas o aluno pode ter sido lançado em
    // mais de uma (ex.: duplicidade histórica). Precisamos adicionar o uid
    // do encarregado a todas, para lancarNotasIndividuais achar o vínculo
    // não importa por qual disciplina a nota é lançada.
    //
    // IMPORTANTE: o dado do aluno existe em DUAS árvores espelhadas
    // (ver criarBackupTurma.ts — alunoRef vs alunoCodigoRef, escritos
    // juntos em todo backup):
    //   - backups_codigo/{codigoTurma}/disciplinas/{disc}/alunos/{aluno}
    //     → árvore pública, é a que este endpoint está lendo aqui embaixo
    //       (backupCodigoRef), sem precisar do uid do professor.
    //   - backups/{professorUid}/turmas/{codigoTurma}/disciplinas/{disc}/alunos/{aluno}
    //     → árvore privada do professor. É esta que lancarNotasIndividuais
    //       lê para decidir quem notificar (ver comentário lá).
    // Gravar o arrayUnion só na primeira deixa o array sempre vazio do
    // lado que importa para a notificação — era exatamente o bug: o
    // encarregado se vinculava, mas lancarNotasIndividuais nunca via o
    // uid. Por isso guardamos aqui as refs das DUAS árvores para cada
    // aluno encontrado.
    const alunoRefsParaVincular: FirebaseFirestore.DocumentReference[] = [];

    for (const discDoc of disciplinasSnap.docs) {
      const discData       = discDoc.data();
      const nomeDisciplina = (discData.nome as string) ?? "";
      const codigoDisc     = (discData.codigoUnico as string) ?? discDoc.id;

      const alunosSnap = await discDoc.ref.collection("alunos").get();
      const alunoDoc   = alunosSnap.docs.find((doc) => {
        const codigoSalvo = (doc.data().codigoUnicoAluno as string) ?? "";
        return normalizarCodigo(codigoSalvo) === codigoLimpo;
      });

      if (!alunoDoc) continue;

      alunoRefsParaVincular.push(alunoDoc.ref);

      // Espelho privado — só é possível montar a ref se soubermos o
      // professorUid (já lido acima) e o código do aluno seja o mesmo
      // usado como id do documento nas duas árvores.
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
          notas[campo] = String(valor);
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

    if (disciplinasComNotas.length === 0) {
      throw new HttpsError("not-found", "Este aluno não foi encontrado nas disciplinas da turma.");
    }

    // Salva (ou actualiza) o vínculo permanente do encarregado
    //
    // ANTES: só gravava em alunos_vinculados/{uid}/filhos/{código}. Para
    // notificar em lancarNotasIndividuais, era preciso uma query
    // collectionGroup("filhos").where("codigoTurma", ...) — que exige um
    // índice composto dedicado, cobra 1 leitura por vínculo encontrado, e
    // escala pior conforme o número de encarregados no sistema cresce.
    //
    // AGORA: além do registro em alunos_vinculados (mantido — alimenta a
    // tela "meus filhos vinculados" do encarregado, via
    // listarFilhosVinculados), o uid também é adicionado a um array
    // encarregadosVinculados diretamente no(s) documento(s) do aluno. Isso
    // transforma a notificação num lookup direto: lancarNotasIndividuais
    // já lê o documento do aluno de qualquer forma (para o diff de notas),
    // então os uids vêm de graça, sem nenhuma query nem índice adicional.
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

      await batch.commit();
    } catch (err) {
      logger.error("Falha ao salvar vínculo (não bloqueante)", { uid, codigoLimpo, err });
    }

    // Notifica o professor apenas na primeira vinculação deste encarregado
    if (professorUid && primeiraVinculacao) {
      await enviarNotificacaoParaUsuario(
        professorUid,
        "Novo encarregado vinculado",
        `${alunoNome} (Nº ${alunoNumero}) foi consultado pela primeira vez por um encarregado.`,
        { tipo: "primeira_consulta", turmaNome, alunoNome }
      );
    }

    logger.info("Consulta de notas realizada", { uid, codigoLimpo, turmaNome });

    return { alunoNome, alunoNumero, turmaNome, disciplinas: disciplinasComNotas };
  }
);

import * as logger from "firebase-functions/logger";
import * as crypto from "crypto";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";
import { enviarNotificacaoParaVarios } from "../notificacoes/enviarPush";

const CHARS  = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const REGION = "us-central1";

// ─────────────────────────────────────────────────────────────────
//  Rótulos de campo — mesmo layout usado no NotaScreen.kt
//  (ROTULOS_TRIMESTRE = ["1ºACS","2ºACS","3ºACS","MACS","AT","MT"]).
//  Se esse array mudar no Android, replicar aqui também.
// ─────────────────────────────────────────────────────────────────
const ROTULOS_CAMPO = ["1ª ACS", "2ª ACS", "3ª ACS", "MACS", "AT", "MT"];

function decodificarCampo(campo: number): string {
  if (!Number.isFinite(campo) || campo < 0) return `campo ${campo}`;
  const trimestre = Math.floor(campo / 6) + 1;
  const posicao = campo % 6;
  const rotulo = ROTULOS_CAMPO[posicao] ?? `campo ${posicao}`;
  return `${rotulo} do ${trimestre}º trimestre`;
}

// ─────────────────────────────────────────────────────────────────
//  Tipos de entrada
//
//  O Android chama isto com um lote pequeno de notas alteradas numa
//  sessão de edição (ex: ao sair do NotaScreen), não uma por chamada.
//  Todas as notas de uma mesma chamada pertencem à mesma turma/disciplina,
//  mas podem ser de alunos diferentes.
// ─────────────────────────────────────────────────────────────────

interface NotaIndividualInput {
  alunoId: number;
  alunoNome: string;
  campo: number;           // índice 0-17, mesmo esquema do NotasStore
  valorAntigo: string;     // referência do cliente — NÃO é usado para o diff
                            // (ver nota abaixo); serve só de contexto/log se precisar depurar.
  valorNovo: string;       // "" se foi apagado
}

interface LancarNotasRequest {
  turmaId: number;
  turmaNome: string;
  disciplinaId: number;
  disciplinaNome: string;
  professorNome: string;
  notas: NotaIndividualInput[];
}

interface LancarNotasResponse {
  totalGravadas: number;
  totalNotificadas: number;
}

function gerarCodigoUnicoAluno(turmaId: number, alunoId: number): string {
  const seed = `ALUNO-${turmaId}-${alunoId}-PAUTAA`;
  const hash = crypto.createHash("sha256").update(seed).digest();
  let codigo = "";
  for (let i = 0; i < 6; i++) codigo += CHARS[hash[i] % CHARS.length];
  return `${codigo.slice(0, 3)}-${codigo.slice(3, 6)}`;
}

function validarPayload(data: LancarNotasRequest): string | null {
  if (!data || typeof data !== "object") return "Payload ausente ou inválido";
  if (typeof data.turmaId !== "number") return "turmaId inválido";
  if (typeof data.disciplinaId !== "number") return "disciplinaId inválido";
  if (!Array.isArray(data.notas) || data.notas.length === 0)
    return "Nenhuma nota para lançar";
  if (data.notas.length > 100) return "Lote grande demais (máx. 100 notas por chamada)";
  for (const n of data.notas) {
    if (typeof n.alunoId !== "number" || typeof n.campo !== "number")
      return "Nota com alunoId/campo inválido";
  }
  return null;
}

function tipoAlteracao(
  antigo: string,
  novo: string
): "NOTA_LANCADA" | "NOTA_ALTERADA" | "NOTA_DELETADA" {
  return antigo === "" ? "NOTA_LANCADA" : novo === "" ? "NOTA_DELETADA" : "NOTA_ALTERADA";
}

function textoAcao(tipo: ReturnType<typeof tipoAlteracao>): string {
  switch (tipo) {
    case "NOTA_LANCADA":  return "lançou nota de";
    case "NOTA_ALTERADA": return "atualizou a nota de";
    case "NOTA_DELETADA": return "removeu a nota de";
  }
}

// ─────────────────────────────────────────────────────────────────
//  Função principal
// ─────────────────────────────────────────────────────────────────

export const lancarNotasIndividuais = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
  async (request): Promise<LancarNotasResponse> => {
    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para lançar notas."
      );
    }

    const userId = request.auth.uid;
    const data = request.data as LancarNotasRequest;

    const erroValidacao = validarPayload(data);
    if (erroValidacao) throw new HttpsError("invalid-argument", erroValidacao);

    const { turmaId, turmaNome, disciplinaId, disciplinaNome, professorNome, notas } = data;
    const db = admin.firestore();

    const turmaRef = db
      .collection("backups")
      .doc(userId)
      .collection("turmas")
      .doc(String(turmaId));

    const discRef = turmaRef.collection("disciplinas").doc(String(disciplinaId));

    // ── Agrupa notas por aluno (várias notas do mesmo aluno numa só escrita) ──
    const porAluno = new Map<number, { alunoNome: string; notas: NotaIndividualInput[] }>();
    for (const n of notas) {
      const entry = porAluno.get(n.alunoId) ?? { alunoNome: n.alunoNome, notas: [] };
      entry.notas.push(n);
      porAluno.set(n.alunoId, entry);
    }
    const alunoIds = Array.from(porAluno.keys());

    // ── Lê o código da turma (precisa já existir — vem do backup completo) ──
    const turmaSnap = await turmaRef.get();
    if (!turmaSnap.exists) {
      throw new HttpsError(
        "failed-precondition",
        "Esta turma ainda não tem backup. Faça um backup completo primeiro."
      );
    }
    const codigoTurma = turmaSnap.data()?.codigoUnico as string | undefined;
    if (!codigoTurma) {
      throw new HttpsError("failed-precondition", "Turma sem código único gerado.");
    }
    const codigoTurmaLimpo = codigoTurma.replace("-", "");

    const codigoTurmaLimpoRef = db.collection("backups_codigo").doc(codigoTurmaLimpo);
    const discCodigoRef = codigoTurmaLimpoRef.collection("disciplinas").doc(String(disciplinaId));
    const alunoRefs = new Map(
      alunoIds.map((id) => [id, discRef.collection("alunos").doc(String(id))])
    );
    const snaps = await Promise.all(alunoIds.map((id) => alunoRefs.get(id)!.get()));
    const snapPorAluno = new Map(alunoIds.map((id, i) => [id, snaps[i]]));

    let batch = db.batch();
    let opsNoBatch = 0;
    const batches: FirebaseFirestore.WriteBatch[] = [batch];
    function proximaOperacao(fn: (b: FirebaseFirestore.WriteBatch) => void) {
      if (opsNoBatch >= 500) {
        batch = db.batch();
        batches.push(batch);
        opsNoBatch = 0;
      }
      fn(batch);
      opsNoBatch++;
    }

    const timestampAgora = admin.firestore.FieldValue.serverTimestamp();

    interface NotaParaNotificar {
      campo: number;
      valorNovo: string;
      tipo: ReturnType<typeof tipoAlteracao>;
    }
    // codigoAluno (limpo) -> { uid do dono do backup não é necessário aqui,
    // só precisamos do codigoAluno para achar os encarregados depois }
    const alteracoesPorCodigoAluno = new Map<string, NotaParaNotificar[]>();

    let totalGravadas = 0;

    for (const [alunoId, entry] of porAluno.entries()) {
      const snap = snapPorAluno.get(alunoId)!;
      const dadosAntigos = snap.exists ? snap.data() ?? {} : {};
      const notasAntigas = (dadosAntigos.notas as Record<string, string>) ?? {};

      const codigoAluno = snap.exists
        ? ((dadosAntigos.codigoUnicoAluno as string | undefined) ??
           gerarCodigoUnicoAluno(turmaId, alunoId))
        : gerarCodigoUnicoAluno(turmaId, alunoId);

      // Merge das notas novas por cima das antigas (não sobrescreve o resto do aluno)
      const notasAtualizadas: Record<string, string> = { ...notasAntigas };
      const alteracoesDesteAluno: NotaParaNotificar[] = [];

      for (const n of entry.notas) {
        const chave = String(n.campo);
        // Diff feito contra o que está gravado no Firestore agora, não contra
        // n.valorAntigo — se o cliente estiver com cache desatualizado (ex:
        // outro dispositivo editou entretanto), confiamos na fonte real.
        const valorAntigoReal = notasAntigas[chave] ?? "";
        if (valorAntigoReal === n.valorNovo) continue; // nada mudou de facto

        notasAtualizadas[chave] = n.valorNovo;
        totalGravadas++;

        alteracoesDesteAluno.push({
          campo: n.campo,
          valorNovo: n.valorNovo,
          tipo: tipoAlteracao(valorAntigoReal, n.valorNovo),
        });
      }

      if (alteracoesDesteAluno.length === 0) continue;

      const alunoRef = alunoRefs.get(alunoId)!;
      proximaOperacao((b) =>
        b.set(
          alunoRef,
          {
            nome: entry.alunoNome || dadosAntigos.nome || "",
            codigoUnicoAluno: codigoAluno,
            notas: notasAtualizadas,
            ultimaAtualizacao: timestampAgora,
          },
          { merge: true }
        )
      );

      // Espelha também na coleção pública por código (mesma lógica do backup completo)
      const alunoCodigoRef = discCodigoRef.collection("alunos").doc(String(alunoId));
      proximaOperacao((b) =>
        b.set(
          alunoCodigoRef,
          {
            nome: entry.alunoNome || dadosAntigos.nome || "",
            codigoUnicoAluno: codigoAluno,
            notas: notasAtualizadas,
            ultimaAtualizacao: timestampAgora,
          },
          { merge: true }
        )
      );

      const codigoLimpoAluno = codigoAluno.replace("-", "");
      alteracoesPorCodigoAluno.set(codigoLimpoAluno, alteracoesDesteAluno);
    }

    if (totalGravadas === 0) {
      return { totalGravadas: 0, totalNotificadas: 0 };
    }

    try {
      for (const b of batches) await b.commit();
    } catch (err) {
      logger.error("Erro ao gravar notas individuais", { userId, turmaId, disciplinaId, err });
      throw new HttpsError("internal", "Falha ao salvar as notas. Tente novamente.");
    }

    logger.info("Notas individuais lançadas", {
      userId, turmaId, disciplinaId, totalGravadas,
    });

    // ── Notifica encarregados — uma notificação específica por nota ──
    let totalNotificadas = 0;
    try {
      const vinculosSnap = await db
        .collectionGroup("filhos")
        .where("codigoTurma", "==", codigoTurma)
        .get();

      const uidsPorCodigoAluno = new Map<string, string[]>();
      for (const doc of vinculosSnap.docs) {
        const codigoAlunoVinculo = (doc.data().codigoAluno as string) ?? doc.id;
        if (alteracoesPorCodigoAluno.has(codigoAlunoVinculo)) {
          const uid = doc.ref.parent.parent!.id;
          const lista = uidsPorCodigoAluno.get(codigoAlunoVinculo) ?? [];
          lista.push(uid);
          uidsPorCodigoAluno.set(codigoAlunoVinculo, lista);
        }
      }

      let notifBatch = db.batch();
      let notifOps = 0;
      const notifBatches: FirebaseFirestore.WriteBatch[] = [notifBatch];
      function proximaNotifOp(fn: (b: FirebaseFirestore.WriteBatch) => void) {
        if (notifOps >= 500) {
          notifBatch = db.batch();
          notifBatches.push(notifBatch);
          notifOps = 0;
        }
        fn(notifBatch);
        notifOps++;
      }

      for (const [codigoAluno, alteracoes] of alteracoesPorCodigoAluno.entries()) {
        const uids = uidsPorCodigoAluno.get(codigoAluno);
        if (!uids || uids.length === 0) continue;

        for (const uid of uids) {
          for (const alt of alteracoes) {
            const notifRef = db.collection("notificacoesAluno").doc();
            proximaNotifOp((b) =>
              b.set(notifRef, {
                uid,
                codigoAluno,
                codigoTurma,
                turmaNome: turmaNome ?? "",
                disciplina: disciplinaNome ?? "",
                professorNome: professorNome ?? "",
                campo: alt.campo,
                tipo: alt.tipo,
                valorNota: alt.valorNovo,
                lida: false,
                timestamp: timestampAgora,
              })
            );
            totalNotificadas++;
          }
        }
      }

      if (totalNotificadas > 0) {
        for (const b of notifBatches) await b.commit();
      }

      // Push — uma mensagem por aluno, listando cada nota alterada dele.
      const envios = Array.from(alteracoesPorCodigoAluno.entries()).map(
        async ([codigoAluno, alteracoes]) => {
          const uids = uidsPorCodigoAluno.get(codigoAluno);
          if (!uids || uids.length === 0) return;

          const quem = professorNome
            ? `Prof. ${professorNome} (${disciplinaNome})`
            : disciplinaNome;

          const resumo = alteracoes
            .map((alt) => {
              const campoTxt = decodificarCampo(alt.campo);
              const acao = textoAcao(alt.tipo);

              return alt.tipo === "NOTA_DELETADA"
                ? `${acao} ${campoTxt}`
                : `${acao} ${campoTxt}: ${alt.valorNovo}`;
            })
            .join("; ");

          // Define o título da notificação conforme o tipo da alteração
          const tipos = [...new Set(alteracoes.map((a) => a.tipo))];

          let titulo = "Notas atualizadas";
          let tipoPush = "NOTAS_ATUALIZADAS";

          if (tipos.length === 1) {
            switch (tipos[0]) {
              case "NOTA_LANCADA":
                titulo = "Lançamento de notas";
                tipoPush = "NOTA_LANCADA";
                break;

              case "NOTA_ALTERADA":
                titulo = "Notas alteradas";
                tipoPush = "NOTA_ALTERADA";
                break;

              case "NOTA_DELETADA":
                titulo = "Notas removidas";
                tipoPush = "NOTA_DELETADA";
                break;
            }
          }

          await enviarNotificacaoParaVarios(
            uids,
            titulo,
            `${quem} ${resumo}.`,
            {
              tipo: tipoPush,
              turmaNome: turmaNome ?? "",
              codigoTurma,
              codigoAluno,
              disciplina: disciplinaNome ?? "",
            }
          );
        }
      );
      await Promise.all(envios);
    } catch (err) {
      logger.error("Falha ao notificar encarregados (não bloqueante)", {
        turmaId, disciplinaId, err,
      });
    }

    return { totalGravadas, totalNotificadas };
  }
);

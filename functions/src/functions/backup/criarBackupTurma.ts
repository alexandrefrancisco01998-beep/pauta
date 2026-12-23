import * as logger from "firebase-functions/logger";
import * as crypto from "crypto";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";
import { getDatabase } from "firebase-admin/database";
import { enviarNotificacaoParaVarios } from "../notificacoes/enviarPush";

const CHARS  = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const REGION = "us-central1";

interface AlunoInput {
  id: number;
  nome: string;
  genero: string;
  idade: number;
  numero: number;
  temDeficiencia: boolean;
  tipoDeficiencia: string;
  ehOrfao: boolean;
  tipoOrfao: string;
  notas: Record<string, string>;
  codigoUnico?: string;
}

interface DisciplinaInput {
  id: number;
  nome: string;
  professorNome: string;
  nomecarga: string;
  descricao: string;
  alunos: AlunoInput[];
  codigoUnico?: string;
}

interface TurmaInput {
  id: number;
  nome: string;
  descricao: string;
  classe: string;
  diretor: string;
  cor: string;
  codigoUnico?: string;
}

interface CriarBackupRequest {
  turma: TurmaInput;
  disciplinas: DisciplinaInput[];
}

interface AlunoRespostaCodigo {
  id: number;
  codigoUnico: string;
}

interface DisciplinaRespostaCodigo {
  id: number;
  codigoUnico: string;
  alunos: AlunoRespostaCodigo[];
}

interface CriarBackupResponse {
  codigoTurma: string;
  totalAlunos: number;
  totalDisciplinas: number;
  totalNotas: number;
  disciplinas: DisciplinaRespostaCodigo[];
}

async function gerarCodigoSemColisao(
  db: FirebaseFirestore.Firestore,
  colecao: string,
  gerar: () => string,
  maxTentativas = 5
): Promise<string> {
  for (let tentativa = 0; tentativa < maxTentativas; tentativa++) {
    const codigo = gerar();
    const codigoLimpo = limparCodigo(codigo);
    const snap = await db.collection(colecao).doc(codigoLimpo).get();
    if (!snap.exists) return codigo;
    logger.info("Colisão de código, tentando novamente", { colecao, tentativa, codigoLimpo });
  }
  throw new HttpsError(
    "internal",
    "Não foi possível gerar um código único. Tente novamente."
  );
}

function gerarCodigoUnicoTurmaAleatorio(): string {
  const bytes = crypto.randomBytes(8);
  let codigo = "";
  for (let i = 0; i < 8; i++) codigo += CHARS[bytes[i] % CHARS.length];
  return `${codigo.slice(0, 4)}-${codigo.slice(4, 8)}`;
}

function gerarCodigoUnicoDisciplinaAleatorio(): string {
  const bytes = crypto.randomBytes(8);
  let codigo = "";
  for (let i = 0; i < 8; i++) codigo += CHARS[bytes[i] % CHARS.length];
  return `${codigo.slice(0, 4)}-${codigo.slice(4, 8)}`;
}

function gerarCodigoUnicoAlunoAleatorio(): string {
  const bytes = crypto.randomBytes(10);
  let codigo = "";
  for (let i = 0; i < 10; i++) codigo += CHARS[bytes[i] % CHARS.length];
  return `${codigo.slice(0, 4)}-${codigo.slice(4, 10)}`;
}

function limparCodigo(codigo: string): string {
  return codigo.replace(/-/g, "").toUpperCase();
}

function validarPayload(data: CriarBackupRequest): string | null {
  if (!data || typeof data !== "object") return "Payload ausente ou inválido";
  if (!data.turma || typeof data.turma.id !== "number") return "Dados da turma inválidos";
  if (!Array.isArray(data.disciplinas) || data.disciplinas.length === 0)
    return "A turma precisa ter ao menos uma disciplina";
  for (const disc of data.disciplinas) {
    if (!Array.isArray(disc.alunos)) return `Disciplina '${disc.nome}' sem lista de alunos`;
  }
  return null;
}

export const criarBackupTurma = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
  async (request): Promise<CriarBackupResponse> => {

    logger.info("AUTH", request.auth);
    logger.info("APPCHECK", request.app);

    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para fazer backup."
      );
    }

    const userId = request.auth.uid;
    const data   = request.data as CriarBackupRequest;

    const erroValidacao = validarPayload(data);
    if (erroValidacao) throw new HttpsError("invalid-argument", erroValidacao);

    const { turma, disciplinas } = data;
    const db = admin.firestore();

    const turmasCollection = db.collection("backups").doc(userId).collection("turmas");

    let codigoTurma: string | undefined = data.turma.codigoUnico?.trim() || undefined;
    let turmaRef: FirebaseFirestore.DocumentReference;
    let documentoJaExistia = false;

    if (codigoTurma) {
      turmaRef = turmasCollection.doc(limparCodigo(codigoTurma));
      const snap = await turmaRef.get();
      documentoJaExistia = snap.exists;
    } else {
      const refLegada = turmasCollection.doc(String(turma.id));
      const snapLegada = await refLegada.get();
      const codigoLegado = snapLegada.exists
        ? (snapLegada.data()?.codigoUnico as string | undefined)
        : undefined;

      if (snapLegada.exists && codigoLegado) {
        logger.info("Migrando documento legado (chave turma.id) para chave por código", {
          userId, turmaIdLegado: turma.id, codigoLegado,
        });
        codigoTurma = codigoLegado;
        turmaRef = turmasCollection.doc(limparCodigo(codigoLegado));
        const snapNova = await turmaRef.get();
        documentoJaExistia = snapNova.exists;
      } else {
        const candidatasSnap = await turmasCollection
          .where("nome", "==", turma.nome ?? "")
          .where("classe", "==", turma.classe ?? "")
          .where("diretor", "==", turma.diretor ?? "")
          .limit(1)
          .get();

        const candidata = candidatasSnap.docs[0];
        const codigoCandidata = candidata?.data()?.codigoUnico as string | undefined;

        if (candidata && codigoCandidata) {
          logger.warn(
            "codigoUnico ausente no payload e sem chave legada — recuperado por " +
            "nome+classe+diretor. Provável reinstalação/limpeza de dados do app " +
            "após a turma já ter migrado para a chave nova.",
            { userId, turmaIdRecebido: turma.id, codigoRecuperado: codigoCandidata }
          );
          codigoTurma = codigoCandidata;
          turmaRef = candidata.ref;
          documentoJaExistia = true;
        } else {
          codigoTurma = gerarCodigoUnicoTurmaAleatorio();
          turmaRef = turmasCollection.doc(limparCodigo(codigoTurma));
          documentoJaExistia = false;
        }
      }
    }

    const codigoTurmaLimpo = limparCodigo(codigoTurma);

    interface DisciplinaResolvida {
      input: DisciplinaInput;
      ref: FirebaseFirestore.DocumentReference;
      codigoRef: FirebaseFirestore.DocumentReference;
      codigo: string;
    }

    const disciplinasResolvidas: DisciplinaResolvida[] = [];
    for (const disc of disciplinas) {
      let codigo = disc.codigoUnico?.trim() || undefined;

      if (!codigo) {
        const candidataSnap = await turmaRef
          .collection("disciplinas")
          .where("nome", "==", disc.nome ?? "")
          .limit(1)
          .get();
        const codigoCandidata = candidataSnap.docs[0]?.data()?.codigoUnico as string | undefined;
        if (codigoCandidata) {
          logger.warn(
            "Disciplina sem codigoUnico no payload — recuperada por nome dentro da turma.",
            { userId, disciplinaIdRecebido: disc.id, codigoRecuperado: codigoCandidata }
          );
          codigo = codigoCandidata;
        }
      }

      if (!codigo) codigo = gerarCodigoUnicoDisciplinaAleatorio();

      const codigoLimpo = limparCodigo(codigo);
      disciplinasResolvidas.push({
        input: disc,
        ref: turmaRef.collection("disciplinas").doc(codigoLimpo),
        codigoRef: db.collection("backups_codigo").doc(codigoTurmaLimpo)
          .collection("disciplinas").doc(codigoLimpo),
        codigo,
      });
    }

    interface AlunoResolvido {
      input: AlunoInput;
      codigo: string;
    }

    const alunosResolvidosPorDisc = new Map<number, AlunoResolvido[]>();
    let totalAlunos = 0;
    let totalNotas  = 0;

    for (const { input: disc, ref: discRefResolvida } of disciplinasResolvidas) {
      const resolvidos: AlunoResolvido[] = [];
      for (const aluno of disc.alunos) {
        let codigo = aluno.codigoUnico?.trim() || undefined;

        if (!codigo) {
          const candidataSnap = await discRefResolvida
            .collection("alunos")
            .where("nome", "==", aluno.nome ?? "")
            .where("numero", "==", aluno.numero ?? 0)
            .limit(1)
            .get();
          const codigoCandidata = candidataSnap.docs[0]?.data()?.codigoUnicoAluno as string | undefined;
          if (codigoCandidata) {
            logger.warn(
              "Aluno sem codigoUnico no payload — recuperado por nome+número dentro da disciplina.",
              { userId, alunoIdRecebido: aluno.id, codigoRecuperado: codigoCandidata }
            );
            codigo = codigoCandidata;
          }
        }

        if (!codigo) {
          codigo = await gerarCodigoSemColisao(db, "alunos_codigo", gerarCodigoUnicoAlunoAleatorio);
        }

        totalAlunos++;
        totalNotas += Object.keys(aluno.notas || {}).length;
        resolvidos.push({ input: aluno, codigo });
      }
      alunosResolvidosPorDisc.set(disc.id, resolvidos);
    }

    const timestampAgora = admin.firestore.FieldValue.serverTimestamp();

    let batch            = db.batch();
    let opsNoBatchAtual  = 0;
    const batches: FirebaseFirestore.WriteBatch[] = [batch];

    function proximaOperacao(fn: (b: FirebaseFirestore.WriteBatch) => void) {
      if (opsNoBatchAtual >= 500) {
        batch = db.batch();
        batches.push(batch);
        opsNoBatchAtual = 0;
      }
      fn(batch);
      opsNoBatchAtual++;
    }

    // ── Remoção de disciplinas obsoletas/antigas da turma para evitar duplicados ──
    try {
      const discExistentesSnap = await db
        .collection("backups_codigo")
        .doc(codigoTurmaLimpo)
        .collection("disciplinas")
        .get();

      const codigosAtivosValidos = new Set(
        disciplinasResolvidas.map((d) => limparCodigo(d.codigo))
      );

      for (const docExistente of discExistentesSnap.docs) {
        const idDoc = docExistente.id;
        if (!codigosAtivosValidos.has(idDoc)) {
          proximaOperacao((b) => b.delete(docExistente.ref));
          const refPrivada = turmaRef.collection("disciplinas").doc(idDoc);
          proximaOperacao((b) => b.delete(refPrivada));
          logger.info("Disciplina obsoleta/renomeada excluída no backup", {
            codigoTurmaLimpo,
            codigoDiscExcluido: idDoc,
          });
        }
      }
    } catch (cleanErr) {
      logger.error("Erro ao limpar disciplinas obsoletas (não bloqueante)", { cleanErr });
    }

    proximaOperacao((b) =>
      b.set(turmaRef, {
        nome: turma.nome ?? "",
        descricao: turma.descricao ?? "",
        classe: turma.classe ?? "",
        diretor: turma.diretor ?? "",
        cor: turma.cor ?? "",
        codigoUnico: codigoTurma,
        ultimoIdLocalAndroid: turma.id,
        estatisticas: { totalDisciplinas: disciplinas.length, totalAlunos, totalNotas },
        metadados: { backupTimestamp: timestampAgora, usuarioId: userId },
      }, { merge: true })
    );

    const backupCodigoRef = db.collection("backups_codigo").doc(codigoTurmaLimpo);
    proximaOperacao((b) =>
      b.set(backupCodigoRef, {
        turma: {
          id: turma.id,
          nome: turma.nome ?? "",
          descricao: turma.descricao ?? "",
          classe: turma.classe ?? "",
          diretor: turma.diretor ?? "",
          cor: turma.cor ?? "",
        },
        codigoUnico: codigoTurma,
        userId,
        backupTimestamp: timestampAgora,
      }, { merge: true })
    );

    const disciplinasResp: DisciplinaRespostaCodigo[] = [];

    for (const { input: disc, ref: discRef, codigoRef: discCodigoRef, codigo: codigoDisc } of disciplinasResolvidas) {
      proximaOperacao((b) =>
        b.set(discRef, {
          nome: disc.nome ?? "",
          professorNome: disc.professorNome ?? "",
          nomecarga: disc.nomecarga ?? "",
          descricao: disc.descricao ?? "",
          codigoUnico: codigoDisc,
          ultimoIdLocalAndroid: disc.id,
        }, { merge: true })
      );

      proximaOperacao((b) =>
        b.set(discCodigoRef, {
          nome: disc.nome ?? "",
          professorNome: disc.professorNome ?? "",
          nomecarga: disc.nomecarga ?? "",
          descricao: disc.descricao ?? "",
          codigoUnico: codigoDisc,
        }, { merge: true })
      );

      const alunosResolvidos = alunosResolvidosPorDisc.get(disc.id) ?? [];
      const alunosResp: AlunoRespostaCodigo[] = [];

      for (const { input: aluno, codigo: codigoAluno } of alunosResolvidos) {
        const codigoAlunoLimpo = limparCodigo(codigoAluno);
        const alunoRef       = discRef.collection("alunos").doc(codigoAlunoLimpo);
        const alunoCodigoRef = discCodigoRef.collection("alunos").doc(codigoAlunoLimpo);

        const alunoData = {
          nome: aluno.nome ?? "",
          genero: aluno.genero ?? "",
          idade: aluno.idade ?? 0,
          numero: aluno.numero ?? 0,
          codigoUnicoAluno: codigoAluno,
          temDeficiencia: aluno.temDeficiencia ?? false,
          tipoDeficiencia: aluno.tipoDeficiencia ?? "",
          ehOrfao: aluno.ehOrfao ?? false,
          tipoOrfao: aluno.tipoOrfao ?? "",
          notas: aluno.notas ?? {},
          ultimoIdLocalAndroid: aluno.id,
        };

        proximaOperacao((b) => b.set(alunoRef, alunoData, { merge: true }));
        proximaOperacao((b) => b.set(alunoCodigoRef, alunoData, { merge: true }));

        const indexRef = db.collection("alunos_codigo").doc(codigoAlunoLimpo);
        proximaOperacao((b) =>
          b.set(indexRef, {
            alunoNome: aluno.nome ?? "",
            alunoNumero: aluno.numero ?? 0,
            turmaNome: turma.nome ?? "",
            turmaClasse: turma.classe ?? "",
            codigoTurma,
            timestampGeracao: timestampAgora,
          }, { merge: true })
        );

        alunosResp.push({ id: aluno.id, codigoUnico: codigoAluno });
      }

      disciplinasResp.push({ id: disc.id, codigoUnico: codigoDisc, alunos: alunosResp });
    }

    try {
      for (const b of batches) await b.commit();
    } catch (err) {
      logger.error("Erro ao commitar backup", { userId, turmaId: turma.id, err });
      throw new HttpsError("internal", "Falha ao salvar o backup. Tente novamente.");
    }

    // ── Propagação automática de notas para encarregados vinculados ──
    try {
      const rtdb = getDatabase();
      const atualizacoesRtdb: Record<string, unknown> = {};
      const notificacoesPush: { uids: string[]; titulo: string; corpo: string; dadosExtra: Record<string, string> }[] = [];
      const notificacoesCol = db.collection("notificacoesAluno");
      const notifDocOps: { uid: string; codigoAluno: string; disciplina: string; professor: string }[] = [];

      for (const { input: disc, codigoRef: discCodigoRef, codigo: codigoDisc } of disciplinasResolvidas) {
        const codigoDiscLimpo = limparCodigo(codigoDisc);
        const alunosResolvidos = alunosResolvidosPorDisc.get(disc.id) ?? [];

        for (const { input: aluno, codigo: codigoAluno } of alunosResolvidos) {
          const codigoAlunoLimpo = limparCodigo(codigoAluno);
          const alunoCodigoRef = discCodigoRef.collection("alunos").doc(codigoAlunoLimpo);
          const alunoSnap = await alunoCodigoRef.get();

          if (alunoSnap.exists) {
            const encarregados = alunoSnap.get("encarregadosVinculados") as string[] | undefined;
            if (Array.isArray(encarregados) && encarregados.length > 0) {
              const uidsValidos = encarregados.filter((u) => typeof u === "string" && u.trim().length > 0);
              for (const uid of uidsValidos) {
                const caminho = `notas_tempo_real/${uid}/${codigoAlunoLimpo}/${codigoDiscLimpo}`;
                atualizacoesRtdb[`${caminho}/nomeDisciplina`] = disc.nome ?? "";
                atualizacoesRtdb[`${caminho}/professor`] = disc.professorNome ?? "";
                atualizacoesRtdb[`${caminho}/codigoTurma`] = codigoTurmaLimpo;
                atualizacoesRtdb[`${caminho}/codigoDisciplina`] = codigoDiscLimpo;

                for (const [campo, valor] of Object.entries(aluno.notas || {})) {
                  if (valor !== null && valor !== undefined) {
                    atualizacoesRtdb[`${caminho}/notas/${campo}`] = String(valor);
                  }
                }
                atualizacoesRtdb[`${caminho}/atualizadoEm`] = admin.database.ServerValue.TIMESTAMP;

                notifDocOps.push({
                  uid,
                  codigoAluno: codigoAlunoLimpo,
                  disciplina: disc.nome ?? "",
                  professor: disc.professorNome ?? "",
                });
              }

              if (uidsValidos.length > 0 && Object.keys(aluno.notas || {}).length > 0) {
                notificacoesPush.push({
                  uids: uidsValidos,
                  titulo: "Notas atualizadas",
                  corpo: `${aluno.nome ?? "Aluno"} — ${disc.nome ?? "Disciplina"}`,
                  dadosExtra: {
                    tipo: "NOTA_LANCADA",
                    codigoAluno: codigoAlunoLimpo,
                    codigoTurma: codigoTurmaLimpo,
                    codigoDisciplina: codigoDiscLimpo,
                    disciplina: disc.nome ?? "",
                    turmaNome: turma.nome ?? "",
                  },
                });
              }
            }
          }
        }
      }

      if (Object.keys(atualizacoesRtdb).length > 0) {
        await rtdb.ref().update(atualizacoesRtdb);
        logger.info("Notas do backup sincronizadas no Realtime Database para encarregados", { codigoTurma });
      }

      if (notifDocOps.length > 0) {
        const notifBatch = db.batch();
        for (const op of notifDocOps) {
          notifBatch.set(notificacoesCol.doc(), {
            uid: op.uid,
            codigoAluno: op.codigoAluno,
            codigoTurma: codigoTurmaLimpo,
            turmaNome: turma.nome ?? "",
            disciplina: op.disciplina,
            professorNome: op.professor,
            tipo: "NOTA_LANCADA",
            valorNota: "",
            lida: false,
            timestamp: admin.firestore.FieldValue.serverTimestamp(),
          });
        }
        await notifBatch.commit();
        logger.info("Avisos salvos na coleção notificacoesAluno para encarregados", { count: notifDocOps.length });
      }

      if (notificacoesPush.length > 0) {
        await Promise.allSettled(
          notificacoesPush.map((n) => enviarNotificacaoParaVarios(n.uids, n.titulo, n.corpo, n.dadosExtra))
        );
      }
    } catch (rtdbErr) {
      logger.error("Erro não bloqueante na sincronização para encarregados durante o backup", { rtdbErr });
    }

    logger.info("Backup criado com sucesso", {
      userId, turmaId: turma.id, codigoTurma, totalAlunos, totalNotas, documentoJaExistia,
    });

    return {
      codigoTurma,
      totalAlunos,
      totalDisciplinas: disciplinas.length,
      totalNotas,
      disciplinas: disciplinasResp,
    };
  }
);

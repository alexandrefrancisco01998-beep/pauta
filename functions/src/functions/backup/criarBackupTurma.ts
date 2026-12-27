import * as logger from "firebase-functions/logger";
import * as crypto from "crypto";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";
import { getDatabase } from "firebase-admin/database";
import { getUserPlanLevel } from "../debitoPay";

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
    for (const aluno of disc.alunos) {
      for (const [_, val] of Object.entries(aluno.notas || {})) {
        if (val !== null && val !== undefined && String(val).trim() !== "") {
          const v = parseFloat(String(val).trim().replace(",", "."));
          if (isNaN(v) || v < 0.0 || v > 20.0) {
            return `Nota inválida ('${val}') para o aluno ${aluno.nome} na disciplina ${disc.nome}. A nota deve estar entre 0 e 20.`;
          }
        }
      }
    }
  }
  return null;
}

export const criarBackupTurma = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
  async (request): Promise<CriarBackupResponse> => {

    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para fazer backup."
      );
    }

    const uid = request.auth.uid;
    const planLevel = await getUserPlanLevel(uid);
    if (planLevel < 1) {
      throw new HttpsError(
        "permission-denied",
        "O backup na nuvem requer pelo menos o plano Individual."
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

    // CRÍTICO: NÃO apagar outras disciplinas em backups_codigo!
    // Num sistema multi-professor, cada professor envia apenas a sua disciplina.
    // Apagar disciplinas ausentes do payload faria a disciplina dos outros professores desaparecer!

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
          professorUid: userId,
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
          professorUid: userId,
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

        // Prepara objeto de notas normalizando chaves para `campo_X`
        const notasNormalizadas: Record<string, string> = {};
        for (const [campoKey, val] of Object.entries(aluno.notas || {})) {
          if (val !== null && val !== undefined) {
            const k = campoKey.startsWith("campo_") ? campoKey : `campo_${campoKey}`;
            notasNormalizadas[k] = String(val);
          }
        }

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
          notas: notasNormalizadas,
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

    // ── Propagação silenciosa de notas para encarregados vinculados (sem inundar notificações) ──
    try {
      const rtdb = getDatabase();
      const atualizacoesRtdb: Record<string, unknown> = {};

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

                for (const [campoKey, valor] of Object.entries(aluno.notas || {})) {
                  if (valor !== null && valor !== undefined) {
                    const k = campoKey.startsWith("campo_") ? campoKey : `campo_${campoKey}`;
                    atualizacoesRtdb[`${caminho}/notas/${k}`] = String(valor);
                  }
                }
                atualizacoesRtdb[`${caminho}/atualizadoEm`] = admin.database.ServerValue.TIMESTAMP;
              }
            }
          }
        }
      }

      if (Object.keys(atualizacoesRtdb).length > 0) {
        await rtdb.ref().update(atualizacoesRtdb);
        logger.info("Notas do backup sincronizadas no Realtime Database para encarregados", { codigoTurma });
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

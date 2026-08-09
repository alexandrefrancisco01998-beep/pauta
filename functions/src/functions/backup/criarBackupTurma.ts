
import * as logger from "firebase-functions/logger";
import * as crypto from "crypto";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";

const CHARS  = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const REGION = "us-central1";

// ─────────────────────────────────────────────────────────────────
//  Tipos de entrada (o Android envia — SEM códigos, gerados aqui)
// ─────────────────────────────────────────────────────────────────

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
}

interface DisciplinaInput {
  id: number;
  nome: string;
  professorNome: string;
  nomecarga: string;
  descricao: string;
  alunos: AlunoInput[];
}

interface TurmaInput {
  id: number;
  nome: string;
  descricao: string;
  classe: string;
  diretor: string;
  cor: string;
}

interface CriarBackupRequest {
  turma: TurmaInput;
  disciplinas: DisciplinaInput[];
}

interface CriarBackupResponse {
  codigoTurma: string;
  totalAlunos: number;
  totalDisciplinas: number;
  totalNotas: number;
}

// ─────────────────────────────────────────────────────────────────
//  Geração de códigos — só existe no servidor.
//
//  IMPORTANTE: estas funções só são chamadas quando NÃO existe um código
//  já salvo para aquela turma/aluno (a função principal, mais abaixo, lê
//  o documento existente primeiro e só chama gerarCodigoUnico* se ele
//  ainda não existir). O seed usa só IDs estáveis (turmaId/alunoId),
//  nunca nome ou número, porque esses campos podem ser editados pelo
//  professor depois — e mesmo que o seed mudasse, o código já não seria
//  recalculado, porque a busca acontece antes.
// ─────────────────────────────────────────────────────────────────

function gerarCodigoUnicoTurma(turmaId: number): string {
  const seed = `${turmaId}-PAUTAA-OFICIAL`;
  const hash = crypto.createHash("sha256").update(seed).digest();
  let codigo = "";
  for (let i = 0; i < 8; i++) codigo += CHARS[hash[i] % CHARS.length];
  return `${codigo.slice(0, 4)}-${codigo.slice(4, 8)}`;
}

function gerarCodigoUnicoAluno(turmaId: number, alunoId: number): string {
  const seed = `ALUNO-${turmaId}-${alunoId}-PAUTAA`;
  const hash = crypto.createHash("sha256").update(seed).digest();
  let codigo = "";
  for (let i = 0; i < 6; i++) codigo += CHARS[hash[i] % CHARS.length];
  return `${codigo.slice(0, 3)}-${codigo.slice(3, 6)}`;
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

// ─────────────────────────────────────────────────────────────────
//  Função principal
// ─────────────────────────────────────────────────────────────────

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

    const turmaRef = db
      .collection("backups")
      .doc(userId)
      .collection("turmas")
      .doc(String(turma.id));

    // ── Código da turma: reaproveita se já existe, só gera se for a primeira vez ──
    // Chave estável: backups/{userId}/turmas/{turma.id} não depende do nome,
    // então funciona como índice natural para "este backup já existia?".
    const turmaSnapAntiga = await turmaRef.get();
    const codigoTurmaExistente = turmaSnapAntiga.exists
      ? (turmaSnapAntiga.data()?.codigoUnico as string | undefined)
      : undefined;

    const codigoTurma = codigoTurmaExistente ?? gerarCodigoUnicoTurma(turma.id);
    const codigoTurmaLimpo = codigoTurma.replace("-", "");

    // ── Códigos de aluno: mesma lógica — reaproveita se já existe ──
    // Chave estável: disciplina/{disc.id}/alunos/{aluno.id}, também não
    // depende de nome/número. Lemos todos em paralelo antes de escrever.
    const alunoRefsUnicos = new Map<number, FirebaseFirestore.DocumentReference>();
    for (const disc of disciplinas) {
      const discRef = turmaRef.collection("disciplinas").doc(String(disc.id));
      for (const aluno of disc.alunos) {
        if (!alunoRefsUnicos.has(aluno.id)) {
          alunoRefsUnicos.set(aluno.id, discRef.collection("alunos").doc(String(aluno.id)));
        }
      }
    }

    const alunoIdsUnicos = Array.from(alunoRefsUnicos.keys());
    const alunoSnapsAntigos = await Promise.all(
      alunoIdsUnicos.map((id) => alunoRefsUnicos.get(id)!.get())
    );
    const snapsPorAlunoId = new Map<number, FirebaseFirestore.DocumentSnapshot>();
    alunoIdsUnicos.forEach((id, i) => snapsPorAlunoId.set(id, alunoSnapsAntigos[i]));

    const codigosAlunosMap = new Map<number, string>();
    let totalAlunos = 0;
    let totalNotas  = 0;

    alunoIdsUnicos.forEach((alunoId, i) => {
      const snap = alunoSnapsAntigos[i];
      const codigoExistente = snap.exists
        ? (snap.data()?.codigoUnicoAluno as string | undefined)
        : undefined;
      codigosAlunosMap.set(alunoId, codigoExistente ?? gerarCodigoUnicoAluno(turma.id, alunoId));
      totalAlunos++;
    });

    for (const disc of disciplinas) {
      for (const aluno of disc.alunos) {
        totalNotas += Object.keys(aluno.notas || {}).length;
      }
    }

    const timestampAgora = admin.firestore.FieldValue.serverTimestamp();

    // Batches (limite 500 operações/batch)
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

    proximaOperacao((b) =>
      b.set(turmaRef, {
        nome: turma.nome ?? "",
        descricao: turma.descricao ?? "",
        classe: turma.classe ?? "",
        diretor: turma.diretor ?? "",
        cor: turma.cor ?? "",
        codigoUnico: codigoTurma,
        estatisticas: { totalDisciplinas: disciplinas.length, totalAlunos, totalNotas },
        metadados: { backupTimestamp: timestampAgora, usuarioId: userId },
      })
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
      })
    );

    // Notificações saíram daqui — ver função `lancarNotasIndividuais`, que já
    // grava e notifica no momento em que o professor lança/edita a nota.
    // Este backup passa a ser puro snapshot/sincronização, sem side-effects.

    for (const disc of disciplinas) {
      const discRef = turmaRef.collection("disciplinas").doc(String(disc.id));
      proximaOperacao((b) =>
        b.set(discRef, {
          nome: disc.nome ?? "",
          professorNome: disc.professorNome ?? "",
          nomecarga: disc.nomecarga ?? "",
          descricao: disc.descricao ?? "",
        })
      );

      const discCodigoRef = backupCodigoRef.collection("disciplinas").doc(String(disc.id));
      proximaOperacao((b) =>
        b.set(discCodigoRef, {
          nome: disc.nome ?? "",
          professorNome: disc.professorNome ?? "",
          nomecarga: disc.nomecarga ?? "",
          descricao: disc.descricao ?? "",
        })
      );

      for (const aluno of disc.alunos) {
        const codigoAluno = codigosAlunosMap.get(aluno.id)!;
        const alunoRef    = discRef.collection("alunos").doc(String(aluno.id));

        // Nota: já não calculamos diff aqui — o backup é puro snapshot.
        // O snapshot antigo (alunoAntigoSnap) permanece lido acima só porque
        // já fazíamos essa leitura em lote antes de escrever (evita 2ª leitura).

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
        };

        proximaOperacao((b) => b.set(alunoRef, alunoData));

        const alunoCodigoRef = discCodigoRef.collection("alunos").doc(String(aluno.id));
        proximaOperacao((b) => b.set(alunoCodigoRef, alunoData));



        const codigoLimpo = codigoAluno.replace("-", "");
        const indexRef    = db.collection("alunos_codigo").doc(codigoLimpo);
        proximaOperacao((b) =>
          b.set(indexRef, {
            alunoNome: aluno.nome ?? "",
            alunoNumero: aluno.numero ?? 0,
            turmaNome: turma.nome ?? "",
            turmaClasse: turma.classe ?? "",
            codigoTurma,
            timestampGeracao: timestampAgora,
          })
        );
      }
    }

    // Executa batches em sequência
    try {
      for (const b of batches) await b.commit();
    } catch (err) {
      logger.error("Erro ao commitar backup", { userId, turmaId: turma.id, err });
      throw new HttpsError("internal", "Falha ao salvar o backup. Tente novamente.");
    }

    logger.info("Backup criado com sucesso", {
      userId, turmaId: turma.id, codigoTurma, totalAlunos, totalNotas,
    });


    return {
      codigoTurma,
      totalAlunos,
      totalDisciplinas: disciplinas.length,
      totalNotas,
    };
  }
);

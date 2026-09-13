import * as logger from "firebase-functions/logger";
import * as admin from "firebase-admin";
import { HttpsError, onCall } from "firebase-functions/v2/https";

const REGION = "us-central1";

// ---------------------------------------------------------------
// Tipos de saída (o que o Android recebe de volta — mesmo shape
// do payload que o Android envia em criarBackupTurma, para poder
// reconstruir Room diretamente com o mesmo parser)
// ---------------------------------------------------------------
interface AlunoRestaurado {
  id: number;
  nome: string;
  genero: string;
  idade: number;
  numero: number;
  codigoUnicoAluno: string;
  temDeficiencia: boolean;
  tipoDeficiencia: string;
  ehOrfao: boolean;
  tipoOrfao: string;
  notas: Record<string, string>;
}

interface DisciplinaRestaurada {
  id: number;
  nome: string;
  professorNome: string;
  nomecarga: string;
  descricao: string;
  // NOVO — necessário para o Android gravar disciplina.codigo_unico
  // localmente e reconhecer, num backup futuro, que esta disciplina já
  // existe (evita criar cópia a cada ciclo de backup + restauração).
  codigoUnico: string;
  alunos: AlunoRestaurado[];
}

interface TurmaRestaurada {
  id: number;
  nome: string;
  descricao: string;
  classe: string;
  diretor: string;
  cor: string;
  codigoUnico: string;
  disciplinas: DisciplinaRestaurada[];
}

interface RestaurarBackupResponse {
  turmas: TurmaRestaurada[];
  totalTurmas: number;
}

// ---------------------------------------------------------------
// Function principal — restaura TODAS as turmas do usuário de
// uma vez (não recebe parâmetro de turma específica).
// ---------------------------------------------------------------
export const restaurarBackupTurmas = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
  async (request): Promise<RestaurarBackupResponse> => {

    logger.info("AUTH", request.auth);
    logger.info("APPCHECK", request.app);

    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para restaurar o backup."
      );
    }

    const userId = request.auth.uid;
    const db = admin.firestore();

    try {
      const turmasSnap = await db
        .collection("backups")
        .doc(userId)
        .collection("turmas")
        .get();

      if (turmasSnap.empty) {
        return { turmas: [], totalTurmas: 0 };
      }

      const turmas: TurmaRestaurada[] = [];

      // ANTES: `const turmaId = Number(turmaDoc.id)`. Isso partia do
      // pressuposto de que o ID do documento era sempre o turma.id
      // numérico do Android — verdade enquanto criarBackupTurma usava
      // turma.id como chave. Desde que a chave passou a ser o
      // codigoUnico (string alfanumérica, ex. "KJXQ2F91"), Number(...)
      // virava NaN, o que quebra a resposta para o Android (o campo
      // "id" precisa ser um número de verdade).
      //
      // AGORA: o "id" devolvido é só um contador local desta resposta
      // — serve para o parser do Android agrupar disciplinas/alunos
      // dentro da mesma turma durante a reconstrução, nunca para
      // identificar a turma de forma estável entre chamadas (isso é
      // papel do codigoUnico, que já vai no payload). O Android grava
      // esse "id" só como o novo id autogerado do Room de qualquer
      // forma — o valor em si é descartável.
      let contadorIdTurma = 1;

      for (const turmaDoc of turmasSnap.docs) {
        const turmaData = turmaDoc.data();
        const turmaId = contadorIdTurma++;

        const disciplinasSnap = await turmaDoc.ref.collection("disciplinas").get();
        const disciplinas: DisciplinaRestaurada[] = [];

        let contadorIdDisciplina = 1;

        for (const discDoc of disciplinasSnap.docs) {
          const discData = discDoc.data();
          // Mesma lógica: o id da disciplina no Firestore também deixa
          // de ser garantidamente numérico ao longo do tempo (mesmo
          // não tendo mudado agora, não vale a pena depender disso).
          const discId = contadorIdDisciplina++;

          const alunosSnap = await discDoc.ref.collection("alunos").get();
          let contadorIdAluno = 1;
          const alunos: AlunoRestaurado[] = alunosSnap.docs.map((alunoDoc) => {
            const a = alunoDoc.data();
            return {
              id: contadorIdAluno++,
              nome: a.nome ?? "",
              genero: a.genero ?? "",
              idade: a.idade ?? 0,
              numero: a.numero ?? 0,
              codigoUnicoAluno: a.codigoUnicoAluno ?? "",
              temDeficiencia: a.temDeficiencia ?? false,
              tipoDeficiencia: a.tipoDeficiencia ?? "",
              ehOrfao: a.ehOrfao ?? false,
              tipoOrfao: a.tipoOrfao ?? "",
              notas: a.notas ?? {},
            };
          });

          disciplinas.push({
            id: discId,
            nome: discData.nome ?? "",
            professorNome: discData.professorNome ?? "",
            nomecarga: discData.nomecarga ?? "",
            descricao: discData.descricao ?? "",
            codigoUnico: discData.codigoUnico ?? "",
            alunos,
          });
        }

        turmas.push({
          id: turmaId,
          nome: turmaData.nome ?? "",
          descricao: turmaData.descricao ?? "",
          classe: turmaData.classe ?? "",
          diretor: turmaData.diretor ?? "",
          cor: turmaData.cor ?? "",
          codigoUnico: turmaData.codigoUnico ?? "",
          disciplinas,
        });
      }

      logger.info("Backup restaurado com sucesso", {
        userId,
        totalTurmas: turmas.length,
      });

      return { turmas, totalTurmas: turmas.length };
    } catch (err) {
      logger.error("Erro ao restaurar backup", { userId, err });
      throw new HttpsError("internal", "Falha ao restaurar o backup. Tente novamente.");
    }
  }
);

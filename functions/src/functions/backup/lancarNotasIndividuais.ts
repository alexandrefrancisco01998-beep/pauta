import * as functions from 'firebase-functions/v2';
import * as admin from 'firebase-admin';
import { getDatabase } from 'firebase-admin/database';

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.firestore();
const rtdb = getDatabase();

interface NotaPendentePayload {
  alunoId: number;
  alunoNome: string;
  codigoUnicoAluno?: string;
  campo: number;
  valorNovo: string;
}

interface LancarNotasRequest {
  turmaId: number;
  turmaNome: string;
  codigoUnicoTurma?: string;
  disciplinaId: number;
  disciplinaNome: string;
  codigoUnicoDisciplina?: string;
  professorNome: string;
  notas: NotaPendentePayload[];
}

export const lancarNotasIndividuais = functions.https.onCall(
  { region: 'us-central1' },
  async (request) => {
    const context = request;

    if (!context.auth) {
      throw new functions.https.HttpsError(
        'unauthenticated',
        'O utilizador precisa de estar autenticado.'
      );
    }

    const data = request.data as LancarNotasRequest;

    const {
      codigoUnicoTurma,
      codigoUnicoDisciplina,
      disciplinaNome,
      professorNome,
      notas
    } = data;

    if (!notas || !Array.isArray(notas) || notas.length === 0) {
      throw new functions.https.HttpsError(
        'invalid-argument',
        'Nenhuma nota fornecida.'
      );
    }

    if (!codigoUnicoTurma || !codigoUnicoDisciplina) {
      throw new functions.https.HttpsError(
        'invalid-argument',
        'Código único da turma ou disciplina em falta.'
      );
    }

    const codigoTurmaLimpo = codigoUnicoTurma
      .replace(/-/g, '')
      .toUpperCase();

    const codigoDiscLimpo = codigoUnicoDisciplina
      .replace(/-/g, '')
      .toUpperCase();

    // Caminho oficial no Firestore:
    // /backups_codigo/{codigoTurma}/disciplinas/{codigoDisciplina}/alunos/{codigoAluno}
    const disciplinaRef = db
      .collection('backups_codigo')
      .doc(codigoTurmaLimpo)
      .collection('disciplinas')
      .doc(codigoDiscLimpo);

    const alunosCol = disciplinaRef.collection('alunos');

    const batch = db.batch();

    // Guardamos os alunos afetados para depois publicar
    // a alteração no Realtime Database.
    const alunosAfetados = new Map<
      string,
      {
        ref: admin.firestore.DocumentReference;
        codigoAluno: string;
        notas: Record<string, string>;
      }
    >();

    for (const nota of notas) {
      let alunoDocRef: admin.firestore.DocumentReference;
      let codigoAluno: string;

      if (nota.codigoUnicoAluno) {
        codigoAluno = nota.codigoUnicoAluno
          .replace(/-/g, '')
          .toUpperCase();

        alunoDocRef = alunosCol.doc(codigoAluno);
      } else {
        codigoAluno = nota.alunoId.toString();
        alunoDocRef = alunosCol.doc(codigoAluno);
      }

      // Mantém exatamente a gravação atual no Firestore.
      const updateData: Record<string, unknown> = {
        notas: {
          [nota.campo.toString()]: nota.valorNovo
        },
        atualizadoEm: admin.firestore.FieldValue.serverTimestamp()
      };

      if (nota.codigoUnicoAluno) {
        updateData.codigoUnicoAluno = codigoAluno;
      }

      batch.set(alunoDocRef, updateData, { merge: true });

      // Agrupa notas do mesmo aluno.
      const existente = alunosAfetados.get(codigoAluno);

      if (existente) {
        existente.notas[nota.campo.toString()] = nota.valorNovo;
      } else {
        alunosAfetados.set(codigoAluno, {
          ref: alunoDocRef,
          codigoAluno,
          notas: {
            [nota.campo.toString()]: nota.valorNovo
          }
        });
      }
    }

    // 1. Primeiro garante a gravação oficial no Firestore.
    await batch.commit();

    // 2. Agora publica as alterações no RTDB.
    //
    // Estrutura:
    // notas_tempo_real/
    //   {uidEncarregado}/
    //     {codigoAluno}/
    //       {codigoDisciplina}/
    //
    // O Admin SDK ignora as regras de segurança do cliente.
    // Os encarregados só poderão ler o próprio UID pelas regras do RTDB.
    const atualizacoesRtdb: Record<string, unknown> = {};

    if (alunosAfetados.size > 0) {
      const alunosDocs = await Promise.all(
        Array.from(alunosAfetados.values()).map((aluno) => aluno.ref.get())
      );

      for (let i = 0; i < alunosDocs.length; i++) {
        const alunoDoc = alunosDocs[i];
        const alunoInfo = Array.from(alunosAfetados.values())[i];

        if (!alunoDoc.exists) {
          console.warn(
            `Aluno não encontrado no Firestore: ${alunoInfo.codigoAluno}`
          );
          continue;
        }

        const alunoData = alunoDoc.data() || {};

        const encarregados =
          Array.isArray(alunoData.encarregadosVinculados)
            ? alunoData.encarregadosVinculados
            : [];

        if (encarregados.length === 0) {
          console.log(
            `Nenhum encarregado vinculado ao aluno ${alunoInfo.codigoAluno}`
          );
          continue;
        }

        for (const uid of encarregados) {
          if (typeof uid !== 'string' || !uid.trim()) {
            continue;
          }

          const caminho =
            `notas_tempo_real/${uid}/` +
            `${alunoInfo.codigoAluno}/${codigoDiscLimpo}`;

          atualizacoesRtdb[`${caminho}/nomeDisciplina`] = disciplinaNome;
          atualizacoesRtdb[`${caminho}/professor`] = professorNome;
          atualizacoesRtdb[`${caminho}/codigoTurma`] = codigoTurmaLimpo;
          atualizacoesRtdb[`${caminho}/codigoDisciplina`] = codigoDiscLimpo;

          for (const [campo, valor] of Object.entries(alunoInfo.notas)) {
            atualizacoesRtdb[`${caminho}/notas/${campo}`] = valor;
          }

          atualizacoesRtdb[
            `${caminho}/atualizadoEm`
          ] = admin.database.ServerValue.TIMESTAMP;
        }
      }
    }

    if (Object.keys(atualizacoesRtdb).length > 0) {
      await rtdb.ref().update(atualizacoesRtdb);
    }

    console.log(
      JSON.stringify({
        message:
          'Notas individuais lançadas no Firestore e sincronizadas no Realtime Database',
        totalGravadas: notas.length,
        alunosAfetados: alunosAfetados.size,
        encarregadosAtualizados:
          Object.keys(atualizacoesRtdb).length > 0,
        codigoUnicoTurma,
        codigoUnicoDisciplina,
        userId: context.auth.uid
      })
    );

    return {
      success: true,
      totalProcessado: notas.length,
      tempoReal: Object.keys(atualizacoesRtdb).length > 0
    };
  }
);

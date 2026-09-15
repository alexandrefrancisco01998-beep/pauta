import * as functions from 'firebase-functions';
import * as admin from 'firebase-admin';

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.firestore();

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

export const lancarNotasIndividuais = functions.region('us-central1').https.onCall(async (data: LancarNotasRequest, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError('unauthenticated', 'O utilizador precisa de estar autenticado.');
  }

  const {
    codigoUnicoTurma,
    turmaId,
    codigoUnicoDisciplina,
    disciplinaId,
    notas
  } = data;

  if (!notas || !Array.isArray(notas) || notas.nodes === 0) {
    throw new functions.https.HttpsError('invalid-argument', 'Nenhuma nota fornecida.');
  }

  let turmaDocRef: admin.firestore.DocumentReference | null = null;

  if (codigoUnicoTurma) {
    const turmaQuery = await db.collection('turmas').where('codigoUnico', '==', codigoUnicoTurma).limit(1).get();
    if (!turmaQuery.empty) {
      turmaDocRef = turmaQuery.docs[0].ref;
    }
  }

  if (!turmaDocRef) {
    turmaDocRef = db.collection('turmas').doc(turmaId.toString());
  }

  let disciplinaDocRef: admin.firestore.DocumentReference | null = null;
  if (codigoUnicoDisciplina) {
    const discQuery = await turmaDocRef.collection('disciplinas').where('codigoUnico', '==', codigoUnicoDisciplina).limit(1).get();
    if (!discQuery.empty) {
      disciplinaDocRef = discQuery.docs[0].ref;
    }
  }

  if (!disciplinaDocRef) {
    disciplinaDocRef = turmaDocRef.collection('disciplinas').doc(disciplinaId.toString());
  }

  const batch = db.batch();

  for (const nota of notas) {
    let alunoDocRef: admin.firestore.DocumentReference | null = null;

    if (nota.codigoUnicoAluno) {
      const alunoQuery = await turmaDocRef.collection('alunos').where('codigoUnico', '==', nota.codigoUnicoAluno).limit(1).get();
      if (!alunoQuery.empty) {
        alunoDocRef = alunoQuery.docs[0].ref;
      }
    }

    if (!alunoDocRef) {
      alunoDocRef = turmaDocRef.collection('alunos').doc(nota.alunoId.toString());
    }

    const notaId = `${disciplinaDocRef.id}_${alunoDocRef.id}_campo_${nota.campo}`;
    const notaDocRef = disciplinaDocRef.collection('notas').doc(notaId);

    batch.set(notaDocRef, {
      alunoId: nota.alunoId,
      alunoName: nota.alunoNome,
      codigoUnicoAluno: nota.codigoUnicoAluno || null,
      campo: nota.campo,
      valorNovo: nota.valorNovo,
      atualizadoEm: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });
  }

  await batch.commit();
  return { success: true, totalProcessado: notas.length };
});

import * as functions from 'firebase-functions/v2';
import * as admin from 'firebase-admin';
import { getDatabase } from 'firebase-admin/database';
import { enviarNotificacaoParaVarios } from '../notificacoes/enviarPush';

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.firestore();
const rtdb = getDatabase();

type TipoAlteracaoNota = 'NOTA_LANCADA' | 'NOTA_ALTERADA' | 'NOTA_DELETADA';

interface AlteracaoNota {
  campo: string;
  tipo: TipoAlteracaoNota;
  valorNovo: string;
}

interface NotaPendentePayload {
  alunoId: number;
  alunoNome: string;
  codigoUnicoAluno?: string;
  campo: number | string;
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

function normalizarCodigo(codigo: string): string {
  return (codigo || '').replace(/-/g, '').toUpperCase();
}

function normalizarChaveCampo(campo: number | string): string {
  const s = String(campo).trim();
  return s.startsWith('campo_') ? s : `campo_${s}`;
}

function validarValorNota(valor: string): boolean {
  if (!valor || valor.trim() === '') return true; // nota apagada / em branco
  const v = parseFloat(valor.trim().replace(',', '.'));
  return !isNaN(v) && v >= 0.0 && v <= 20.0;
}

function montarMensagemNotificacao(
  alunoNome: string,
  disciplinaNome: string,
  alteracoes: AlteracaoNota[]
): { titulo: string; corpo: string } {
  const tiposPresentes = new Set(alteracoes.map((a) => a.tipo));
  const totalCampos = alteracoes.length;

  let titulo: string;

  if (tiposPresentes.size === 1) {
    const [tipoUnico] = tiposPresentes;
    if (tipoUnico === 'NOTA_DELETADA') {
      titulo =
        totalCampos === 1
          ? 'Nota apagada'
          : `${totalCampos} notas apagadas`;
    } else if (tipoUnico === 'NOTA_LANCADA') {
      titulo =
        totalCampos === 1 ? 'Nova nota lançada' : `${totalCampos} notas lançadas`;
    } else {
      titulo =
        totalCampos === 1
          ? 'Nota atualizada'
          : `${totalCampos} notas atualizadas`;
    }
  } else {
    titulo = 'Notas alteradas';
  }

  const corpo = `${alunoNome} — ${disciplinaNome}`;

  return { titulo, corpo };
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

    const userId = context.auth.uid;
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

    // Validação de notas (0 a 20) no servidor
    for (const n of notas) {
      if (!validarValorNota(n.valorNovo)) {
        throw new functions.https.HttpsError(
          'invalid-argument',
          `Valor de nota inválido ('${n.valorNovo}'). A nota deve estar entre 0 e 20.`
        );
      }
    }

    const codigoTurmaLimpo = normalizarCodigo(codigoUnicoTurma);
    const codigoDiscLimpo = normalizarCodigo(codigoUnicoDisciplina);

    const disciplinaRef = db
      .collection('backups_codigo')
      .doc(codigoTurmaLimpo)
      .collection('disciplinas')
      .doc(codigoDiscLimpo);

    // Validação de permissão por disciplina (suporte a vários professores por turma)
    const discSnap = await disciplinaRef.get();
    if (discSnap.exists) {
      const profUidExistente = discSnap.data()?.professorUid as string | undefined;
      if (profUidExistente && profUidExistente !== userId) {
        throw new functions.https.HttpsError(
          'permission-denied',
          'Apenas o professor responsável por esta disciplina pode alterar as notas.'
        );
      }
    }

    // Atualiza metadados da disciplina com professorUid
    await disciplinaRef.set(
      {
        nome: disciplinaNome ?? '',
        professorNome: professorNome ?? '',
        professorUid: userId,
        codigoUnico: codigoDiscLimpo
      },
      { merge: true }
    );

    const alunosCol = disciplinaRef.collection('alunos');
    const alunosSnap = await alunosCol.get();

    const alunoRefPorCodigo = new Map<string, admin.firestore.DocumentReference>();
    const notasAntigasPorCodigo = new Map<string, Record<string, string>>();

    for (const doc of alunosSnap.docs) {
      const codigoSalvo = normalizarCodigo(
        (doc.data().codigoUnicoAluno as string) ?? ''
      );

      if (codigoSalvo) {
        alunoRefPorCodigo.set(codigoSalvo, doc.ref);
        notasAntigasPorCodigo.set(
          codigoSalvo,
          (doc.data().notas as Record<string, string>) ?? {}
        );
      }
    }

    const batch = db.batch();

    const alunosAfetados = new Map<
      string,
      {
        ref: admin.firestore.DocumentReference;
        codigoAluno: string;
        alunoNome: string;
        notas: Record<string, string>;
        alteracoes: AlteracaoNota[];
      }
    >();

    for (const nota of notas) {
      let alunoDocRef: admin.firestore.DocumentReference;
      let codigoAluno: string;

      if (nota.codigoUnicoAluno) {
        codigoAluno = normalizarCodigo(nota.codigoUnicoAluno);
        alunoDocRef =
          alunoRefPorCodigo.get(codigoAluno) ?? alunosCol.doc(codigoAluno);
      } else {
        codigoAluno = nota.alunoId.toString();
        alunoDocRef = alunosCol.doc(codigoAluno);
      }

      const campoChave = normalizarChaveCampo(nota.campo);

      const updateData: Record<string, unknown> = {
        notas: {
          [campoChave]: nota.valorNovo
        },
        atualizadoEm: admin.firestore.FieldValue.serverTimestamp()
      };

      if (nota.codigoUnicoAluno) {
        updateData.codigoUnicoAluno = codigoAluno;
      }

      batch.set(alunoDocRef, updateData, { merge: true });

      // Também atualiza o espelho privado do professor
      const alunoRefPrivado = db
        .collection('backups')
        .doc(userId)
        .collection('turmas')
        .doc(codigoTurmaLimpo)
        .collection('disciplinas')
        .doc(codigoDiscLimpo)
        .collection('alunos')
        .doc(codigoAluno);

      batch.set(alunoRefPrivado, updateData, { merge: true });

      const valorAntigo = notasAntigasPorCodigo.get(codigoAluno)?.[campoChave];
      const valorNovoLimpo = (nota.valorNovo ?? '').trim();

      let tipo: TipoAlteracaoNota;
      if (valorNovoLimpo === '') {
        tipo = 'NOTA_DELETADA';
      } else if (valorAntigo === undefined || valorAntigo === '') {
        tipo = 'NOTA_LANCADA';
      } else {
        tipo = 'NOTA_ALTERADA';
      }

      const alteracao: AlteracaoNota = {
        campo: campoChave,
        tipo,
        valorNovo: nota.valorNovo
      };

      const existente = alunosAfetados.get(codigoAluno);

      if (existente) {
        existente.notas[campoChave] = nota.valorNovo;
        existente.alteracoes.push(alteracao);
      } else {
        alunosAfetados.set(codigoAluno, {
          ref: alunoDocRef,
          codigoAluno,
          alunoNome: nota.alunoNome,
          notas: {
            [campoChave]: nota.valorNovo
          },
          alteracoes: [alteracao]
        });
      }
    }

    await batch.commit();

    const atualizacoesRtdb: Record<string, unknown> = {};
    const notificacoesAEnviar: {
      uids: string[];
      titulo: string;
      corpo: string;
      dadosExtra: Record<string, string>;
    }[] = [];
    const notificacoesCol = db.collection('notificacoesAluno');
    let notificacaoBatch = db.batch();
    let notificacaoBatchCount = 0;
    const notificacaoBatches: FirebaseFirestore.WriteBatch[] = [];

    function adicionarNotificacao(doc: Record<string, unknown>) {
      if (notificacaoBatchCount >= 400) {
        notificacaoBatches.push(notificacaoBatch);
        notificacaoBatch = db.batch();
        notificacaoBatchCount = 0;
      }
      notificacaoBatch.set(notificacoesCol.doc(), doc);
      notificacaoBatchCount++;
    }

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
          continue;
        }

        const uidsValidos = encarregados.filter(
          (uid): uid is string => typeof uid === 'string' && !!uid.trim()
        );

        for (const uid of uidsValidos) {
          const caminho =
            `notas_tempo_real/${uid}/` +
            `${alunoInfo.codigoAluno}/${codigoDiscLimpo}`;

          atualizacoesRtdb[`${caminho}/nomeDisciplina`] = disciplinaNome;
          atualizacoesRtdb[`${caminho}/professor`] = professorNome;
          atualizacoesRtdb[`${caminho}/codigoTurma`] = codigoTurmaLimpo;
          atualizacoesRtdb[`${caminho}/codigoDisciplina`] = codigoDiscLimpo;

          for (const [campoKey, valor] of Object.entries(alunoInfo.notas)) {
            atualizacoesRtdb[`${caminho}/notas/${campoKey}`] = valor;
          }

          atualizacoesRtdb[
            `${caminho}/atualizadoEm`
          ] = admin.database.ServerValue.TIMESTAMP;

          for (const alteracao of alunoInfo.alteracoes) {
            adicionarNotificacao({
              uid,
              codigoAluno: alunoInfo.codigoAluno,
              codigoTurma: codigoTurmaLimpo,
              turmaNome: data.turmaNome ?? '',
              disciplina: disciplinaNome,
              professorNome,
              tipo: alteracao.tipo,
              valorNota: alteracao.valorNovo,
              lida: false,
              timestamp: admin.firestore.FieldValue.serverTimestamp()
            });
          }
        }

        if (uidsValidos.length > 0) {
          const { titulo, corpo } = montarMensagemNotificacao(
            alunoInfo.alunoNome,
            disciplinaNome,
            alunoInfo.alteracoes
          );

          notificacoesAEnviar.push({
            uids: uidsValidos,
            titulo,
            corpo,
            dadosExtra: {
              tipo: alunoInfo.alteracoes[0].tipo,
              codigoAluno: alunoInfo.codigoAluno,
              codigoTurma: codigoTurmaLimpo,
              codigoDisciplina: codigoDiscLimpo,
              disciplina: disciplinaNome,
              turmaNome: data.turmaNome ?? '',
              professorNome
            }
          });
        }
      }
    }

    if (notificacaoBatchCount > 0) {
      notificacaoBatches.push(notificacaoBatch);
    }

    if (notificacaoBatches.length > 0) {
      await Promise.all(notificacaoBatches.map((b) => b.commit()));
    }

    if (Object.keys(atualizacoesRtdb).length > 0) {
      await rtdb.ref().update(atualizacoesRtdb);
    }

    if (notificacoesAEnviar.length > 0) {
      await Promise.allSettled(
        notificacoesAEnviar.map((n) =>
          enviarNotificacaoParaVarios(n.uids, n.titulo, n.corpo, n.dadosExtra)
        )
      ).then((resultados) => {
        const falhas = resultados.filter((r) => r.status === 'rejected');
        if (falhas.length > 0) {
          console.warn(
            `Falha ao enviar ${falhas.length} notificação(ões) de notas`
          );
        }
      });
    }

    return {
      success: true,
      totalProcessado: notas.length,
      tempoReal: Object.keys(atualizacoesRtdb).length > 0
    };
  }
);

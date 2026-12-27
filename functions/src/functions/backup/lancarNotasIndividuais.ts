import * as functions from 'firebase-functions/v2';
import * as admin from 'firebase-admin';
import { createHash } from 'node:crypto';
import { getDatabase } from 'firebase-admin/database';
import { enviarNotificacaoParaVarios } from '../notificacoes/enviarPush';
import { getUserPlanLevel } from '../debitoPay';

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
  operationId?: string;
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

function criarIdDeterministico(valor: string): string {
  return createHash('sha256').update(valor).digest('hex');
}

function campoCalculado(campo: string): boolean {
  const indice = Number(campo.replace('campo_', ''));
  return [3, 5, 9, 11, 15, 17].includes(indice);
}

function validarValorNota(valor: string): boolean {
  if (!valor || valor.trim() === '') return true;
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

    const planLevel = await getUserPlanLevel(userId);
    if (planLevel < 1) {
      functions.logger.warn('Tentativa de lançar notas sem plano ativo', { userId });
      return {
        success: false,
        totalProcessado: 0,
        tempoReal: false
      };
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

    for (const n of notas) {
      if (!validarValorNota(n.valorNovo)) {
        throw new functions.https.HttpsError(
          'invalid-argument',
          `Valor de nota inválido ('${n.valorNovo}'). A nota deve estar entre 0 e 20.`
        );
      }
      if (
        n.operationId !== undefined &&
        (typeof n.operationId !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(n.operationId))
      ) {
        throw new functions.https.HttpsError(
          'invalid-argument',
          'Identificador da operação de nota inválido.'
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

    for (const doc of alunosSnap.docs) {
      const codigoSalvo = normalizarCodigo(
        (doc.data().codigoUnicoAluno as string) ?? ''
      );

      if (codigoSalvo) {
        alunoRefPorCodigo.set(codigoSalvo, doc.ref);
      }
    }

    const atualizacoesRtdb: Record<string, unknown> = {};
    const notificacoesAEnviar: {
      uids: string[];
      titulo: string;
      corpo: string;
      dadosExtra: Record<string, string>;
    }[] = [];
    const notificacoesCol = db.collection('notificacoesAluno');
    const notasUnicas = new Map<string, NotaPendentePayload>();
    for (const nota of notas) {
      const codigoAluno = nota.codigoUnicoAluno
        ? normalizarCodigo(nota.codigoUnicoAluno)
        : nota.alunoId.toString();
      const campo = normalizarChaveCampo(nota.campo);
      notasUnicas.set(`${codigoAluno}:${campo}`, { ...nota, campo });
    }

    for (const nota of notasUnicas.values()) {
      const codigoAluno = nota.codigoUnicoAluno
        ? normalizarCodigo(nota.codigoUnicoAluno)
        : nota.alunoId.toString();
      const alunoDocRef =
        alunoRefPorCodigo.get(codigoAluno) ?? alunosCol.doc(codigoAluno);
      const alunoRefPrivado = db
        .collection('backups')
        .doc(userId)
        .collection('turmas')
        .doc(codigoTurmaLimpo)
        .collection('disciplinas')
        .doc(codigoDiscLimpo)
        .collection('alunos')
        .doc(codigoAluno);
      const campoChave = normalizarChaveCampo(nota.campo);
      const valorNovoLimpo = (nota.valorNovo ?? '').trim();
      const operationKey = nota.operationId ?? db.collection('_notaOperacoes').doc().id;
      const operationRef = nota.operationId
        ? disciplinaRef
            .collection('operacoesNota')
            .doc(criarIdDeterministico(`${operationKey}:${codigoAluno}:${campoChave}`))
        : null;
      const resultado = await db.runTransaction(async (transaction) => {
        const leituras = [transaction.get(alunoDocRef)];
        if (operationRef) leituras.push(transaction.get(operationRef));
        const snapshots = await Promise.all(leituras);
        const alunoDoc = snapshots[0];
        const operacaoDoc = operationRef ? snapshots[1] : undefined;

        if (operacaoDoc?.exists) return null;

        const alunoData = alunoDoc.data() ?? {};
        const notasAntigas = (alunoData.notas as Record<string, string>) ?? {};
        const valorAntigo = (notasAntigas[campoChave] ?? '').trim();
        const alterado = valorNovoLimpo !== valorAntigo;

        if (operationRef) {
          transaction.set(operationRef, {
            codigoAluno,
            campo: campoChave,
            valorNovo: valorNovoLimpo,
            criadoEm: admin.firestore.FieldValue.serverTimestamp()
          });
        }
        if (!alterado) return null;

        const updateData: Record<string, unknown> = {
          [`notas.${campoChave}`]: nota.valorNovo,
          atualizadoEm: admin.firestore.FieldValue.serverTimestamp()
        };
        if (nota.codigoUnicoAluno) updateData.codigoUnicoAluno = codigoAluno;

        transaction.set(alunoDocRef, updateData, { merge: true });
        transaction.set(alunoRefPrivado, updateData, { merge: true });

        const encarregados = Array.isArray(alunoData.encarregadosVinculados)
          ? alunoData.encarregadosVinculados
          : [];
        const uidsValidos = [...new Set(
          encarregados.filter(
            (uid): uid is string => typeof uid === 'string' && !!uid.trim()
          )
        )];

        if (!campoCalculado(campoChave)) {
          const tipo: TipoAlteracaoNota =
            valorNovoLimpo === ''
              ? 'NOTA_DELETADA'
              : valorAntigo === ''
                ? 'NOTA_LANCADA'
                : 'NOTA_ALTERADA';
          const notificationId = criarIdDeterministico(
            `${operationKey}:${codigoAluno}:${campoChave}`
          );

          for (const uid of uidsValidos) {
            const notificationRef = notificacoesCol.doc(
              criarIdDeterministico(`${notificationId}:${uid}`)
            );
            transaction.set(notificationRef, {
              uid,
              codigoAluno,
              codigoTurma: codigoTurmaLimpo,
              turmaNome: data.turmaNome ?? '',
              disciplina: disciplinaNome,
              professorNome,
              tipo,
              valorNota: nota.valorNovo,
              operationId: operationKey,
              campo: campoChave,
              lida: false,
              timestamp: admin.firestore.FieldValue.serverTimestamp()
            });
          }
        }

        return {
          codigoAluno,
          alunoNome: nota.alunoNome,
          campo: campoChave,
          valorNovo: nota.valorNovo,
          valorAntigo,
          uidsValidos
        };
      });

      if (!resultado) continue;

      for (const uid of resultado.uidsValidos) {
        const caminho =
          `notas_tempo_real/${uid}/${resultado.codigoAluno}/${codigoDiscLimpo}`;
        atualizacoesRtdb[`${caminho}/nomeDisciplina`] = disciplinaNome;
        atualizacoesRtdb[`${caminho}/professor`] = professorNome;
        atualizacoesRtdb[`${caminho}/codigoTurma`] = codigoTurmaLimpo;
        atualizacoesRtdb[`${caminho}/codigoDisciplina`] = codigoDiscLimpo;
        atualizacoesRtdb[`${caminho}/notas/${resultado.campo}`] = resultado.valorNovo;
        atualizacoesRtdb[`${caminho}/atualizadoEm`] =
          admin.database.ServerValue.TIMESTAMP;
      }

      if (!campoCalculado(resultado.campo) && resultado.uidsValidos.length > 0) {
        const tipo: TipoAlteracaoNota =
          resultado.valorNovo.trim() === ''
            ? 'NOTA_DELETADA'
            : resultado.valorAntigo === ''
              ? 'NOTA_LANCADA'
              : 'NOTA_ALTERADA';
        const alteracao: AlteracaoNota = {
          campo: resultado.campo,
          tipo,
          valorNovo: resultado.valorNovo
        };
        const { titulo, corpo } = montarMensagemNotificacao(
          resultado.alunoNome,
          disciplinaNome,
          [alteracao]
        );
        notificacoesAEnviar.push({
          uids: resultado.uidsValidos,
          titulo,
          corpo,
          dadosExtra: {
            tipo,
            codigoAluno: resultado.codigoAluno,
            codigoTurma: codigoTurmaLimpo,
            codigoDisciplina: codigoDiscLimpo,
            disciplina: disciplinaNome,
            turmaNome: data.turmaNome ?? '',
            professorNome,
            operationId: nota.operationId ?? ''
          }
        });
      }
    }

    if (Object.keys(atualizacoesRtdb).length > 0) {
      await rtdb.ref().update(atualizacoesRtdb);
    }

    if (notificacoesAEnviar.length > 0) {
      await Promise.allSettled(
        notificacoesAEnviar.map((n) =>
          enviarNotificacaoParaVarios(n.uids, n.titulo, n.corpo, n.dadosExtra)
        )
      );
    }

    return {
      success: true,
      totalProcessado: notas.length,
      tempoReal: Object.keys(atualizacoesRtdb).length > 0
    };
  }
);

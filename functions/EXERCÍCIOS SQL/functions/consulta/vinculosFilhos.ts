
import * as logger from "firebase-functions/logger";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";

const REGION = "us-central1";

interface FilhoVinculado {
  codigoAluno: string;
  alunoNome: string;
  alunoNumero: number;
  turmaNome: string;
  vinculadoEm: string | null;
}

// ─────────────────────────────────────────────────────────────────
//  Lista os filhos já vinculados ao encarregado logado.
//  Usada na tela inicial de "Consultar Notas".
// ─────────────────────────────────────────────────────────────────

export const listarFilhosVinculados = onCall(
  { region: REGION, enforceAppCheck: true },
  async (request): Promise<{ filhos: FilhoVinculado[] }> => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "É necessário fazer login para ver seus vínculos.");
    }

    const uid = request.auth.uid;
    const db  = admin.firestore();

    const snap = await db
      .collection("alunos_vinculados")
      .doc(uid)
      .collection("filhos")
      .orderBy("vinculadoEm", "desc")
      .get();

    const filhos: FilhoVinculado[] = snap.docs.map((doc) => {
      const data      = doc.data();
      const timestamp = data.vinculadoEm as FirebaseFirestore.Timestamp | undefined;
      return {
        codigoAluno:  (data.codigoAluno  as string) ?? doc.id,
        alunoNome:    (data.alunoNome    as string) ?? "",
        alunoNumero:  (data.alunoNumero  as number) ?? 0,
        turmaNome:    (data.turmaNome    as string) ?? "",
        vinculadoEm:  timestamp ? timestamp.toDate().toISOString() : null,
      };
    });

    return { filhos };
  }
);

// ─────────────────────────────────────────────────────────────────
//  Remove um vínculo (encarregado desvincula um aluno da lista).
//
//  ANTES: só apagava o documento em alunos_vinculados/{uid}/filhos/
//  {código}. Isso bastava enquanto a notificação de nota dependia de
//  consultar essa coleção via collectionGroup. Desde que
//  lancarNotasIndividuais passou a ler os uids direto de um array
//  encarregadosVinculados dentro do próprio documento do aluno (ver
//  consultarNotasPorCodigo.ts), remover só daqui deixaria o uid
//  "preso" nesse array — o encarregado continuaria recebendo
//  notificações mesmo depois de se desvincular.
//
//  AGORA: além de apagar o vínculo, localiza o(s) documento(s) do
//  aluno na nuvem (via o mesmo índice alunos_codigo → backups_codigo
//  usado na consulta) e remove o uid do array com arrayRemove.
// ─────────────────────────────────────────────────────────────────

export const removerVinculoFilho = onCall(
  { region: REGION, enforceAppCheck: true },
  async (request): Promise<{ sucesso: boolean }> => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "É necessário fazer login.");
    }

    const uid         = request.auth.uid;
    const codigoAluno = (request.data?.codigoAluno as string) ?? "";
    const codigoLimpo = codigoAluno.replace(/-/g, "").replace(/\s/g, "").toUpperCase();

    if (codigoLimpo.length !== 6 && codigoLimpo.length !== 10) {
      throw new HttpsError("invalid-argument", "Código inválido.");
    }

    const db = admin.firestore();

    // Apaga o vínculo em si — sempre, mesmo que a limpeza do array abaixo
    // falhe por algum motivo (documento do aluno já não existe mais, etc).
    await db
      .collection("alunos_vinculados")
      .doc(uid)
      .collection("filhos")
      .doc(codigoLimpo)
      .delete();

    // Remove o uid do array encarregadosVinculados no(s) documento(s) do
    // aluno. Não bloqueante — se falhar, o vínculo já foi removido (o
    // encarregado não vê mais o aluno na lista dele), e o pior caso é uma
    // notificação a mais chegando até a próxima limpeza; não vale falhar
    // a operação toda por causa disto.
    //
    // IMPORTANTE: o documento do aluno existe em DUAS árvores espelhadas
    // (ver criarBackupTurma.ts — alunoRef vs alunoCodigoRef, escritos
    // juntos em todo backup):
    //   - backups_codigo/{codigoTurma}/disciplinas/{disc}/alunos/{aluno}
    //     → árvore pública, varrida abaixo.
    //   - backups/{professorUid}/turmas/{codigoTurma}/disciplinas/{disc}/alunos/{aluno}
    //     → árvore privada, é a que lancarNotasIndividuais lê de fato
    //       para decidir quem notificar. Precisa do arrayRemove também
    //       aqui, senão o uid fica "preso" do lado que importa mesmo
    //       depois do encarregado se desvincular.
    try {
      const indexSnap = await db.collection("alunos_codigo").doc(codigoLimpo).get();
      const codigoTurma = indexSnap.exists
        ? (indexSnap.data()?.codigoTurma as string | undefined)
        : undefined;

      if (codigoTurma) {
        const codigoTurmaLimpo = codigoTurma.replace(/-/g, "").toUpperCase();
        const backupCodigoRef  = db.collection("backups_codigo").doc(codigoTurmaLimpo);
        const professorUid     = (await backupCodigoRef.get()).data()?.userId as string | undefined;
        const disciplinasSnap  = await backupCodigoRef.collection("disciplinas").get();

        const batch = db.batch();
        let algumEncontrado = false;

        for (const discDoc of disciplinasSnap.docs) {
          const codigoDisc = (discDoc.data().codigoUnico as string) ?? discDoc.id;
          const alunosSnap = await discDoc.ref.collection("alunos").get();
          for (const alunoDoc of alunosSnap.docs) {
            const codigoSalvo = (alunoDoc.data().codigoUnicoAluno as string) ?? "";
            const codigoSalvoLimpo = codigoSalvo.replace(/-/g, "").toUpperCase();
            if (codigoSalvoLimpo === codigoLimpo) {
              algumEncontrado = true;
              batch.set(
                alunoDoc.ref,
                { encarregadosVinculados: admin.firestore.FieldValue.arrayRemove(uid) },
                { merge: true }
              );

              // Espelho privado — mesmo aluno, mesma disciplina, na árvore
              // do professor dono da turma.
              if (professorUid) {
                const alunoRefPrivado = db
                  .collection("backups").doc(professorUid)
                  .collection("turmas").doc(codigoTurmaLimpo)
                  .collection("disciplinas").doc(codigoDisc.replace(/-/g, "").toUpperCase())
                  .collection("alunos").doc(codigoSalvoLimpo);
                batch.set(
                  alunoRefPrivado,
                  { encarregadosVinculados: admin.firestore.FieldValue.arrayRemove(uid) },
                  { merge: true }
                );
              }
            }
          }
        }

        if (algumEncontrado) await batch.commit();
      }
    } catch (err) {
      logger.error("Falha ao remover uid do array encarregadosVinculados (não bloqueante)", {
        uid, codigoLimpo, err,
      });
    }

    logger.info("Vínculo removido", { uid, codigoLimpo });
    return { sucesso: true };
  }
);

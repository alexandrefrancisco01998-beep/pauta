import { onSchedule } from "firebase-functions/v2/scheduler";
import * as logger from "firebase-functions/logger";
import { admin } from "../../shared/admin";
import { enviarNotificacaoParaUsuario } from "./enviarPush";

export const notificarInatividade1Dia = onSchedule(
  {
    schedule: "0 10 * * *",
    timeZone: "Africa/Maputo",
    memory: "256MiB",
  },
  async () => {
    logger.info("Verificando utilizadores inativos há 1 dia...");

    const rtdb = admin.database();
    const firestore = admin.firestore();
    const agora = Date.now();
    const umDiaMs = 24 * 60 * 60 * 1000;
    const doisDiasMs = 48 * 60 * 60 * 1000;

    try {
      const snapshot = await rtdb.ref("users").get();
      if (!snapshot.exists()) {
        logger.info("Nenhum utilizador encontrado no Realtime Database.");
        return;
      }

      let totalNotificados = 0;
      const promessas: Promise<void>[] = [];

      snapshot.forEach((childSnap) => {
        const uid = childSnap.key;
        if (!uid) return;

        const presenca = childSnap.child("presenca").val();
        const ultimoOnline = Number(presenca?.ultimo_online) || 0;
        if (!ultimoOnline) return;

        const tempoInativo = agora - ultimoOnline;

        if (tempoInativo >= umDiaMs && tempoInativo < doisDiasMs) {
          promessas.push(
            (async () => {
              const inatividadeDoc = await firestore
                .collection("users")
                .doc(uid)
                .collection("notificacoes_inativo")
                .doc("1_dia")
                .get();

              if (inatividadeDoc.exists) {
                const enviadoEm = Number(inatividadeDoc.data()?.enviadoEm) || 0;
                if (agora - enviadoEm < umDiaMs) {
                  return;
                }
              }

              const userDoc = await firestore.collection("users").doc(uid).get();
              const nome = userDoc.data()?.name || "Professor";
              const primeiroNome = nome.trim().split(" ")[0];

              const titulo = `Sentimos a sua falta, Prof. ${primeiroNome}! 📚`;
              const corpo = "Faz 1 dia que não entra na app. Acesse hoje para verificar as notas, faltas e atas das suas turmas.";

              const sucesso = await enviarNotificacaoParaUsuario(uid, titulo, corpo, {
                tipo: "BOAS_VINDAS_INATIVIDADE",
                diasInativo: "1",
              });

              if (sucesso) {
                totalNotificados++;
                await firestore
                  .collection("users")
                  .doc(uid)
                  .collection("notificacoes_inativo")
                  .doc("1_dia")
                  .set({
                    enviadoEm: agora,
                    sucesso: true,
                  });
              }
            })()
          );
        }
      });

      await Promise.allSettled(promessas);
      logger.info(`Concluído: ${totalNotificados} utilizadores inativos notificados.`);
    } catch (err) {
      logger.error("Erro na verificação de inatividade", { err });
    }
  }
);

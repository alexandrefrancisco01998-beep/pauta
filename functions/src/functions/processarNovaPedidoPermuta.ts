import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { db, FieldValue } from "../shared/admin";
import { notificarUsuario } from "../shared/helpers";
import { calcularProbabilidade } from "../shared/vizinhos";

export const processarNovaPedidoPermuta = onDocumentCreated(
    "permuta_requests/{pedidoId}",
    async (event) => {
        const novoPedido = event.data?.data();
        const novoPedidoId = event.params.pedidoId;
        if (!novoPedido) return;

        console.log(`[PermutaMoz] Novo pedido: ${novoPedidoId} — ${novoPedido.currentDistrict} → ${novoPedido.desiredDistricts?.[0]}`);

        // Buscar todos os pedidos activos
        const snap = await db.collection("permuta_requests")
            .where("status", "==", "active")
            .get();

        const notificacoesEnviadas: string[] = [];
        const matchesSalvos: object[] = [];

        for (const doc of snap.docs) {
            if (doc.id === novoPedidoId) continue;
            const outroPedido = doc.data();

            const match = calcularProbabilidade(novoPedido, outroPedido);
            if (!match) continue;

            console.log(`[PermutaMoz] Match encontrado: ${match.tipo} (${match.score}%) com ${doc.id}`);

            // Guardar match no Firestore para histórico
            const matchDoc = {
                pedidoAId:   novoPedidoId,
                pedidoBId:   doc.id,
                distritoA:   novoPedido.currentDistrict,
                destinoA:    novoPedido.desiredDistricts?.[0],
                distritoB:   outroPedido.currentDistrict,
                destinoB:    outroPedido.desiredDistricts?.[0],
                score:       match.score,
                tipo:        match.tipo,
                razao:       match.razao,
                criadoEm:    FieldValue.serverTimestamp(),
                status:      "pendente",
            };
            await db.collection("permuta_matches").add(matchDoc);
            matchesSalvos.push(matchDoc);

            // Notificar o dono do novo pedido sobre o outro
            await notificarUsuario(
                novoPedido.userId,
                match.notificacaoTitulo,
                match.notificacaoBody,
                {
                    type:       "permuta_match",
                    matchTipo:  match.tipo,
                    score:      String(match.score),
                    pedidoId:   doc.id,
                    distrito:   outroPedido.currentDistrict,
                    destino:    outroPedido.desiredDistricts?.[0] ?? "",
                    contacto:   outroPedido.contact ?? "",
                }
            );

            // Notificar o dono do pedido existente sobre o novo
            const matchInverso = calcularProbabilidade(outroPedido, novoPedido);
            if (matchInverso) {
                await notificarUsuario(
                    outroPedido.userId,
                    matchInverso.notificacaoTitulo,
                    matchInverso.notificacaoBody,
                    {
                        type:       "permuta_match",
                        matchTipo:  matchInverso.tipo,
                        score:      String(matchInverso.score),
                        pedidoId:   novoPedidoId,
                        distrito:   novoPedido.currentDistrict,
                        destino:    novoPedido.desiredDistricts?.[0] ?? "",
                        contacto:   novoPedido.contact ?? "",
                    }
                );
                notificacoesEnviadas.push(outroPedido.userId);
            }
        }

        // Actualizar o novo pedido com número de matches encontrados
        await db.collection("permuta_requests").doc(novoPedidoId).update({
            matchesEncontrados: matchesSalvos.length,
            ultimaVerificacao:  FieldValue.serverTimestamp(),
        });

        console.log(`[PermutaMoz] Concluído: ${matchesSalvos.length} matches, ${notificacoesEnviadas.length} notificações enviadas`);
    }
);

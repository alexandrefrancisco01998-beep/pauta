import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db, FieldValue } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import * as admin from "firebase-admin";
import { getUserPlanLevel } from "./debitoPay";

export const adicionarProfessor = onCall(async (request: CallableRequest) => {
    exigirAuth(request.auth);

    const { escolaId, email } = request.data as {
        escolaId: string;
        email: string;
    };

    if (!escolaId || !email) {
        throw new HttpsError("invalid-argument", "escolaId e email são obrigatórios.");
    }

    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(email)) {
        throw new HttpsError("invalid-argument", "Formato de email inválido.");
    }

    const escolaDoc = await db.collection("escolas").doc(escolaId).get();
    if (!escolaDoc.exists) {
        throw new HttpsError("not-found", "Escola não encontrada.");
    }

    const escolaData = escolaDoc.data()!;

    const callerId = request.auth!.uid;

    // Validação de plano: Requer Super Escola (nível >= 3)
    const planLevel = await getUserPlanLevel(callerId);
    if (planLevel < 3) {
        throw new HttpsError("permission-denied", "A gestão e adição de professores na escola requer o plano Super Escola.");
    }
    const isPedagogico =
        escolaData.pedagogicoId === callerId ||
        (escolaData.pedagogicosIds as string[] ?? []).includes(callerId);

    if (!isPedagogico) {
        throw new HttpsError("permission-denied", "Apenas o criador da escola pode adicionar professores.");
    }

    let professorRecord: admin.auth.UserRecord;
    try {
        professorRecord = await admin.auth().getUserByEmail(email);
    } catch (e: any) {
        if (e.code === "auth/user-not-found") {
            throw new HttpsError("not-found", "Nenhum utilizador encontrado com este email.");
        }
        throw new HttpsError("internal", "Erro ao procurar utilizador.");
    }

    const professorId = professorRecord.uid;

    const professoresIds: string[] = escolaData.professoresIds ?? [];
    if (professoresIds.includes(professorId)) {
        throw new HttpsError("already-exists", "Este professor já está adicionado à escola.");
    }

    if (professorId === callerId) {
        throw new HttpsError("invalid-argument", "Não podes adicionar-te a ti próprio como professor.");
    }

    // ✅ Corrigido: .doc() em vez de .document()
    const professorDoc = await db.collection("users").doc(professorId).get();
    const professorData = professorDoc.data() ?? {};

    await db.collection("escolas").doc(escolaId).update({
        professoresIds: FieldValue.arrayUnion(professorId),
        membrosVinculadosIds: FieldValue.arrayUnion(professorId),
    });

    await db.collection("users").doc(professorId).update({
        escolasIds: FieldValue.arrayUnion(escolaId),
    });

    return {
        sucesso: true,
        message: `Professor ${professorData.nome ?? email} adicionado com sucesso!`,
        professor: {
            id: professorId,
            nome: professorData.nome ?? "",
            foto: professorData.foto ?? "",
            email: email,
        },
    };
});
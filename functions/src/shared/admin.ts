import { getFirestore, FieldValue, Transaction } from "firebase-admin/firestore";
import { getDatabase } from "firebase-admin/database";
import { getMessaging } from "firebase-admin/messaging";
import * as admin from "firebase-admin";

if (!admin.apps.length) {
  admin.initializeApp();
}

export const db = getFirestore();
export const rtdb = getDatabase();
export { FieldValue, Transaction, admin };

package com.ap.pautaa.mapas.mapas

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Persistência do Nível de Cumprimento de programas de ensino para SALAS ONLINE —
 * mesmo modelo de dados de [NivelCumprimento], mas gravado no Firestore em vez de
 * SQLite local, para sincronizar entre aparelhos/professores da mesma sala.
 *
 * Esquema:
 *   salas/{salaId}/nivelCumprimento/{trimestre}
 *       disciplinas: Map<String, Map<String, Any>>   // nome da disciplina -> { "0": {ap,ad}, "1": {...}, ... }
 *
 * Cada célula é identificada por (disciplina, classeIndex de 0 a 5). Gravações são
 * feitas com merge, para que editar uma célula não apague as outras.
 */
object NivelCumprimentoOnlineRepository {

    private const val TAG = "NivelCumprimentoOnline"

    private fun docTrimestre(firestore: FirebaseFirestore, salaId: String, trimestre: Int) =
        firestore.collection("salas")
            .document(salaId)
            .collection("nivelCumprimento")
            .document(trimestre.toString())

    /**
     * Nomes de disciplina podem conter "." ou outros caracteres problemáticos como chave
     * de mapa aninhado nos caminhos de campo do Firestore (FieldPath). Codifica para uma
     * chave segura, mantendo um separador estável e reversível não é necessário aqui pois
     * a leitura sempre casa pela lista de nomes já vinda das disciplinas cadastradas.
     */
    private fun chaveSegura(nomeDisciplina: String): String =
        nomeDisciplina.replace(".", "␟").replace("/", "␞").replace("~", "␝")

    private fun destravarChave(chave: String): String =
        chave.replace("␟", ".").replace("␞", "/").replace("␝", "~")

    /**
     * Lê os dados guardados para (salaId, trimestre), usando `nomesDisciplinas` como base
     * das linhas — assim, se uma disciplina for adicionada/removida na sala, a tabela
     * acompanha, preservando os valores já digitados para as que continuam.
     */
    suspend fun buscar(
        firestore: FirebaseFirestore,
        salaId: String,
        trimestre: Int,
        nomesDisciplinas: List<String>,
        classeIndex: Int? = null
    ): NivelCumprimento {
        val salvos = mutableMapOf<Pair<String, Int>, ApAd>()

        try {
            val snapshot = docTrimestre(firestore, salaId, trimestre).get().await()
            @Suppress("UNCHECKED_CAST")
            val disciplinasMap = snapshot.get("disciplinas") as? Map<String, Map<String, Any?>>
            disciplinasMap?.forEach { (chaveDisciplina, porClasse) ->
                val nomeDisciplina = destravarChave(chaveDisciplina)
                porClasse.forEach { (classeIndexStr, valor) ->
                    val classeIndex = classeIndexStr.toIntOrNull() ?: return@forEach
                    @Suppress("UNCHECKED_CAST")
                    val mapaCelula = valor as? Map<String, Any?>
                    val ap = (mapaCelula?.get("ap") as? Number)?.toInt() ?: 0
                    val ad = (mapaCelula?.get("ad") as? Number)?.toInt() ?: 0
                    salvos[nomeDisciplina to classeIndex] = ApAd(ap, ad)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar nível de cumprimento (sala=$salaId, trimestre=$trimestre): ${e.message}")
        }

        val nomesComEspacos = nomesDisciplinas.toMutableList()
        val quantidadeEsperada = classeIndex
            ?.let { quantidadeDisciplinasPorClasse(it + 1) }
        if (quantidadeEsperada != null) {
            while (nomesComEspacos.size < quantidadeEsperada) {
                nomesComEspacos += "Disciplina ${nomesComEspacos.size + 1}"
            }
        }

        val linhas = nomesComEspacos.map { nome ->
            val porClasse = MutableList(12) { indiceClasse ->
                salvos[nome to indiceClasse] ?: ApAd()
            }
            LinhaNivelCumprimento(nome, porClasse)
        }.toMutableList()

        return NivelCumprimento(linhas)
    }

    /** Grava (com merge) uma única célula — apenas se o valor de ap ou ad tiver mudado. */
    suspend fun salvarCelula(
        firestore: FirebaseFirestore,
        salaId: String,
        trimestre: Int,
        disciplina: String,
        classeIndex: Int,
        ap: Int,
        ad: Int,
        valorAnterior: ApAd? = null
    ) {
        if (valorAnterior != null && valorAnterior.ap == ap && valorAnterior.ad == ad) {
            // Célula não sofreu alteração real — evita pedido de rede ao Firestore.
            return
        }

        val dados = mapOf(
            "disciplinas" to mapOf(
                chaveSegura(disciplina) to mapOf(
                    classeIndex.toString() to mapOf("ap" to ap, "ad" to ad)
                )
            )
        )
        try {
            docTrimestre(firestore, salaId, trimestre)
                .set(dados, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao salvar célula (sala=$salaId, disciplina=$disciplina): ${e.message}")
        }
    }
}

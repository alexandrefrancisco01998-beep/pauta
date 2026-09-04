package com.ap.pautaa.main.ui.notas

/**
 * Contrato mínimo que o [NotaScreen] (UI da grelha de notas) precisa de um
 * "store" de notas — implementado por [NotasStore] (disciplinas locais,
 * SQLite) e por [NotasStoreOnline] (disciplinas de salas online, Firestore).
 *
 * Extrair esta interface permite reutilizar o MESMO NotaScreen para os dois
 * casos, sem duplicar a UI da tabela/grelha.
 */
interface INotasStore {
    val pronto: Boolean

    fun valor(alunoId: Long, campo: Int): String

    fun editar(alunoId: Long, alunoNome: String, campo: Int, valor: String)

    fun recalcularTrimestre(
        alunoId: Long,
        nome: String,
        trimestre: Int,
        onMTAtualizada: suspend (alunoId: Long, nome: String, trimestre: Int, mt: Float?) -> Unit
    )

    fun mediaFinal(alunoId: Long): Float?

    fun progresso(alunoId: Long): Pair<Int, Int>
}

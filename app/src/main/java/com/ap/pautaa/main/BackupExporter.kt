package com.ap.pautaa.main

import com.ap.pautaa.dao.TurmaDao
import com.ap.pautaa.dao.NotaDao
import com.ap.pautaa.AlunoHelper
import org.json.JSONArray
import org.json.JSONObject

object BackupExporter {

    suspend fun gerarBackupJson(
        turmaId: Long,
        turmaDao: TurmaDao,
        alunoHelper: AlunoHelper,
        notaDao: NotaDao
    ): String {

        // Buscar a turma
        val turma = turmaDao.getTurmaById(turmaId)
            ?: return "{}"

        // Buscar alunos
        val alunos = alunoHelper.getAlunosByTurma(turmaId)

        // Criar JSON da turma
        val jsonTurma = JSONObject().apply {
            put("id", turma.id)
            put("nome", turma.nome ?: "")

        }

        val jsonAlunos = JSONArray()

        for (aluno in alunos) {

            val jsonAluno = JSONObject().apply {
                put("id", aluno.id)
                put("nome", aluno.nome)
                put("genero", aluno.genero)
                put("idade", aluno.idade)
                put("numero", aluno.numero)
                put("disciplinaId", aluno.disciplinaId)
                put("tem_deficiencia", aluno.temDeficiencia)
                put("tipo_deficiencia", aluno.tipoDeficiencia)
                put("eh_orfao", aluno.ehOrfao)
                put("tipo_orfao", aluno.tipoOrfao)
            }

            // Buscar todas as notas daquele aluno
            val notasAluno = notaDao.getNotasByAlunoId(
                alunoId = aluno.id,
                disciplinaId = aluno.disciplinaId
            )

            val jsonNotas = JSONArray()

            for (nota in notasAluno) {
                val jsonNota = JSONObject().apply {
                    put("id", nota.id)
                    put("alunoId", nota.alunoId)
                    put("disciplinaId", nota.disciplinaId)
                    put("campoIndice", nota.campoIndice)
                    put("valor", nota.valor)
                }
                jsonNotas.put(jsonNota)
            }

            jsonAluno.put("notas", jsonNotas)
            jsonAlunos.put(jsonAluno)
        }

        // Raiz final
        val raiz = JSONObject().apply {
            put("turma", jsonTurma)
            put("alunos", jsonAlunos)
        }

        return raiz.toString(4)
    }
}

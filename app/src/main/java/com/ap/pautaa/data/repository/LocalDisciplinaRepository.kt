package com.ap.pautaa.data.repository

import androidx.lifecycle.asFlow
import com.ap.pautaa.dao.DisciplinaDao
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.domain.model.DisciplinaModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalDisciplinaRepository(
    private val disciplinaDao: DisciplinaDao
) : DisciplinaRepository {

    override fun getDisciplinas(parentId: String): Flow<List<DisciplinaModel>> {
        val turmaId = parentId.toLongOrNull() ?: 0L

        return disciplinaDao.buscarPorTurmaId(turmaId).asFlow().map { lista ->
            lista.map { entity ->
                DisciplinaModel(
                    id = entity.id.toString(),
                    nome = entity.nome,
                    professor = entity.prof,
                    cargaHoraria = entity.nomecarga,
                    detalhes = entity.descricao,
                    turmaId = entity.turmaId,
                    codigoUnico = entity.codigo_unico
                )
            }
        }
    }

    override suspend fun adicionarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit> = runCatching {
        disciplinaDao.inserir(
            Disciplina(
                nome = disciplina.nome,
                prof = disciplina.professor,
                nomecarga = disciplina.cargaHoraria,
                descricao = disciplina.detalhes,
                turmaId = parentId.toLongOrNull() ?: 0L,
                codigo_unico = disciplina.codigoUnico
            )
        )
    }

    override suspend fun atualizarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit> = runCatching {
        val idLong = disciplina.id.toLongOrNull() ?: 0L
        val existente = disciplinaDao.buscarPorId(idLong)
        val codigoUnicoManter = disciplina.codigoUnico ?: existente?.codigo_unico

        disciplinaDao.atualizar(
            Disciplina(
                id = idLong,
                nome = disciplina.nome,
                prof = disciplina.professor,
                nomecarga = disciplina.cargaHoraria,
                descricao = disciplina.detalhes,
                turmaId = parentId.toLongOrNull() ?: 0L,
                codigo_unico = codigoUnicoManter
            )
        )
    }

    override suspend fun deletarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit> = runCatching {
        disciplinaDao.deletar(
            Disciplina(
                id = disciplina.id.toLongOrNull() ?: 0L,
                nome = disciplina.nome,
                prof = disciplina.professor,
                nomecarga = disciplina.cargaHoraria,
                descricao = disciplina.detalhes,
                turmaId = parentId.toLongOrNull() ?: 0L,
                codigo_unico = disciplina.codigoUnico
            )
        )
    }
}

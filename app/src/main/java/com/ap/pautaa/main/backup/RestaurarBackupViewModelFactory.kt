package com.ap.pautaa.main.backup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase

/**
 * Factory simples para o RestaurarBackupViewModel, já que ele recebe
 * dependências (Context, AppDatabase, AlunoHelper) que o
 * ViewModelProvider padrão não sabe montar sozinho.
 */
class RestaurarBackupViewModelFactory(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RestaurarBackupViewModel::class.java)) {
            return RestaurarBackupViewModel(
                context = context.applicationContext,
                appDatabase = appDatabase,
                alunoHelper = alunoHelper
            ) as T
        }
        throw IllegalArgumentException("ViewModel desconhecido: ${modelClass.name}")
    }
}

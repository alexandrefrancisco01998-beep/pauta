package com.ap.pautaa.main.backup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R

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
        throw IllegalArgumentException(
            context.getString(R.string.backup_factory_viewmodel_desconhecido, modelClass.name)
        )
    }
}
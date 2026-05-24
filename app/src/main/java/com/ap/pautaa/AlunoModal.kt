
package com.ap.pautaa

import android.content.Context
import android.os.Bundle
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.floatingactionbutton.FloatingActionButton


class AlunoModal(
    context: Context,
    private val alunoId: Long
) : BottomSheetDialog(context) {

    private lateinit var recyclerView: RecyclerView
    private lateinit var fabAddNota: FloatingActionButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.aluno_modal)
    }
    }
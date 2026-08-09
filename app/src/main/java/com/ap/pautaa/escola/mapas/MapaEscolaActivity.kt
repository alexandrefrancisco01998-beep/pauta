package com.ap.pautaa.escola.mapas

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.ap.pautaa.notas.PautaaTheme

/**
 * Host único para os dois mapas. Qual mapa mostrar vem por Intent extra,
 * já que cada clique (Estatístico / Aproveitamento) é independente.
 */
class MapaEscolaActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val escolaId = intent.getStringExtra(EXTRA_ESCOLA_ID) ?: ""
        val tipo = intent.getStringExtra(EXTRA_TIPO_MAPA) ?: TIPO_ESTATISTICO

        setContent {
            PautaaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    when (tipo) {
                        TIPO_APROVEITAMENTO -> MapaAproveitamentoScreen(
                            escolaId = escolaId,
                            onVoltar = { finish() }
                        )
                        else -> MapaEstatisticoScreen(
                            escolaId = escolaId,
                            onVoltar = { finish() }
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_ESCOLA_ID = "ESCOLA_ID"
        private const val EXTRA_TIPO_MAPA = "TIPO_MAPA"
        const val TIPO_ESTATISTICO = "estatistico"
        const val TIPO_APROVEITAMENTO = "aproveitamento"

        fun abrirMapaEstatistico(context: Context, escolaId: String) {
            context.startActivity(
                Intent(context, MapaEscolaActivity::class.java)
                    .putExtra(EXTRA_ESCOLA_ID, escolaId)
                    .putExtra(EXTRA_TIPO_MAPA, TIPO_ESTATISTICO)
            )
        }

        fun abrirMapaAproveitamento(context: Context, escolaId: String) {
            context.startActivity(
                Intent(context, MapaEscolaActivity::class.java)
                    .putExtra(EXTRA_ESCOLA_ID, escolaId)
                    .putExtra(EXTRA_TIPO_MAPA, TIPO_APROVEITAMENTO)
            )
        }
    }
}

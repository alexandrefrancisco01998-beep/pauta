package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.webkit.WebView

class WebViewActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_defice)

        val webView: WebView = findViewById(R.id.webView)

        // Configurações do WebView
        webView.settings.javaScriptEnabled = true

        // Obter o caminho do arquivo HTML do aluno
        val alunoHtmlPath = intent.getStringExtra("aluno_html_path")

        // Carregar o arquivo HTML no WebView
        webView.loadUrl("file:///$alunoHtmlPath")
    }
}

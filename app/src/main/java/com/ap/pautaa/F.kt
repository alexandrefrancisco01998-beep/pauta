package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient

class F : BaseActivity() {

    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.f)

        webView = findViewById(R.id.webView)
        setupWebView()
        loadRegulamentoContent()
    }

    private fun setupWebView() {
        webView.webViewClient = WebViewClient()
        webView.settings.apply {
            javaScriptEnabled = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            loadWithOverviewMode = true
            useWideViewPort = true
        }
    }

    private fun loadRegulamentoContent() {
        val htmlContent = """
            <!DOCTYPE html>
            <html lang="pt-BR">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>Regulamento</title>
                <style>
                    body {
                        font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
                        margin: 0;
                        padding: 20px;
                        background-color: #f5f5f5;
                        line-height: 1.6;
                    }
                    
                    .header {
                        background-color: #1a1a1a;
                        color: white;
                        padding: 15px;
                        margin: -20px -20px 20px -20px;
                        display: flex;
                        align-items: center;
                        justify-content: space-between;
                    }
                    
                    .header h1 {
                        margin: 0;
                        font-size: 18px;
                        font-weight: 500;
                    }
                    
                    .back-arrow {
                        font-size: 24px;
                        cursor: pointer;
                    }
                    
                    .actions {
                        display: flex;
                        gap: 15px;
                    }
                    
                    .action-btn {
                        background: none;
                        border: none;
                        color: white;
                        font-size: 20px;
                        cursor: pointer;
                    }
                    
                    .container {
                        background: white;
                        border-radius: 8px;
                        padding: 25px;
                        margin-bottom: 20px;
                        box-shadow: 0 2px 8px rgba(0,0,0,0.1);
                    }
                    
                    .article {
                        margin-bottom: 35px;
                        border-bottom: 1px solid #e0e0e0;
                        padding-bottom: 25px;
                    }
                    
                    .article:last-child {
                        border-bottom: none;
                        padding-bottom: 0;
                    }
                    
                    .article-title {
                        font-weight: bold;
                        text-align: center;
                        margin-bottom: 8px;
                        font-size: 16px;
                        color: #333;
                    }
                    
                    .article-subtitle {
                        text-align: center;
                        font-weight: bold;
                        margin-bottom: 15px;
                        color: #666;
                        font-size: 14px;
                    }
                    
                    .article-content {
                        text-align: justify;
                        margin-bottom: 20px;
                        color: #333;
                        font-size: 14px;
                    }
                    
                    .formula {
                        text-align: center;
                        margin: 20px 0;
                        padding: 15px;
                        background-color: #f8f9fa;
                        border-left: 4px solid #007bff;
                        font-family: 'Times New Roman', serif;
                        font-size: 16px;
                        border-radius: 4px;
                    }
                    
                    .formula-label {
                        font-weight: bold;
                        margin-bottom: 10px;
                    }
                    
                    .ordered-list {
                        padding-left: 20px;
                        margin: 15px 0;
                    }
                    
                    .ordered-list li {
                        margin-bottom: 8px;
                        text-align: justify;
                        color: #333;
                        font-size: 14px;
                    }
                    
                    .seal {
                        position: fixed;
                        bottom: 20px;
                        right: 20px;
                        width: 80px;
                        height: 80px;
                        border: 2px solid #ccc;
                        border-radius: 50%;
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        background: rgba(255,255,255,0.9);
                        font-size: 10px;
                        text-align: center;
                        color: #666;
                    }
                    
                    @media (max-width: 768px) {
                        body {
                            padding: 10px;
                        }
                        
                        .container {
                            padding: 15px;
                        }
                        
                        .header {
                            margin: -10px -10px 15px -10px;
                        }
                    }
                </style>
            </head>
            <body>
             
                <div class="container">
                    <div class="article">
                        <div class="article-title">Artigo 32</div>
                        <div class="article-subtitle">(Média das Avaliações Contínuas e Sistemáticas)</div>
                        <div class="article-content">
                            A Média dos Resultados das Avaliações Contínuas e Sistemáticas (MACS) obtém-se pela soma das ACS dividida pelo número total das avaliações realizadas, sendo uma delas a média das avaliações práticas (TPC, verificação do portfólio/cadernos, relatório de visita de estudo, testes orais, resolução de exercícios na sala de aula, etc.).
                        </div>
                        <div class="formula">
                            <div class="formula-label">MACS =</div>
                            <div>1°ACS + 2°ACS + ... + nACS</div>
                            <div style="border-top: 1px solid #333; margin: 5px 20px;">n</div>
                        </div>
                    </div>

                    <div class="article">
                        <div class="article-title">Artigo 33</div>
                        <div class="article-subtitle">(Média Trimestral)</div>
                        <div class="article-content">
                            A Média Trimestral (MT) é igual a duas vezes a Média das Avaliações Contínuas e Sistemáticas mais a Avaliação Trimestral (AT), dividida por três.
                        </div>
                        <div class="formula">
                            <div class="formula-label">MT =</div>
                            <div>2MACS + AT</div>
                            <div style="border-top: 1px solid #333; margin: 5px 20px;">3</div>
                        </div>
                    </div>

                    <div class="article">
                        <div class="article-title">Artigo 34</div>
                        <div class="article-subtitle">(Média de Frequência por Disciplina)</div>
                        <div class="article-content">
                            A Média de Frequência por Disciplina (MFrD) obtém-se pela soma das médias trimestrais, dividida por três.
                        </div>
                        <div class="formula">
                            <div class="formula-label">MFrD =</div>
                            <div>MT1 + MT2 + MT3</div>
                            <div style="border-top: 1px solid #333; margin: 5px 20px;">3</div>
                        </div>
                    </div>

                    <div class="article">
                        <div class="article-title">Artigo 35</div>
                        <div class="article-subtitle">(Nota por Disciplina)</div>
                        <ol class="ordered-list">
                            <li>A Nota por Disciplina (ND) é a média de frequência por disciplina da última classe do Ciclo.</li>
                        </ol>
                    </div>
                </div>

                <div class="seal">
                    SELO<br>OFICIAL
                </div>

                <script>
                    // Adicionar funcionalidade de voltar
                    document.querySelector('.back-arrow').addEventListener('click', function() {
                        if (typeof Android !== 'undefined' && Android.goBack) {
                            Android.goBack();
                        } else {
                            window.history.back();
                        }
                    });

                    // Funcionalidade dos botões de ação
                    document.querySelectorAll('.action-btn').forEach(function(btn, index) {
                        btn.addEventListener('click', function() {
                            switch(index) {
                                case 0: // Compartilhar
                                    if (typeof Android !== 'undefined' && Android.shareContent) {
                                        Android.shareContent('Regulamento Acadêmico');
                                    }
                                    break;
                                case 1: // Favoritar
                                    if (typeof Android !== 'undefined' && Android.toggleFavorite) {
                                        Android.toggleFavorite();
                                    }
                                    break;
                                case 2: // Menu
                                    if (typeof Android !== 'undefined' && Android.showMenu) {
                                        Android.showMenu();
                                    }
                                    break;
                            }
                        });
                    });

                    // Smooth scroll para links internos
                    document.addEventListener('DOMContentLoaded', function() {
                        const links = document.querySelectorAll('a[href^="#"]');
                        links.forEach(function(link) {
                            link.addEventListener('click', function(e) {
                                e.preventDefault();
                                const target = document.querySelector(this.getAttribute('href'));
                                if (target) {
                                    target.scrollIntoView({
                                        behavior: 'smooth'
                                    });
                                }
                            });
                        });
                    });
                </script>
            </body>
            </html>
        """.trimIndent()

        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
    }

    // Interface JavaScript para comunicação bidirecional
    private inner class WebAppInterface {
        @android.webkit.JavascriptInterface
        fun goBack() {
            runOnUiThread {
                onBackPressed()
            }
        }

        @android.webkit.JavascriptInterface
        fun shareContent(content: String) {
            // Implementar compartilhamento
        }

        @android.webkit.JavascriptInterface
        fun toggleFavorite() {
            // Implementar favoritos
        }

        @android.webkit.JavascriptInterface
        fun showMenu() {
            // Implementar menu
        }
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}

// activity_main.xml
/*
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical">

    <WebView
        android:id="@+id/webView"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />

</LinearLayout>
*/

// build.gradle (Module: app)
/*
dependencies {
    implementation 'androidx.core:core-ktx:1.10.1'
    implementation 'androidx.appcompat:appcompat:1.6.1'
    implementation 'com.google.android.material:material:1.9.0'
    implementation 'androidx.constraintlayout:constraintlayout:2.1.4'
}
*/

// AndroidManifest.xml (adicionar se necessário acesso à internet para outros recursos)
/*
<uses-permission android:name="android.permission.INTERNET" />
*/
package com.ap.pautaa.grid


import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Gerenciador de links de perfil do Pautaa
 * Gera links compartilháveis que abrem o app ou redirecionam para Play Store
 */
object ProfileLinkManager {

    // URL do site hospedado no Firebase Hosting
    private const val WEB_BASE = "https://caderneta-perfil.web.app"
    private const val PLAY_STORE = "https://play.google.com/store/apps/details?id=com.ap.pautaa"

    fun generateProfileLink(userId: String): String {
        return "$WEB_BASE?id=$userId"
    }


    fun shareProfile(
        context: Context,
        userId: String,
        displayName: String? = null
    ) {
        val link = generateProfileLink(userId)
        val name = displayName ?: "este perfil"

        val text = "Confira $name no Pautaa:\n$link"

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_TITLE, "Perfil do Pautaa")
        }

        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar perfil"))
    }

    fun shareViaWhatsApp(
        context: Context,
        userId: String,
        displayName: String? = null
    ) {
        val link = generateProfileLink(userId)
        val name = displayName ?: "este perfil"
        val text = "Confira $name no Pautaa:\n$link"

        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            // WhatsApp não instalado, usa compartilhamento normal
            shareProfile(context, userId, displayName)
        }
    }

    /**
     * Copia o link do perfil para a área de transferência
     *
     * @param context Contexto do Android
     * @param userId ID do usuário
     * @return O link copiado
     */
    fun copyProfileLink(context: Context, userId: String): String {
        val link = generateProfileLink(userId)

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
        val clip = android.content.ClipData.newPlainText("Link do perfil", link)
        clipboard.setPrimaryClip(clip)

        Toast.makeText(
            context,
            "Link copiado!",
            Toast.LENGTH_SHORT
        ).show()

        return link
    }

    /**
     * Abre o navegador diretamente no link do perfil
     * Útil para testes ou preview
     *
     * @param context Contexto do Android
     * @param userId ID do usuário
     */
    fun openProfileInBrowser(context: Context, userId: String) {
        val link = generateProfileLink(userId)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
        context.startActivity(intent)
    }

    /**
     * Compartilha com mensagem personalizada
     *
     * @param context Contexto do Android
     * @param userId ID do usuário
     * @param customMessage Mensagem customizada
     */
    fun shareWithCustomMessage(
        context: Context,
        userId: String,
        customMessage: String
    ) {
        val link = generateProfileLink(userId)
        val text = "$customMessage\n$link"

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }

        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar"))
    }
}


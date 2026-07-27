package com.ap.pautaa.bottomnavapp.fragments.home

import android.content.Context
import android.os.Build
import android.content.res.Configuration
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetBehavior
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.TurmaAdapter
import com.ap.pautaa.TurmaOnlineManager
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.TurmaRepository
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Responsável por toda a lógica de Turmas locais (Room):
 * carregar, adicionar, editar, mudar cor, excluir e publicar online.
 *
 * O HomeFragment mantém uma instância e delega para cá.
 */
class TurmasDelegate(
    private val context: Context,
    private val lifecycleScope: LifecycleCoroutineScope,
    private val turmaRepository: TurmaRepository,
    private val fabAddTurma: ExtendedFloatingActionButton,
    private val rvTurmas: RecyclerView,
    private val backgroundContainer: CoordinatorLayout,
    /** Callback chamado depois de cada operação que muda a lista */
    private val onTurmasChanged: () -> Unit,
    /** Callback de segurança — verifica se o Fragment ainda está adicionado */
    private val isAdded: () -> Boolean,
    /** Copia texto para clipboard + mostra feedback */
    private val copiarParaClipboard: (String) -> Unit,
    /** Recarrega salas do Firestore após publicar turma online */
    private val carregarMinhasSalas: () -> Unit
) {

    companion object {
        private const val TAG = "TurmasDelegate"
    }

    val turmaList = mutableListOf<Turma>()
    lateinit var turmaAdapter: TurmaAdapter

    // -----------------------------------------------------------------------------------------
    // Setup
    // -----------------------------------------------------------------------------------------

    fun setupRecyclerView() {
        turmaAdapter = TurmaAdapter(
            turmas      = turmaList,
            onLongClick = { turma -> showTurmaOptionsDialog(turma) },
            appDatabase = AppDatabase.getDatabase(context),
            alunoHelper = AlunoHelper(context)
        )
        rvTurmas.layoutManager = LinearLayoutManager(context)
        rvTurmas.adapter       = turmaAdapter
    }

    fun setupFab() {
        fabAddTurma.setOnClickListener { showAddTurmaDialog() }
    }

    fun setupScrollBehavior() {
        var isVisible = true
        rvTurmas.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 10 && isVisible) {
                    fabAddTurma.animate().alpha(0f).rotation(180f).setDuration(200).start()
                    isVisible = false
                } else if (dy < -10 && !isVisible) {
                    fabAddTurma.animate().alpha(1f).rotation(0f).setDuration(200).start()
                    isVisible = true
                }
            }
        })
    }

    // -----------------------------------------------------------------------------------------
    // CRUD
    // -----------------------------------------------------------------------------------------

    fun loadTurmas() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val turmas = turmaRepository.getAllTurmas()
                withContext(Dispatchers.Main) {
                    if (!isAdded()) return@withContext
                    turmaList.clear()
                    turmaList.addAll(turmas)
                    if (::turmaAdapter.isInitialized) turmaAdapter.notifyDataSetChanged()
                    onTurmasChanged()
                }
            } catch (e: CancellationException) {
                // silencioso
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao carregar turmas", e)
            }
        }
    }

    fun addTurma(nome: String, descricao: String, classe: String, diretor: String, onComplete: (Boolean) -> Unit) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                turmaRepository.addTurma(nome, descricao, classe, diretor, "rounded_white_bg")
                withContext(Dispatchers.Main) {
                    if (!isAdded()) return@withContext
                    loadTurmas()
                    Toast.makeText(context, "Turma '$nome' adicionada!", Toast.LENGTH_SHORT).show()
                    onComplete(true)
                }
            } catch (e: CancellationException) {
                withContext(Dispatchers.Main) { if (!isAdded()) return@withContext; onComplete(false) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!isAdded()) return@withContext
                    Toast.makeText(context, "Erro ao adicionar turma", Toast.LENGTH_LONG).show()
                    onComplete(false)
                }
            }
        }
    }

    fun updateTurmaColor(turma: Turma) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                turmaRepository.updateTurma(turma)
                withContext(Dispatchers.Main) { if (!isAdded()) return@withContext; loadTurmas() }
            } catch (e: CancellationException) {
                // silencioso
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!isAdded()) return@withContext
                    Toast.makeText(context, "Erro ao alterar cor", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun deleteTurma(turma: Turma) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                turmaRepository.deleteTurma(turma.id)
                withContext(Dispatchers.Main) {
                    if (!isAdded()) return@withContext
                    loadTurmas()
                    Snackbar.make(backgroundContainer, "Turma '${turma.nome}' excluida!", Snackbar.LENGTH_SHORT)
                        .setAnchorView(fabAddTurma).show()
                }
            } catch (e: CancellationException) {
                // silencioso
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!isAdded()) return@withContext
                    Snackbar.make(backgroundContainer, "Erro ao excluir turma", Snackbar.LENGTH_LONG)
                        .setBackgroundTint(ContextCompat.getColor(context, android.R.color.holo_red_dark))
                        .setAnchorView(fabAddTurma).show()
                }
            }
        }
    }

    fun copiarCodigoTurma(turma: Turma) {
        val codigo = turma.codigo_unico
        if (codigo.isNullOrEmpty()) {
            Toast.makeText(context, "Esta turma nao possui codigo unico", Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Codigo", codigo))
        Snackbar.make(backgroundContainer, "Codigo copiado: $codigo", Snackbar.LENGTH_LONG).setAction("OK") {}.show()
    }

    // -----------------------------------------------------------------------------------------
    // Dialogs
    // -----------------------------------------------------------------------------------------

    fun showAddTurmaDialog() {
        val dialogView   = LayoutInflater.from(context).inflate(R.layout.dialog_add_turma, null)
        val etNome       = dialogView.findViewById<TextInputEditText>(R.id.etDialogNome)
        val etDescricao  = dialogView.findViewById<TextInputEditText>(R.id.etDialogDescricao)
        val etClasse     = dialogView.findViewById<TextInputEditText>(R.id.etDialogClasse)
        val etDiretor    = dialogView.findViewById<TextInputEditText>(R.id.etDialogDiretor)
        val toolbarDialog = dialogView.findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbarDialog)
        val btnAdicionar = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnAdicionar)

        // Bottom sheet M3 — fundo transparente na janela para os cantos
        // arredondados do drawable (bg_bottom_sheet_top_rounded) aparecerem.
        val dialog = BottomSheetDialog(context)
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setCancelable(true)

        // Expandido logo ao abrir + permite arrastar para fechar
        (dialogView.parent as? View)?.let { sheet ->
            val behavior = BottomSheetBehavior.from(sheet)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }

        // Ação de fechar vive no menu da MaterialToolbar (componente M3), não num ImageView customizado
        toolbarDialog.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_fechar_dialog) {
                dialog.dismiss()
                true
            } else false
        }

        // Botão nasce desabilitado e só habilita com Nome preenchido. A cor de
        // fundo/texto é resolvida sozinha pelo ColorStateList (selector_btn_adicionar_bg
        // / selector_btn_adicionar_text) a partir do estado enabled — não trocamos
        // cor manualmente aqui.
        etNome.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                btnAdicionar.isEnabled = s?.toString()?.trim()?.isNotEmpty() == true
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        btnAdicionar.setOnClickListener {
            val nome      = etNome.text.toString().trim()
            val descricao = etDescricao.text.toString().trim()
            val classe    = etClasse.text.toString().trim()
            val diretor   = etDiretor.text.toString().trim()

            if (nome.isEmpty())   { etNome.error   = "Informe o nome";     return@setOnClickListener }
            if (classe.isEmpty()) { etClasse.error = "Informe a classe";   return@setOnClickListener }

            btnAdicionar.isEnabled = false
            btnAdicionar.text = "Adicionando..."

            addTurma(nome, descricao, classe, diretor) { success ->
                if (success) {
                    dialog.dismiss()
                } else {
                    btnAdicionar.isEnabled = true
                    btnAdicionar.text = "Adicionar"
                }
            }
        }
        dialog.show()
    }

    fun showEditTurmaDialog(turma: Turma) {
        val view        = LayoutInflater.from(context).inflate(R.layout.dialog_edit_turma, null)
        val etNome      = view.findViewById<EditText>(R.id.etNomeTurma).also      { it.setText(turma.nome) }
        val etDescricao = view.findViewById<EditText>(R.id.etDescricaoTurma).also { it.setText(turma.descricao) }
        val etClasse    = view.findViewById<EditText>(R.id.etClasseTurma).also    { it.setText(turma.classe) }
        val etDiretor   = view.findViewById<EditText>(R.id.etDiretorTurma).also   { it.setText(turma.diretor) }

        AlertDialog.Builder(context)
            .setTitle("Editar Turma")
            .setView(view)
            .setPositiveButton("Salvar") { _, _ ->
                val novoNome = etNome.text.toString().trim()
                if (novoNome.isBlank()) {
                    Toast.makeText(context, "Nome nao pode estar vazio", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        turmaRepository.updateTurma(turma.copy(
                            nome      = novoNome,
                            descricao = etDescricao.text.toString().trim(),
                            classe    = etClasse.text.toString().trim(),
                            diretor   = etDiretor.text.toString().trim()
                        ))
                        withContext(Dispatchers.Main) { if (!isAdded()) return@withContext; loadTurmas() }
                    } catch (e: CancellationException) { /* silencioso */ }
                    catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            if (!isAdded()) return@withContext
                            Toast.makeText(context, "Erro ao atualizar", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    fun showTurmaOptionsDialog(turma: Turma) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_turma_options, null)
        val dialog = AlertDialog.Builder(context)
            .setView(dialogView)
            .setCancelable(true)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogView.findViewById<TextView>(R.id.txt_nome_turma).text = turma.nome

        dialogView.findViewById<LinearLayout>(R.id.option_editar)
            .setOnClickListener { dialog.dismiss(); showEditTurmaDialog(turma) }

        dialogView.findViewById<LinearLayout>(R.id.option_mudar_cor)
            .setOnClickListener { dialog.dismiss(); showChangeTurmaColorDialog(turma) }

        dialogView.findViewById<LinearLayout?>(R.id.option_copiar_codigo)
            ?.setOnClickListener { dialog.dismiss(); copiarCodigoTurma(turma) }

        dialogView.findViewById<LinearLayout?>(R.id.option_gerir_online)
            ?.setOnClickListener { dialog.dismiss(); mostrarDialogoGerirOnline(turma) }

        dialogView.findViewById<LinearLayout>(R.id.option_excluir)
            .setOnClickListener { dialog.dismiss(); showDeleteTurmaDialog(turma) }

        dialogView.findViewById<TextView>(R.id.btnCancelar)
            .setOnClickListener { dialog.dismiss() }

        dialog.show()
    }

    fun showChangeTurmaColorDialog(turma: Turma) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_change_color, null)
        val dialog = AlertDialog.Builder(context).setView(dialogView).setCancelable(true).create()
        dialogView.findViewById<TextView>(R.id.txt_nome_turma).text = turma.nome
        mapOf(
            R.id.c1 to "bottom_nav_glow",
            R.id.c2 to "bg_modern_item",
            R.id.c3 to "stp3",
            R.id.c4 to "stb",
            R.id.c5 to "option_item_bg",
            R.id.c6 to "option_item_bg_dark",
            R.id.c7 to "rounded_white_bg",
            R.id.c8 to "header"
        ).forEach { (id, cor) ->
            dialogView.findViewById<LinearLayout>(id).setOnClickListener {
                updateTurmaColor(turma.copy(cor = cor))
                dialog.dismiss()
            }
        }
        dialogView.findViewById<TextView>(R.id.btnCancelar).setOnClickListener { dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    fun showDeleteTurmaDialog(turma: Turma) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.apagar_turma, null)
        val dialog = AlertDialog.Builder(context).setView(dialogView).setCancelable(true).create()
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        dialogView.findViewById<LinearLayout>(R.id.containerDelete)
            .setBackgroundResource(if (isDark) R.drawable.option_item_bg_dark else R.drawable.option_item_bg)
        dialogView.findViewById<TextView>(R.id.txt_mensagem).text = "Deseja realmente excluir a turma '${turma.nome}'?"
        dialogView.findViewById<TextView>(R.id.btnCancelar).setOnClickListener { dialog.dismiss() }
        dialogView.findViewById<TextView>(R.id.btnExcluir).setOnClickListener  { deleteTurma(turma); dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    // -----------------------------------------------------------------------------------------
    // Online
    // -----------------------------------------------------------------------------------------

    private fun mostrarDialogoGerirOnline(turma: Turma) {
        AlertDialog.Builder(context, R.style.CustomAlertDialog)
            .setTitle("Gerir Online")
            .setMessage("Tem certeza que deseja publicar esta turma online? Os Colegas poderão acessá-la através da sua escola.")
            .setPositiveButton("Publicar") { _, _ -> publicarTurmaOnline(turma) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun publicarTurmaOnline(turma: Turma) {
        val manager = TurmaOnlineManager(
            context     = context,
            appDatabase = AppDatabase.getDatabase(context),
            alunoHelper = AlunoHelper(context)
        )
        manager.publicarTurma(
            turma     = turma,
            onSucesso = { codigoSala ->
                if (!isAdded()) return@publicarTurma
                mostrarDialogoSucesso(codigoSala)
                carregarMinhasSalas()
            },
            onErro = { mensagem ->
                if (!isAdded()) return@publicarTurma
                mostrarDialogoErro(mensagem)
            }
        )
    }

    private fun mostrarDialogoSucesso(codigoSala: String) {
        AlertDialog.Builder(context, R.style.CustomAlertDialog)
            .setTitle("Sucesso")
            .setMessage("Turma publicada com sucesso")
            .setPositiveButton("Copiar Código") { _, _ -> copiarParaClipboard(codigoSala) }
            .setNeutralButton("Fechar", null)
            .show()
    }

    private fun mostrarDialogoErro(mensagem: String) {
        AlertDialog.Builder(context, R.style.CustomAlertDialog)
            .setTitle("Erro")
            .setMessage(mensagem)
            .setPositiveButton("Fechar", null)
            .show()
    }
}
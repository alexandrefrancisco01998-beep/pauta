package com.ap.pautaa

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.AppCompatButton
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.horario.HorarioActivity
import com.ap.pautaa.mapas.MapaTrimestreActivity
import com.ap.pautaa.pauta.Pautas
import com.ap.pautaa.presenca.B
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.*

class TurmaAdapter(
    private val turmas: List<Turma>,
    private val onLongClick: ((Turma) -> Unit)? = null,
    private val appDatabase: AppDatabase? = null,
    private val alunoHelper: AlunoHelper? = null
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val VIEW_TYPE_TURMA = 0
        private const val VIEW_TYPE_EMPTY = 1
    }

    constructor(turmas: List<Turma>) : this(turmas, null, null, null)
    constructor(turmas: List<Turma>, onLongClick: (Turma) -> Unit) : this(turmas, onLongClick, null, null)

    override fun getItemViewType(position: Int): Int =
        if (turmas.isEmpty()) VIEW_TYPE_EMPTY else VIEW_TYPE_TURMA

    override fun getItemCount(): Int = if (turmas.isEmpty()) 1 else turmas.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_TYPE_EMPTY -> EmptyViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_empty_turma, parent, false)
            )
            else -> TurmaViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_turma, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is TurmaViewHolder) {
            holder.bind(turmas[position], onLongClick, appDatabase, alunoHelper, position)
        }
    }

    class EmptyViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvMensagem: TextView = view.findViewById(R.id.tvMensagemVazia)
        private val imgEmpty: ImageView? = view.findViewById(R.id.lottieEmpty)
    }

    class TurmaViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        // Views – info
        val tvNome: TextView = view.findViewById(R.id.tvNomeTurma)
        val tvDescricao: TextView = view.findViewById(R.id.tvDescricaoTurma)
        val tvalunos: TextView = view.findViewById(R.id.total_alunos)
        val tvdir: TextView = view.findViewById(R.id.diretor)
        val imageView: ImageView = view.findViewById(R.id.animationView)
        val cardView: CardView = itemView.findViewById(R.id.card)

        // Views – botões principais
        val btnAdicionarDisciplina: MaterialCardView = view.findViewById(R.id.btnAdicionarAluno)
        val btnSeta: ImageView = itemView.findViewById(R.id.btnSeta)
        val btnSetaMenos: ImageView = itemView.findViewById(R.id.btnSetaMenos)

        // Views – acções
        val llPresenca: LinearLayout = itemView.findViewById(R.id.llPresenca)
        val presemca: ImageView = view.findViewById(R.id.presente)
        val llDisciplinas: LinearLayout = itemView.findViewById(R.id.llDisciplinas)
        val llHorario: LinearLayout = itemView.findViewById(R.id.llHorario)
        val disciplinass: ImageView = view.findViewById(R.id.disciplinass)
        val calendarIcon: ImageView = view.findViewById(R.id.calendarIcon)
        val llPauta: LinearLayout = itemView.findViewById(R.id.llPauta)
        val llExames: LinearLayout = itemView.findViewById(R.id.llExames)
        val btnGerarPdf: ImageView = view.findViewById(R.id.btnGerarPdf)
        val lancarexames: ImageView = view.findViewById(R.id.btnLancarExames)
        val llMaps: LinearLayout = itemView.findViewById(R.id.llMaps)

        fun bind(
            turma: Turma,
            onLongClick: ((Turma) -> Unit)?,
            appDatabase: AppDatabase?,
            alunoHelper: AlunoHelper?,
            position: Int
        ) {
            val context = itemView.context
            val googleDriveHelper = GoogleDriveHelper(context)

            // Info
            tvNome.text = turma.nome
            tvDescricao.text = turma.descricao
            tvalunos.text = turma.classe
            tvdir.text = turma.diretor

            // Cor do card
            val resId = context.resources.getIdentifier(turma.cor, "drawable", context.packageName)
            if (resId != 0) cardView.setBackgroundResource(resId)
            else cardView.setBackgroundColor(ContextCompat.getColor(context, R.color.color_surface))

            // Estado inicial: Disciplina, Horário, Pauta visíveis | Presença, Exames, Maps GONE
            estadoFechado()

            setupClickListeners(context, turma, onLongClick, appDatabase, alunoHelper, googleDriveHelper)
            setupTutorial(context, position)
        }

        // Estado inicial: mostra 3 itens (Disciplina, Horário, Pauta)
        private fun estadoFechado() {
            llDisciplinas.visibility = View.VISIBLE
            llHorario.visibility = View.VISIBLE
            llPauta.visibility = View.VISIBLE
            llPresenca.visibility = View.GONE
            llExames.visibility = View.GONE
            llMaps.visibility = View.GONE
            btnSeta.visibility = View.VISIBLE
            btnSetaMenos.visibility = View.GONE
        }

        // Estado expandido: mostra 3 itens (Presença, Exames, Maps)
        private fun estadoExpandido() {
            llDisciplinas.visibility = View.GONE
            llHorario.visibility = View.GONE
            llPauta.visibility = View.GONE
            llPresenca.visibility = View.VISIBLE
            llExames.visibility = View.VISIBLE
            llMaps.visibility = View.VISIBLE
            btnSeta.visibility = View.GONE
            btnSetaMenos.visibility = View.VISIBLE
        }

        private fun setupClickListeners(
            context: Context,
            turma: Turma,
            onLongClick: ((Turma) -> Unit)?,
            appDatabase: AppDatabase?,
            alunoHelper: AlunoHelper?,
            googleDriveHelper: GoogleDriveHelper
        ) {
            // Alterna para estado expandido (mostra Presença, Exames e Maps)
            btnSeta.setOnClickListener {
                estadoExpandido()
            }

            // Volta para estado fechado (mostra Disciplina, Horário, Pauta)
            btnSetaMenos.setOnClickListener {
                estadoFechado()
            }

            // Backup - sem verificação de pagamento
            imageView.setOnClickListener {
                val email = FirebaseAuth.getInstance().currentUser?.email
                if (email == null) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.faca_login_para_usar_este_recurso),
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                abrirDialogoBackup(context, turma, appDatabase, alunoHelper, googleDriveHelper)
            }

            if (onLongClick != null) {
                itemView.setOnLongClickListener { onLongClick(turma); true }
            }

            btnAdicionarDisciplina.setOnClickListener {
                context.startActivity(
                    Intent(context, AlunoActivity::class.java)
                        .putExtra("TURMA_ID", turma.id)
                )
            }

            llDisciplinas.setOnClickListener {
                context.startActivity(
                    Intent(context, DisciplinaActivity::class.java)
                        .putExtra("TURMA_ID", turma.id)
                        .putExtra("alunonome", turma.diretor)
                )
            }

            llHorario.setOnClickListener {
                context.startActivity(
                    Intent(context, HorarioActivity::class.java)
                        .putExtra("TURMA_ID", turma.id)
                        .putExtra("alunonome", turma.diretor)
                )
            }

            llPauta.setOnClickListener {
                context.startActivity(
                    Intent(context, Pautas::class.java)
                        .putExtra("TURMA_ID", turma.id)
                        .putExtra("TURMA_NOME", turma.nome)
                        .putExtra("TURMA_CLASSE", turma.classe)
                )
            }

            llPresenca.setOnClickListener {
                context.startActivity(
                    Intent(context, B::class.java)
                        .putExtra("TURMA_ID", turma.id)
                        .putExtra("TURMA_NOME", turma.nome)
                )
            }

            llExames.setOnClickListener {
                context.startActivity(
                    Intent(context, LancamentoExamesActivity::class.java)
                        .putExtra("TURMA_ID", turma.id)
                        .putExtra("TURMA_NOME", turma.nome)
                )
            }

            llMaps.setOnClickListener {
                context.startActivity(
                    Intent(context, MapaTrimestreActivity::class.java)
                        .putExtra("TURMA_ID", turma.id)
                        .putExtra("TURMA_NOME", turma.nome)
                )
            }
        }

        private fun setupTutorial(context: Context, position: Int) {
            val prefs = context.getSharedPreferences("spotlight_prefs", Context.MODE_PRIVATE)
            if (prefs.getBoolean("tutorial_completed", false) || position != 0) return

            itemView.postDelayed({
                val activity = context as? Activity ?: return@postDelayed
                val steps = listOf(
                    TutorialOverlay.SpotlightStep(imageView, "BACKUP", "Faça backup dos dados no Google Drive"),
                    TutorialOverlay.SpotlightStep(llDisciplinas, "DISCIPLINAS", "Gerencie as disciplinas da turma"),
                    TutorialOverlay.SpotlightStep(llHorario, "HORARIO", "Configure o horário das aulas"),
                    TutorialOverlay.SpotlightStep(llPauta, "PAUTA", "Gere pautas em PDF com as notas"),
                    TutorialOverlay.SpotlightStep(llPresenca, "PRESENCA", "Registre a presença dos alunos"),
                    TutorialOverlay.SpotlightStep(llExames, "EXAMES", "Lance as notas dos exames"),
                    TutorialOverlay.SpotlightStep(llMaps, "MAPS", "Veja a localização da turma no mapa")
                )
                TutorialOverlay(activity).showSpotlightTutorial(steps) {
                    prefs.edit().putBoolean("tutorial_completed", true).apply()
                }
            }, 1000)
        }

        private fun abrirDialogoBackup(
            context: Context,
            turma: Turma,
            appDatabase: AppDatabase?,
            alunoHelper: AlunoHelper?,
            googleDriveHelper: GoogleDriveHelper
        ) {
            AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.guardar_a_turma))
                .setMessage(context.getString(R.string.selecione_onde_deseja_salvar_a_sua_turma))
                .setNeutralButton(context.getString(R.string.na_caderneta)) { dialog, _ ->

                    if (appDatabase != null && alunoHelper != null) {
                        BackupManager(
                            context,
                            appDatabase,
                            alunoHelper,
                            googleDriveHelper
                        ).fazerBackupTurma(turma)
                    }

                    dialog.dismiss()
                }
                .show()
        }
    }
}
package com.ap.pautaa.paga

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.util.Log
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.AppCompatButton
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.regex.Pattern

class ValidarPagamentoActivity : BaseActivity() {

    private lateinit var txtExemploSms: TextView
    private lateinit var editSmsTexto: EditText
    private lateinit var btnEnviarComprovativo: AppCompatButton

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase

    private var valorPagamento: Double = 0.0
    private var tipoPlano: String = ""
    private var tipoPagamento: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_validar_pagamento)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()

        txtExemploSms = findViewById(R.id.txt_exemplo_sms)
        editSmsTexto = findViewById(R.id.edit_sms_texto)
        btnEnviarComprovativo = findViewById(R.id.btn_enviar_comprovativo)

        valorPagamento = intent.getDoubleExtra("valor", 0.0)
        tipoPlano = intent.getStringExtra("plano") ?: "Mensal"
        tipoPagamento = intent.getStringExtra("tipo_pagamento") ?: "mpesa"

        setupUI()

        // Iniciar monitoramento automático de partilhas
        iniciarMonitoramentoPartilhas()

        findViewById<ImageView>(R.id.btn_back).setOnClickListener {
            finish()
        }

        btnEnviarComprovativo.setOnClickListener {
            validarEEnviarComprovativo()
        }
    }

    private fun setupUI() {
        if (tipoPagamento.lowercase() == "emola") {
            txtExemploSms.text = "ID da transacao PP260115.1254.r53831. Transferiste 25.00MT para conta 872763893, nome: ALEXANDRE FRANCISCO as 12:54:23 de 15/01/2026. Taxa: 0.00MT. O saldo da tua conta e 0.00MT."
            editSmsTexto.hint = "ID da transacao PP260115.1254.r53831. Transferiste ${String.format("%.2f", valorPagamento)}MT para conta..."
        } else {
            txtExemploSms.text = "Confirmado DAF4IQTTCB4. Transferiste 25.00MT e a taxa foi de 0.00MT para 849431020 - ALEXANDRE aos 15/1/26 as 12:37 PM. O teu novo saldo M-Pesa e de 0.00MT."
            editSmsTexto.hint = "Confirmado DAF4IQTTCB4. Transferiste ${String.format("%.2f", valorPagamento)}MT e a taxa foi de..."
        }
    }

    private fun validarEEnviarComprovativo() {
        val smsTexto = editSmsTexto.text.toString().trim()

        if (smsTexto.isEmpty()) {
            Toast.makeText(this, getString(R.string.por_favor_cole_o_texto_do_sms), Toast.LENGTH_SHORT).show()
            return
        }

        btnEnviarComprovativo.isEnabled = false
        btnEnviarComprovativo.text = "Verificando..."

        val tipoDetectado = detectarTipoPagamento(smsTexto)

        Log.d("ValidarPagamento", "SMS Text: $smsTexto")
        Log.d("ValidarPagamento", "Tipo recebido: $tipoPagamento")
        Log.d("ValidarPagamento", "Tipo detectado: $tipoDetectado")

        val codigoTransacao = extrairCodigoTransacao(smsTexto, tipoDetectado)
        Log.d("ValidarPagamento", "Código extraído: $codigoTransacao")

        if (codigoTransacao == null) {
            Toast.makeText(
                this,
                "Não foi possível extrair o código da transação. Verifique o texto.",
                Toast.LENGTH_LONG
            ).show()
            resetarBotao()
            return
        }

        // Validar valor e plano
        val valorSms = extrairValorDoSms(smsTexto, tipoDetectado)
        Log.d("ValidarPagamento", "Valor extraído do SMS: $valorSms")
        Log.d("ValidarPagamento", "Plano selecionado: $tipoPlano")

        if (valorSms == null) {
            Toast.makeText(
                this,
                "Não foi possível extrair o valor da transação. Verifique o texto.",
                Toast.LENGTH_LONG
            ).show()
            resetarBotao()
            return
        }

        // NOVA LÓGICA: Determinar plano e partilhas baseado no valor pago
        val (planoDetectado, partilhasCorretas) = when {
            valorSms in 24.0..26.0 -> Pair("Mensal", 5)  // 25MT
            valorSms in 199.0..201.0 -> Pair("Mensal", 20)  // 200MT
            valorSms in 249.0..251.0 -> Pair("Anual", 5)  // 250MT
            valorSms in 1999.0..2001.0 -> Pair("Anual", 20)  // 2000MT
            else -> {
                Toast.makeText(
                    this,
                    "Valor inválido. Use 25MT ou 200MT para plano Mensal, ou 250MT ou 2000MT para plano Anual.",
                    Toast.LENGTH_LONG
                ).show()
                resetarBotao()
                return
            }
        }

        // Atualizar plano com o detectado do SMS
        tipoPlano = planoDetectado

        Log.d("ValidarPagamento", "Plano detectado: $planoDetectado | Partilhas: $partilhasCorretas")

        // Atualizar valorPagamento com o valor real do SMS para Firebase
        valorPagamento = valorSms

        verificarPagamentoPendente(codigoTransacao, smsTexto, tipoDetectado, partilhasCorretas)
    }

    private fun verificarPagamentoPendente(codigoTransacao: String, smsCompleto: String, tipoUsado: String, partilhas: Int) {
        val user = auth.currentUser

        if (user == null) {
            Toast.makeText(this, getString(R.string.usuario_nao_autenticado), Toast.LENGTH_SHORT).show()
            resetarBotao()
            return
        }

        val emailUsuario = user.email ?: ""
        val ref = database.getReference("pagantes_professores")

        ref.orderByChild("email_usuario").equalTo(emailUsuario)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    var temPendente = false

                    for (childSnapshot in snapshot.children) {
                        val status = childSnapshot.child("status").getValue(String::class.java)
                        if (status == "pendente") {
                            temPendente = true
                            break
                        }
                    }

                    if (temPendente) {
                        Toast.makeText(
                            this@ValidarPagamentoActivity,
                            "Você já tem um pagamento pendente. Aguarde a validação antes de enviar outro.",
                            Toast.LENGTH_LONG
                        ).show()
                        resetarBotao()
                    } else {
                        verificarCodigoUnico(codigoTransacao, smsCompleto, tipoUsado, partilhas)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(
                        this@ValidarPagamentoActivity,
                        "Erro ao verificar pagamentos: ${error.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                    resetarBotao()
                }
            })
    }

    private fun verificarCodigoUnico(codigoTransacao: String, smsCompleto: String, tipoUsado: String, partilhas: Int) {
        val ref = database.getReference("pagantes_professores")

        ref.orderByChild("codigo_transacao").equalTo(codigoTransacao)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (snapshot.exists()) {
                        Toast.makeText(
                            this@ValidarPagamentoActivity,
                            "Este código de transação já foi utilizado. Por favor, verifique o comprovativo.",
                            Toast.LENGTH_LONG
                        ).show()
                        resetarBotao()
                    } else {
                        enviarParaFirebase(codigoTransacao, smsCompleto, tipoUsado, partilhas)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(
                        this@ValidarPagamentoActivity,
                        "Erro ao verificar código: ${error.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                    resetarBotao()
                }
            })
    }

    private fun extrairCodigoTransacao(smsTexto: String, tipo: String): String? {
        return try {
            val textoNormalizado = smsTexto.replace("\\s+".toRegex(), " ").trim()

            if (tipo.lowercase() == "emola") {
                val patterns = listOf(
                    Pattern.compile("ID\\s+da\\s+transacao\\s+([A-Z0-9.]+)", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("transacao\\s+([A-Z0-9.]+)", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("(PP\\d+\\.\\d+\\.[a-z0-9]+)", Pattern.CASE_INSENSITIVE)
                )

                for (pattern in patterns) {
                    val matcher = pattern.matcher(textoNormalizado)
                    if (matcher.find()) {
                        val codigo = matcher.group(1)
                        Log.d("ValidarPagamento", "e-Mola código encontrado: $codigo")
                        return codigo
                    }
                }
                null
            } else {
                val patterns = listOf(
                    Pattern.compile("Confirmado\\s+([A-Z0-9]+)", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("Confirmado\\s+([A-Z0-9]{10,15})", Pattern.CASE_INSENSITIVE)
                )

                for (pattern in patterns) {
                    val matcher = pattern.matcher(textoNormalizado)
                    if (matcher.find()) {
                        val codigo = matcher.group(1)
                        Log.d("ValidarPagamento", "M-Pesa código encontrado: $codigo")
                        return codigo
                    }
                }
                null
            }
        } catch (e: Exception) {
            Log.e("ValidarPagamento", "Erro ao extrair código", e)
            null
        }
    }

    private fun extrairValorDoSms(smsTexto: String, tipo: String): Double? {
        return try {
            val textoNormalizado = smsTexto.replace("\\s+".toRegex(), " ").trim()

            // Padrões simplificados que procuram qualquer número com .00MT ou ,00MT
            val patterns = listOf(
                Pattern.compile("(\\d+\\.\\d{2})MT", Pattern.CASE_INSENSITIVE),
                Pattern.compile("(\\d+,\\d{2})MT", Pattern.CASE_INSENSITIVE),
                Pattern.compile("(\\d+)MT", Pattern.CASE_INSENSITIVE)
            )

            // Lista de valores encontrados
            val valoresEncontrados = mutableListOf<Double>()

            for (pattern in patterns) {
                val matcher = pattern.matcher(textoNormalizado)
                while (matcher.find()) {
                    try {
                        val valorStr = matcher.group(1).replace(",", ".")
                        val valor = valorStr.toDouble()

                        // Adiciona apenas valores válidos para os planos
                        if (valor in 24.0..26.0 || valor in 199.0..201.0 ||
                            valor in 249.0..251.0 || valor in 1999.0..2001.0) {
                            valoresEncontrados.add(valor)
                        }
                    } catch (e: Exception) {
                        continue
                    }
                }
            }

            // Retorna o primeiro valor válido encontrado
            val valorFinal = valoresEncontrados.firstOrNull()
            Log.d("ValidarPagamento", "Valor encontrado: $valorFinal de ${valoresEncontrados.size} valores válidos")
            valorFinal
        } catch (e: Exception) {
            Log.e("ValidarPagamento", "Erro ao extrair valor", e)
            null
        }
    }

    private fun enviarParaFirebase(codigoTransacao: String, smsCompleto: String, tipoUsado: String, partilhas: Int) {
        val user = auth.currentUser

        if (user == null) {
            Toast.makeText(this, getString(R.string.usuario_nao_autenticado), Toast.LENGTH_SHORT).show()
            resetarBotao()
            return
        }

        val emailUsuario = user.email ?: ""
        val calendar = Calendar.getInstance()

        val dataEnvio = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(calendar.time)
        val timestampEnvio = calendar.timeInMillis

        val diasExpiracao = when (tipoPlano.lowercase()) {
            "mensal" -> 30
            "trimestral" -> 90
            "anual" -> 365
            else -> 30
        }

        calendar.add(Calendar.DAY_OF_YEAR, diasExpiracao)
        val dataExpiracao = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(calendar.time)
        val timestampExpiracao = calendar.timeInMillis

        val dadosPagamento = hashMapOf(
            "email_usuario" to emailUsuario,
            "codigo_transacao" to codigoTransacao,
            "tipo_pagamento" to tipoUsado,
            "valor" to valorPagamento,
            "plano" to tipoPlano,
            "partilhas" to partilhas,
            "dias_validade" to diasExpiracao,
            "sms_completo" to smsCompleto,
            "status" to "pendente",
            "data_envio" to dataEnvio,
            "data_expiracao" to dataExpiracao,
            "timestamp_envio" to timestampEnvio,
            "timestamp_expiracao" to timestampExpiracao,
            "data_validacao" to "",
            "timestamp_validacao" to 0
        )

        val ref = database.getReference("pagantes_professores").push()

        btnEnviarComprovativo.text = "Enviando..."

        ref.setValue(dadosPagamento)
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "Comprovativo enviado com sucesso! Aguarde a validação.\nValidade: $diasExpiracao dias\nPartilhas: $partilhas",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Erro ao enviar: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                resetarBotao()
            }
    }

    private fun resetarBotao() {
        btnEnviarComprovativo.isEnabled = true
        btnEnviarComprovativo.text = "Enviar Comprovativo"
    }

    private fun detectarTipoPagamento(smsTexto: String): String {
        return when {
            smsTexto.contains("ID da transacao", ignoreCase = true) -> "emola"
            smsTexto.contains("Confirmado", ignoreCase = true) -> "mpesa"
            else -> tipoPagamento
        }
    }

    // Sistema automático de monitoramento de partilhas
    private fun iniciarMonitoramentoPartilhas() {
        val user = auth.currentUser ?: return
        val userId = user.uid
        val emailUsuario = user.email ?: return

        val ref = database.getReference("pagantes_professores")

        ref.orderByChild("email_usuario").equalTo(emailUsuario)
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    verificarEAtualizarPartilhas(snapshot, userId)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("Partilhas", "Erro ao monitorar pagamentos", error.toException())
                }
            })
    }

    private fun verificarEAtualizarPartilhas(snapshot: DataSnapshot, userId: String) {
        var totalPartilhas = 0
        val agora = System.currentTimeMillis()

        for (childSnapshot in snapshot.children) {
            val status = childSnapshot.child("status").getValue(String::class.java)
            val timestampExpiracao = childSnapshot.child("timestamp_expiracao").getValue(Long::class.java) ?: 0L
            val partilhasRegistradas = childSnapshot.child("partilhas").getValue(Int::class.java) ?: 0

            // IMPORTANTE: Só adiciona partilhas se status = "aprovado" e ainda não expirado
            if (status == "aprovado" && timestampExpiracao > agora && partilhasRegistradas > 0) {
                totalPartilhas += partilhasRegistradas

                val valor = childSnapshot.child("valor").getValue(Double::class.java) ?: 0.0
                val plano = childSnapshot.child("plano").getValue(String::class.java) ?: ""
                Log.d("Partilhas", "Pagamento APROVADO - Valor: ${String.format("%.2f", valor)}MT | Plano: $plano | Partilhas: $partilhasRegistradas")
            } else {
                Log.d("Partilhas", "Pagamento ignorado - Status: $status | Expirado: ${timestampExpiracao <= agora}")
            }
        }

        // Define as partilhas totais (0 se não houver pagamentos aprovados válidos)
        definirPartilhas(userId, totalPartilhas)
        Log.d("Partilhas", "Total de partilhas ativas: $totalPartilhas")
    }

    private fun definirPartilhas(userId: String, quantidade: Int) {
        val shareRef = database.getReference("partilhas").child(userId)

        shareRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val atual = currentData.getValue(Long::class.java) ?: 0L

                // Só atualiza se o valor for diferente
                if (atual.toInt() != quantidade) {
                    currentData.value = quantidade.toLong()
                    Log.d("Partilhas", "Partilhas atualizadas de $atual para $quantidade")
                }

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (error != null) {
                    Log.e("Partilhas", "Erro ao atualizar partilhas", error.toException())
                } else if (committed) {
                    val total = currentData?.getValue(Long::class.java) ?: 0L
                    Log.d("Partilhas", "Partilhas definidas: $total")
                }
            }
        })
    }
}

// Função para registrar partilha manual (quando usuário compartilha)
fun registrarPartilhaFirebase() {
    val user = FirebaseAuth.getInstance().currentUser ?: return
    val userId = user.uid

    val shareRef = FirebaseDatabase.getInstance().getReference("partilhas").child(userId)

    shareRef.runTransaction(object : Transaction.Handler {
        override fun doTransaction(currentData: MutableData): Transaction.Result {
            val atual = currentData.getValue(Long::class.java) ?: 0L

            // Só incrementa se tiver partilhas disponíveis
            if (atual > 0) {
                currentData.value = atual - 1
                return Transaction.success(currentData)
            }

            return Transaction.abort()
        }

        override fun onComplete(
            error: DatabaseError?,
            committed: Boolean,
            currentData: DataSnapshot?
        ) {
            if (error != null) {
                Log.e("Firebase", "Erro na transação de partilha", error.toException())
            } else if (committed) {
                Log.d("Firebase", "Partilha registrada. Restam: ${currentData?.getValue(Long::class.java)}")
            } else {
                Log.w("Firebase", "Sem partilhas disponíveis")
            }
        }
    })
}
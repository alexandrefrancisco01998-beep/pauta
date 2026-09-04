package com.ap.pautaa.escola

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.escola.escola.Escola
import com.ap.pautaa.escola.escola.EscolaManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class EscolaViewModel(application: Application) : AndroidViewModel(application) {

    private val isFirstLoad = AtomicBoolean(true)
    private val isSyncing = AtomicBoolean(false)
    private var listenerConfigurado = false

    private val cachePrefs by lazy {
        getApplication<Application>().getSharedPreferences("escola_cache_secreto", Context.MODE_PRIVATE)
    }
    private val gson = Gson()
    private val cacheExpirationTime: Long = TimeUnit.HOURS.toMillis(24)
    private val syncIntervalMs: Long = TimeUnit.MINUTES.toMillis(5)

    private val escolaManager by lazy { EscolaManager(getApplication()) }
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val functions = FirebaseFunctions.getInstance()

    private var escolaListener: ListenerRegistration? = null

    private val _uiState = MutableStateFlow(EscolaUiState())
    val uiState: StateFlow<EscolaUiState> = _uiState.asStateFlow()

    private var userId: String = ""

    fun onEntrarNaTela() {
        carregarDadosUsuario()
        if (isFirstLoad.compareAndSet(true, false)) {
            iniciarBuscaSecreta(force = false)
        } else {
            carregarDadosDoCacheSilencioso()
        }
    }

    fun onRetomarTela() {
        if (userId.isNotEmpty() && !isCacheFresh()) {
            iniciarBuscaSecreta(force = false)
        }
    }

    override fun onCleared() {
        super.onCleared()
        escolaListener?.remove()
        escolaListener = null
        listenerConfigurado = false
    }

    fun onEscolaCriada(escola: Escola) {
        _uiState.update { it.copy(isPedagogico = true) }
        limparCache()
        iniciarBuscaSecreta(force = true)
    }

    private fun iniciarBuscaSecreta(force: Boolean = false, tentativas: Int = 0) {
        if (userId.isEmpty()) {
            if (tentativas >= 6) {
                Log.w(TAG, "userId continua vazio após várias tentativas, abortando busca")
                _uiState.update { it.copy(carregandoEscola = false, carregandoConteudo = false) }
                return
            }
            viewModelScope.launch {
                kotlinx.coroutines.delay(500)
                iniciarBuscaSecreta(force, tentativas + 1)
            }
            return
        }

        viewModelScope.launch {
            carregarDadosDoCacheRapido()
            if (force || !isCacheFresh()) {
                if (!isSyncing.get()) {
                    isSyncing.set(true)
                    buscarDadosEmBackground()
                }
            }
        }
    }

    private fun isCacheFresh(): Boolean {
        val lastSync = cachePrefs.getLong("last_sync_$userId", 0)
        return System.currentTimeMillis() - lastSync < syncIntervalMs
    }

    private suspend fun carregarDadosDoCacheRapido(): Boolean {
        var hasData = false
        var temConteudoDoCache = false
        runCatching {
            // Assim que a escola sai do cache, já liberamos a tela principal (nome, cabeçalho).
            // Não esperamos turmas/professores/papéis para isso.
            carregarEscolaDoCache()?.let { escola ->
                _uiState.update {
                    it.copy(escolaAtual = escola, temEscola = true, carregandoEscola = false)
                }
                hasData = true
            }

            carregarTurmasDoCache()?.let { turmas ->
                _uiState.update { it.copy(turmasCompleta = turmas) }
                atualizarTabsVisiveis(turmas)
                filtrarTurmasPorClasse(null)
                hasData = true
                temConteudoDoCache = true
            }

            carregarProfessoresDoCache()?.let { professores ->
                _uiState.update { it.copy(professores = professores) }
                hasData = true
            }

            carregarPapeisDoCache()?.let { (pedagogico, coordenador, professor) ->
                _uiState.update {
                    it.copy(
                        isPedagogico = pedagogico,
                        isCoordenador = coordenador,
                        isProfessor = professor
                    )
                }
            }

            // Se turmas já vieram do cache, o shimmer de conteúdo pode sumir também;
            // caso contrário ele continua ativo até a busca em background responder.
            //
            // IMPORTANTE: só desligamos "carregandoEscola" aqui quando o cache
            // realmente tinha uma escola. Se hasData for false (ex.: instalação
            // nova sem cache), NÃO marcamos temEscola=false ainda — isso seria
            // concluir "não tem escola" antes da rede responder, e é o que fazia
            // a tela mostrar "criar escola" por alguns segundos antes da escola
            // real aparecer. Deixamos carregandoEscola=true até buscarDadosEmBackground
            // decidir de fato.
            _uiState.update {
                if (hasData) {
                    it.copy(
                        carregandoEscola = false,
                        temEscola = true,
                        carregandoConteudo = it.carregandoConteudo && !temConteudoDoCache
                    )
                } else {
                    it
                }
            }
        }.onFailure { Log.e(TAG, "Erro ao carregar cache rápido", it) }

        return hasData
    }

    private suspend fun buscarDadosEmBackground() {
        try {
            val escolaResultado = withContext(Dispatchers.IO) {
                runCatching {
                    functions
                        .getHttpsCallable("buscarEscolaDoUsuario")
                        .call(mapOf("userId" to userId))
                        .await()
                }
            }

            escolaResultado.onSuccess { result ->
                @Suppress("UNCHECKED_CAST")
                val data = result.getData() as? Map<String, Any>

                if (data != null) {
                    val escolaMap = data["escola"] as? Map<String, Any>
                    if (escolaMap != null) {
                        val escola = mapToEscola(escolaMap)
                        val isPedagogico = data["isPedagogico"] as? Boolean ?: false

                        salvarEscolaNoCache(escola)
                        salvarPapeisNoCache(
                            isPedagogico,
                            _uiState.value.isCoordenador,
                            _uiState.value.isProfessor
                        )

                        _uiState.update {
                            it.copy(
                                escolaAtual = escola,
                                temEscola = true,
                                isPedagogico = isPedagogico,
                                carregandoEscola = false
                            )
                        }

                        buscarDadosEscolaEmBackground(escola.id)
                        configurarListenerEscola(escola.id)
                    } else {
                        _uiState.update {
                            it.copy(carregandoEscola = false, carregandoConteudo = false, temEscola = false)
                        }
                    }
                }
            }

            escolaResultado.onFailure { e ->
                Log.w(TAG, "Erro ao buscar escola em background: ${e.message}")
                _uiState.update { it.copy(carregandoEscola = false, carregandoConteudo = false) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro na busca em background", e)
            _uiState.update { it.copy(carregandoEscola = false, carregandoConteudo = false) }
        } finally {
            isSyncing.set(false)
        }
    }

    private suspend fun buscarDadosEscolaEmBackground(escolaId: String) {
        try {
            val resultado = withContext(Dispatchers.IO) {
                runCatching {
                    functions
                        .getHttpsCallable("buscarDadosEscola")
                        .call(mapOf("escolaId" to escolaId, "userId" to userId))
                        .await()
                }
            }

            resultado.onSuccess { result ->
                @Suppress("UNCHECKED_CAST")
                val data = result.getData() as? Map<String, Any>

                if (data != null) {
                    val turmas = parseTurmasList(data)
                    val professores = parseProfessoresList(data)
                    val novoCoordenador = data["isCoordenador"] as? Boolean ?: false
                    val novoProfessor = data["isProfessor"] as? Boolean ?: false

                    salvarTurmasNoCache(turmas)
                    salvarProfessoresNoCache(professores)
                    salvarPapeisNoCache(_uiState.value.isPedagogico, novoCoordenador, novoProfessor)

                    _uiState.update {
                        it.copy(
                            turmasCompleta = turmas,
                            professores = professores,
                            isCoordenador = novoCoordenador,
                            isProfessor = novoProfessor,
                            carregandoConteudo = false
                        )
                    }
                    atualizarTabsVisiveis(turmas)
                    filtrarTurmasPorClasse(_uiState.value.classeAtualSelecionada)
                    atualizarTimestampSync()
                }
            }

            resultado.onFailure { e ->
                Log.w(TAG, "Erro ao buscar dados da escola em background: ${e.message}")
                _uiState.update { it.copy(carregandoConteudo = false) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar dados escola", e)
            _uiState.update { it.copy(carregandoConteudo = false) }
        }
    }

    private fun carregarDadosDoCacheSilencioso() {
        viewModelScope.launch { carregarDadosDoCacheRapido() }
    }

    fun forcarAtualizacao() {
        limparCache()
        iniciarBuscaSecreta(force = true)
    }

    private fun salvarEscolaNoCache(escola: Escola) {
        runCatching {
            cachePrefs.edit()
                .putString("escola_$userId", gson.toJson(escola))
                .putLong("escola_timestamp_$userId", System.currentTimeMillis())
                .apply()
        }.onFailure { Log.e(TAG, "Erro ao salvar escola no cache", it) }
    }

    private fun carregarEscolaDoCache(): Escola? = runCatching {
        val json = cachePrefs.getString("escola_$userId", null) ?: return null
        val ts = cachePrefs.getLong("escola_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        gson.fromJson(json, Escola::class.java)
    }.getOrNull()

    private fun salvarTurmasNoCache(turmas: List<Sala>) {
        runCatching {
            cachePrefs.edit()
                .putString("turmas_$userId", gson.toJson(turmas))
                .putLong("turmas_timestamp_$userId", System.currentTimeMillis())
                .apply()
        }.onFailure { Log.e(TAG, "Erro ao salvar turmas no cache", it) }
    }

    private fun carregarTurmasDoCache(): List<Sala>? = runCatching {
        val json = cachePrefs.getString("turmas_$userId", null) ?: return null
        val ts = cachePrefs.getLong("turmas_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        gson.fromJson<List<Sala>>(json, object : TypeToken<List<Sala>>() {}.type)
    }.getOrNull()

    private fun salvarProfessoresNoCache(professores: List<ProfessorStory>) {
        runCatching {
            cachePrefs.edit()
                .putString("professores_$userId", gson.toJson(professores))
                .putLong("professores_timestamp_$userId", System.currentTimeMillis())
                .apply()
        }.onFailure { Log.e(TAG, "Erro ao salvar professores no cache", it) }
    }

    private fun carregarProfessoresDoCache(): List<ProfessorStory>? = runCatching {
        val json = cachePrefs.getString("professores_$userId", null) ?: return null
        val ts = cachePrefs.getLong("professores_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        gson.fromJson<List<ProfessorStory>>(json, object : TypeToken<List<ProfessorStory>>() {}.type)
    }.getOrNull()

    private fun salvarPapeisNoCache(pedagogico: Boolean, coordenador: Boolean, professor: Boolean) {
        cachePrefs.edit()
            .putBoolean("papel_pedagogico_$userId", pedagogico)
            .putBoolean("papel_coordenador_$userId", coordenador)
            .putBoolean("papel_professor_$userId", professor)
            .putLong("papeis_timestamp_$userId", System.currentTimeMillis())
            .apply()
    }

    private fun carregarPapeisDoCache(): Triple<Boolean, Boolean, Boolean>? {
        val ts = cachePrefs.getLong("papeis_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        return Triple(
            cachePrefs.getBoolean("papel_pedagogico_$userId", false),
            cachePrefs.getBoolean("papel_coordenador_$userId", false),
            cachePrefs.getBoolean("papel_professor_$userId", false)
        )
    }

    private fun limparCache() {
        cachePrefs.edit()
            .remove("escola_$userId")
            .remove("escola_timestamp_$userId")
            .remove("turmas_$userId")
            .remove("turmas_timestamp_$userId")
            .remove("professores_$userId")
            .remove("professores_timestamp_$userId")
            .remove("papel_pedagogico_$userId")
            .remove("papel_coordenador_$userId")
            .remove("papel_professor_$userId")
            .remove("papeis_timestamp_$userId")
            .apply()
    }

    private fun atualizarTimestampSync() {
        cachePrefs.edit().putLong("last_sync_$userId", System.currentTimeMillis()).apply()
    }

    private fun carregarDadosUsuario() {
        val currentUser = auth.currentUser ?: run {
            userId = ""
            _uiState.update { it.copy(userId = "", userName = "Usuário", userPhotoUrl = "") }
            return
        }
        userId = currentUser.uid
        val nomeInicial = currentUser.displayName ?: "Usuário"
        val fotoInicial = currentUser.photoUrl?.toString() ?: ""
        _uiState.update { it.copy(userId = userId, userName = nomeInicial, userPhotoUrl = fotoInicial) }

        viewModelScope.launch {
            runCatching {
                val userDoc = withContext(Dispatchers.IO) {
                    // Cache primeiro: evita esperar rede toda vez que a tela abre.
                    // Se não houver nada em cache ainda, cai para o servidor.
                    runCatching {
                        db.collection("users").document(userId)
                            .get(com.google.firebase.firestore.Source.CACHE)
                            .await()
                    }.getOrElse {
                        db.collection("users").document(userId)
                            .get(com.google.firebase.firestore.Source.SERVER)
                            .await()
                    }
                }
                val nome = userDoc.getString("nome") ?: nomeInicial
                val foto = userDoc.getString("foto") ?: fotoInicial
                _uiState.update { it.copy(userName = nome, userPhotoUrl = foto) }
            }
        }
    }

    private fun atualizarTabsVisiveis(turmas: List<Sala>) {
        val classes = turmas.mapNotNull { extrairClasseDaTurma(it) }.toSet().sorted()
        _uiState.update { it.copy(classesDisponiveis = classes) }
    }

    private fun extrairClasseDaTurma(turma: Sala): Int? {
        if (turma.classe.isEmpty()) return null
        return "(\\d+)".toRegex().find(turma.classe)?.groupValues?.get(1)?.toIntOrNull()
    }

    fun filtrarTurmasPorClasse(classe: Int?) {
        val completa = _uiState.value.turmasCompleta
        val filtrada = if (classe == null) completa
        else completa.filter { extrairClasseDaTurma(it) == classe }

        _uiState.update {
            it.copy(classeAtualSelecionada = classe, turmasFiltrada = filtrada)
        }
    }

    fun adicionarProfessor(email: String, onResultado: (sucesso: Boolean, mensagem: String) -> Unit) {
        val escola = _uiState.value.escolaAtual ?: run {
            onResultado(false, "Escola ainda a carregar...")
            return
        }
        if (email.isBlank()) {
            onResultado(false, "Digite um email")
            return
        }

        viewModelScope.launch {
            runCatching {
                val resultado = withContext(Dispatchers.IO) {
                    functions
                        .getHttpsCallable("adicionarProfessor")
                        .call(mapOf("escolaId" to escola.id, "email" to email))
                        .await()
                }
                val response = resultado.getData() as? Map<*, *>
                response?.get("message") as? String ?: "Professor adicionado!"
            }.onSuccess { mensagem ->
                onResultado(true, mensagem)
                limparCache()
                iniciarBuscaSecreta(force = true)
            }.onFailure { e ->
                onResultado(false, e.message ?: "Erro ao adicionar professor")
            }
        }
    }

    private fun configurarListenerEscola(escolaId: String) {
        if (listenerConfigurado) return
        escolaListener?.remove()
        escolaListener = db.collection("escolas").document(escolaId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val escola = snapshot.toObject(Escola::class.java)?.copy(id = snapshot.id) ?: return@addSnapshotListener
                viewModelScope.launch {
                    salvarEscolaNoCache(escola)
                    if (_uiState.value.escolaAtual?.professoresIds != escola.professoresIds) {
                        _uiState.update { it.copy(escolaAtual = escola) }
                        if (!isSyncing.get()) {
                            isSyncing.set(true)
                            buscarDadosEscolaEmBackground(escola.id)
                            isSyncing.set(false)
                        }
                    }
                }
            }
        listenerConfigurado = true
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapToEscola(map: Map<String, Any>): Escola = Escola(
        id = map["id"] as? String ?: "",
        nome = map["nome"] as? String ?: "",
        pedagogicoId = map["pedagogicoId"] as? String ?: "",
        pedagogicoNome = map["pedagogicoNome"] as? String ?: "",
        professoresIds = (map["professoresIds"] as? List<String>) ?: emptyList(),
        pedagogicosIds = (map["pedagogicosIds"] as? List<String>) ?: emptyList(),
        membrosVinculadosIds = (map["membrosVinculadosIds"] as? List<String>) ?: emptyList(),
        ultimaSincronizacao = (map["ultimaSincronizacao"] as? Number)?.toLong(),
        dataCriacao = (map["dataCriacao"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    @Suppress("UNCHECKED_CAST")
    private fun parseTurmasList(data: Map<String, Any>): List<Sala> {
        val rawList = data["turmas"] as? List<*> ?: return emptyList()
        return rawList.mapNotNull { it as? Map<String, Any> }.mapNotNull { map ->
            try {
                val id = map["id"] as? String
                if (id.isNullOrEmpty()) return@mapNotNull null
                Sala(
                    id = id,
                    nome = map["nome"] as? String ?: "",
                    codigo = map["codigo"] as? String ?: "",
                    descricao = map["descricao"] as? String ?: "",
                    classe = map["classe"] as? String ?: "",
                    criadorId = map["criadorId"] as? String ?: "",
                    criadorNome = map["criadorNome"] as? String ?: "",
                    criadorFoto = map["criadorFoto"] as? String ?: "",
                    categoria = map["categoria"] as? String ?: "Geral",
                    privacidade = map["privacidade"] as? String ?: "publica",
                    escolaId = map["escolaId"] as? String ?: "",
                    cor = map["cor"] as? String ?: "bottom_nav_glow",
                    ativa = map["ativa"] as? Boolean ?: true,
                    totalMembros = when (val value = map["totalMembros"]) {
                        is Number -> value.toInt()
                        is String -> value.toIntOrNull() ?: 0
                        else -> 0
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao parsear turma", e)
                null
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseProfessoresList(data: Map<String, Any>): List<ProfessorStory> {
        val rawList = data["professores"] as? List<*> ?: return emptyList()
        return rawList.mapNotNull { it as? Map<String, Any> }.mapNotNull { map ->
            runCatching {
                val id = map["id"] as? String ?: return@mapNotNull null
                ProfessorStory(
                    id = id,
                    nome = map["nome"] as? String ?: "",
                    foto = map["foto"] as? String ?: "",
                    turma = map["turma"] as? String ?: "",
                    email = map["email"] as? String ?: "",
                    vinculadoEscola = map["vinculadoEscola"] as? Boolean ?: true
                )
            }.onFailure { Log.e(TAG, "Erro ao parsear professor", it) }.getOrNull()
        }
    }

    fun obterEscolaAtual(): Escola? = _uiState.value.escolaAtual
    fun obterTurmas(): List<Sala> = _uiState.value.turmasCompleta
    fun obterProfessores(): List<ProfessorStory> = _uiState.value.professores

    companion object {
        private const val TAG = "EscolaViewModel"
    }
}
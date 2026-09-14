import * as logger from "firebase-functions/logger";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";
import { enviarNotificacaoParaVarios } from "../notificacoes/enviarPush";

const REGION = "us-central1";

// ─────────────────────────────────────────────────────────────────
//  Rótulos de campo — mesmo layout usado no NotaScreen.kt
//  (ROTULOS_TRIMESTRE = ["1ºACS","2ºACS","3ºACS","MACS","AT","MT"]).
//  Se esse array mudar no Android, replicar aqui também.
// ─────────────────────────────────────────────────────────────────
const ROTULOS_CAMPO = ["1ª ACS", "2ª ACS", "3ª ACS", "MACS", "AT", "MT"];

function decodificarCampo(campo: number): string {
  if (!Number.isFinite(campo) || campo < 0) return `campo ${campo}`;
  const trimestre = Math.floor(campo / 6) + 1;
  const posicao = campo % 6;
  const rotulo = ROTULOS_CAMPO[posicao] ?? `campo ${posicao}`;
  return `${rotulo} do ${trimestre}º trimestre`;
}

// ─────────────────────────────────────────────────────────────────
//  Tipos de entrada
//
//  O Android chama isto com um lote pequeno de notas alteradas numa
//  sessão de edição (ex: ao sair do NotaScreen), não uma por chamada.
//  Todas as notas de uma mesma chamada pertencem à mesma turma/disciplina,
//  mas podem ser de alunos diferentes.
//
//  turmaId/disciplinaId/alunoId continuam sendo os IDs LOCAIS do
//  Android (Room/SQLite) — nunca foram, e não são agora, chaves de
//  documento na nuvem. Servem só para o Android corresponder a
//  resposta aos seus próprios registros locais, se precisar no
//  futuro. A localização do documento certo na nuvem é sempre feita
//  pelo codigoUnico correspondente (ver resolverTurmaEDisciplina e
//  resolverAluno abaixo).
// ─────────────────────────────────────────────────────────────────

interface NotaIndividualInput {
  alunoId: number;
  alunoNome: string;
  // Fallback enviado pelo cliente (Android) — usado SÓ quando o Firestore
  // ainda não tem nenhum codigoUnicoAluno gravado para este alunoId legado
  // (aluno novo, nunca passou por um backup completo). Quando o servidor já
  // tem um código gravado, ele prevalece sempre — ver resolução abaixo.
  codigoUnicoAluno?: string;
  campo: number;           // índice 0-17, mesmo esquema do NotasStore
  valorAntigo: string;     // referência do cliente — NÃO é usado para o diff
                            // (ver nota abaixo); serve só de contexto/log se precisar depurar.
  valorNovo: string;       // "" se foi apagado
}

interface LancarNotasRequest {
  turmaId: number;
  turmaNome: string;
  codigoUnicoTurma?: string;
  disciplinaId: number;
  disciplinaNome: string;
  codigoUnicoDisciplina?: string;
  professorNome: string;
  notas: NotaIndividualInput[];
}

interface LancarNotasResponse {
  totalGravadas: number;
  totalNotificadas: number;
}

function validarPayload(data: LancarNotasRequest): string | null {
  if (!data || typeof data !== "object") return "Payload ausente ou inválido";
  if (typeof data.turmaId !== "number") return "turmaId inválido";
  if (typeof data.disciplinaId !== "number") return "disciplinaId inválido";
  if (!Array.isArray(data.notas) || data.notas.length === 0)
    return "Nenhuma nota para lançar";
  if (data.notas.length > 100) return "Lote grande demais (máx. 100 notas por chamada)";
  for (const n of data.notas) {
    if (typeof n.alunoId !== "number" || typeof n.campo !== "number")
      return "Nota com alunoId/campo inválido";
  }
  return null;
}

function tipoAlteracao(
  antigo: string,
  novo: string
): "NOTA_LANCADA" | "NOTA_ALTERADA" | "NOTA_DELETADA" {
  return antigo === "" ? "NOTA_LANCADA" : novo === "" ? "NOTA_DELETADA" : "NOTA_ALTERADA";
}

function textoAcao(tipo: ReturnType<typeof tipoAlteracao>): string {
  switch (tipo) {
    case "NOTA_LANCADA":  return "lançou nota de";
    case "NOTA_ALTERADA": return "atualizou a nota de";
    case "NOTA_DELETADA": return "removeu a nota de";
  }
}

// ─────────────────────────────────────────────────────────────────
//  Função principal
// ─────────────────────────────────────────────────────────────────

export const lancarNotasIndividuais = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
  async (request): Promise<LancarNotasResponse> => {
    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para lançar notas."
      );
    }

    const userId = request.auth.uid;
    const data = request.data as LancarNotasRequest;

    const erroValidacao = validarPayload(data);
    if (erroValidacao) throw new HttpsError("invalid-argument", erroValidacao);

    const { turmaId, turmaNome, codigoUnicoTurma, disciplinaId, disciplinaNome, codigoUnicoDisciplina, professorNome, notas } = data;
    const db = admin.firestore();

    // ── Localiza a turma na nuvem ──
    //
    // ANTES: buscava direto por turmaRef = .doc(String(turmaId)) — o id
    // local do Android. Isso funcionava enquanto criarBackupTurma também
    // usava turma.id como chave do documento. Desde a correção que
    // trocou a chave para codigoUnico (turma.id muda a cada restauração,
    // então não pode ser chave estável — ver comentário em
    // criarBackupTurma.ts), essa busca direta passou a falhar sempre
    // que a turma foi restaurada ou criada depois da correção: o
    // documento simplesmente não existe nesse caminho, a function cai
    // no "failed-precondition" e a notificação nunca sai — silenciosa
    // para o professor, porque o app só loga o erro (ver
    // NotasStore.sincronizarPendentes) sem mostrar nada na tela.
    //
    // AGORA: se o Android já mandou codigoUnicoTurma (turma que já
    // passou por pelo menos um backup completo desde a atualização do
    // BackupTurmaEnviador), usa direto — caminho rápido e correto. Só
    // recorre ao fallback por chave legada quando o Android ainda não
    // tem esse código salvo localmente (ex.: app desatualizado, ou
    // turma cujo backup mais recente é anterior a esta correção).
    const turmasCollection = db.collection("backups").doc(userId).collection("turmas");

    let turmaRef: FirebaseFirestore.DocumentReference;
    let turmaSnap: FirebaseFirestore.DocumentSnapshot;

    if (codigoUnicoTurma) {
      turmaRef = turmasCollection.doc(codigoUnicoTurma.replace("-", "").toUpperCase());
      turmaSnap = await turmaRef.get();
    } else {
      // Fallback — mesma lógica de migração incremental de criarBackupTurma:
      // tenta achar pela chave antiga para descobrir o código gravado nela.
      const refLegadaTurma = turmasCollection.doc(String(turmaId));
      const snapLegadaTurma = await refLegadaTurma.get();
      const codigoLegadoTurma = snapLegadaTurma.exists
        ? (snapLegadaTurma.data()?.codigoUnico as string | undefined)
        : undefined;

      if (codigoLegadoTurma) {
        turmaRef = turmasCollection.doc(codigoLegadoTurma.replace("-", "").toUpperCase());
        turmaSnap = await turmaRef.get();
      } else {
        turmaRef = refLegadaTurma;
        turmaSnap = snapLegadaTurma;
      }
    }

    if (!turmaSnap.exists) {
      throw new HttpsError(
        "failed-precondition",
        "Esta turma ainda não tem backup. Faça um backup completo primeiro."
      );
    }
    const codigoTurma = turmaSnap.data()?.codigoUnico as string | undefined;
    if (!codigoTurma) {
      throw new HttpsError("failed-precondition", "Turma sem código único gerado.");
    }

    // ── Localiza a disciplina na nuvem — mesma lógica de cima ──
    let discRef: FirebaseFirestore.DocumentReference;
    // Precisa ficar acessível fora deste bloco: é reutilizada mais abaixo
    // na busca de código legado de cada aluno (aluno pré-migração estaria
    // registrado dentro desta referência específica, não em discRef já
    // resolvida por código).
    let refLegadaDisc: FirebaseFirestore.DocumentReference;

    if (codigoUnicoDisciplina) {
      discRef = turmaRef.collection("disciplinas").doc(codigoUnicoDisciplina.replace("-", "").toUpperCase());
      refLegadaDisc = turmaRef.collection("disciplinas").doc(String(disciplinaId));
    } else {
      refLegadaDisc = turmaRef.collection("disciplinas").doc(String(disciplinaId));
      const snapLegadaDisc = await refLegadaDisc.get();
      const codigoLegadoDisc = snapLegadaDisc.exists
        ? (snapLegadaDisc.data()?.codigoUnico as string | undefined)
        : undefined;

      discRef = codigoLegadoDisc
        ? turmaRef.collection("disciplinas").doc(codigoLegadoDisc.replace("-", "").toUpperCase())
        : refLegadaDisc;
    }

    // ── Agrupa notas por aluno (várias notas do mesmo aluno numa só escrita) ──
    const porAluno = new Map<
      number,
      { alunoNome: string; codigoUnicoAlunoCliente?: string; notas: NotaIndividualInput[] }
    >();
    for (const n of notas) {
      const entry =
        porAluno.get(n.alunoId) ??
        { alunoNome: n.alunoNome, codigoUnicoAlunoCliente: n.codigoUnicoAluno, notas: [] };
      // Se uma nota posterior do mesmo lote trouxer o código e a primeira não tinha, aproveita.
      if (!entry.codigoUnicoAlunoCliente && n.codigoUnicoAluno) {
        entry.codigoUnicoAlunoCliente = n.codigoUnicoAluno;
      }
      entry.notas.push(n);
      porAluno.set(n.alunoId, entry);
    }
    const alunoIds = Array.from(porAluno.keys());

    // ── Localiza cada aluno na nuvem ──
    //
    // ANTES: alunoRefs indexado por String(alunoId) local. Mesmo
    // problema de novo: desde a correção, aluno é gravado por
    // codigoUnicoAluno.
    //
    // AGORA: para cada aluno, tenta achar o documento legado por
    // alunoId dentro da disciplina ANTIGA (refLegadaDisc, que é onde
    // um aluno pré-migração estaria) para descobrir o
    // codigoUnicoAluno já gravado, e resolve daí a referência real
    // dentro de discRef (já resolvida acima). Se não achar nada,
    // trata como aluno novo (sem histórico) — o snapshot simplesmente
    // não existirá e o código será gerado do zero mais abaixo, como já
    // acontecia antes para alunos realmente novos.
    const snapsLegadosAluno = await Promise.all(
      alunoIds.map((id) => refLegadaDisc.collection("alunos").doc(String(id)).get())
    );

    const alunoRefs = new Map<number, FirebaseFirestore.DocumentReference>();
    alunoIds.forEach((id, i) => {
      const snapLegado = snapsLegadosAluno[i];
      const codigoLegadoAluno = snapLegado.exists
        ? (snapLegado.data()?.codigoUnicoAluno as string | undefined)
        : undefined;

      const ref = codigoLegadoAluno
        ? discRef.collection("alunos").doc(codigoLegadoAluno.replace("-", "").toUpperCase())
        : discRef.collection("alunos").doc(String(id)); // aluno novo, sem histórico ainda
      alunoRefs.set(id, ref);
    });

    const snaps = await Promise.all(alunoIds.map((id) => alunoRefs.get(id)!.get()));
    const snapPorAluno = new Map(alunoIds.map((id, i) => [id, snaps[i]]));

    let batch = db.batch();
    let opsNoBatch = 0;
    const batches: FirebaseFirestore.WriteBatch[] = [batch];
    function proximaOperacao(fn: (b: FirebaseFirestore.WriteBatch) => void) {
      if (opsNoBatch >= 500) {
        batch = db.batch();
        batches.push(batch);
        opsNoBatch = 0;
      }
      fn(batch);
      opsNoBatch++;
    }

    const timestampAgora = admin.firestore.FieldValue.serverTimestamp();

    interface NotaParaNotificar {
      campo: number;
      valorNovo: string;
      tipo: ReturnType<typeof tipoAlteracao>;
    }
    interface AlteracoesDoAluno {
      alteracoes: NotaParaNotificar[];
      // Uids dos encarregados já lidos do próprio documento do aluno —
      // ver comentário completo em consultarNotasPorCodigo.ts. Elimina a
      // necessidade de qualquer query/índice para notificar: o documento
      // já foi lido para o diff de notas, então isto vem "de graça".
      uidsEncarregados: string[];
    }
    const alteracoesPorCodigoAluno = new Map<string, AlteracoesDoAluno>();

    let totalGravadas = 0;

    for (const [alunoId, entry] of porAluno.entries()) {
      const snap = snapPorAluno.get(alunoId)!;
      const dadosAntigos = snap.exists ? snap.data() ?? {} : {};
      const notasAntigas = (dadosAntigos.notas as Record<string, string>) ?? {};
      const uidsEncarregados = (dadosAntigos.encarregadosVinculados as string[] | undefined) ?? [];

      // O Firestore é a fonte da verdade: se já houver um codigoUnicoAluno
      // gravado (aluno que já passou por um backup completo), ele prevalece
      // sempre, mesmo que o cliente envie um valor diferente. O código
      // enviado pelo cliente (codigoUnicoAlunoCliente) só é usado como
      // fallback quando o servidor ainda não tem nada — ex.: aluno criado
      // localmente e ainda sem histórico na nuvem. Se nenhum dos dois
      // existir, pula este aluno e segue com os demais do lote.
      const codigoAluno =
        (dadosAntigos.codigoUnicoAluno as string | undefined) ?? entry.codigoUnicoAlunoCliente;
      if (!codigoAluno) {
        logger.info("Aluno sem codigoUnicoAluno — pulando (faça um backup completo primeiro)", {
          userId, turmaId, disciplinaId, alunoId,
        });
        continue;
      }

      // Merge das notas novas por cima das antigas (não sobrescreve o resto do aluno)
      const notasAtualizadas: Record<string, string> = { ...notasAntigas };
      const alteracoesDesteAluno: NotaParaNotificar[] = [];

      for (const n of entry.notas) {
        const chave = String(n.campo);
        // Diff feito contra o que está gravado no Firestore agora, não contra
        // n.valorAntigo — se o cliente estiver com cache desatualizado (ex:
        // outro dispositivo editou entretanto), confiamos na fonte real.
        const valorAntigoReal = notasAntigas[chave] ?? "";
        if (valorAntigoReal === n.valorNovo) continue; // nada mudou de facto

        notasAtualizadas[chave] = n.valorNovo;
        totalGravadas++;

        alteracoesDesteAluno.push({
          campo: n.campo,
          valorNovo: n.valorNovo,
          tipo: tipoAlteracao(valorAntigoReal, n.valorNovo),
        });
      }

      if (alteracoesDesteAluno.length === 0) continue;

      const alunoRef = alunoRefs.get(alunoId)!;
      proximaOperacao((b) =>
        b.set(
          alunoRef,
          {
            nome: entry.alunoNome || dadosAntigos.nome || "",
            codigoUnicoAluno: codigoAluno,
            notas: notasAtualizadas,
            ultimaAtualizacao: timestampAgora,
          },
          { merge: true }
        )
      );

      const codigoLimpoAluno = codigoAluno.replace("-", "").toUpperCase();
      alteracoesPorCodigoAluno.set(codigoLimpoAluno, {
        alteracoes: alteracoesDesteAluno,
        uidsEncarregados,
      });
    }

    if (totalGravadas === 0) {
      return { totalGravadas: 0, totalNotificadas: 0 };
    }

    try {
      for (const b of batches) await b.commit();
    } catch (err) {
      logger.error("Erro ao gravar notas individuais", { userId, turmaId, disciplinaId, err });
      throw new HttpsError("internal", "Falha ao salvar as notas. Tente novamente.");
    }

    logger.info("Notas individuais lançadas", {
      userId, turmaId, disciplinaId, totalGravadas,
    });

    // ── Notifica encarregados — uma notificação específica por nota ──
    //
    // ANTES: fazia uma query collectionGroup("filhos").where("codigoTurma",
    // ...) para descobrir quem notificar — exigia um índice composto
    // dedicado (nunca chegou a ser criado em produção, motivo pelo qual a
    // notificação de nota nunca funcionou de fato) e cobra 1 leitura extra
    // por vínculo encontrado, além do custo da própria query.
    //
    // AGORA: os uids já vêm prontos em uidsEncarregados, lidos direto do
    // documento do aluno (ver loop acima e consultarNotasPorCodigo.ts) —
    // documento que já tínhamos aberto para o diff de notas. Zero queries
    // adicionais, zero índice necessário.
    let totalNotificadas = 0;
    try {
      let notifBatch = db.batch();
      let notifOps = 0;
      const notifBatches: FirebaseFirestore.WriteBatch[] = [notifBatch];
      function proximaNotifOp(fn: (b: FirebaseFirestore.WriteBatch) => void) {
        if (notifOps >= 500) {
          notifBatch = db.batch();
          notifBatches.push(notifBatch);
          notifOps = 0;
        }
        fn(notifBatch);
        notifOps++;
      }

      for (const [codigoAluno, { alteracoes, uidsEncarregados }] of alteracoesPorCodigoAluno.entries()) {
        if (uidsEncarregados.length === 0) continue;

        for (const uid of uidsEncarregados) {
          for (const alt of alteracoes) {
            const notifRef = db.collection("notificacoesAluno").doc();
            proximaNotifOp((b) =>
              b.set(notifRef, {
                uid,
                codigoAluno,
                codigoTurma,
                turmaNome: turmaNome ?? "",
                disciplina: disciplinaNome ?? "",
                professorNome: professorNome ?? "",
                campo: alt.campo,
                tipo: alt.tipo,
                valorNota: alt.valorNovo,
                lida: false,
                timestamp: timestampAgora,
              })
            );
            totalNotificadas++;
          }
        }
      }

      if (totalNotificadas > 0) {
        for (const b of notifBatches) await b.commit();
      }

      // Push — uma mensagem por aluno, listando cada nota alterada dele.
      const envios = Array.from(alteracoesPorCodigoAluno.entries()).map(
        async ([codigoAluno, { alteracoes, uidsEncarregados }]) => {
          if (uidsEncarregados.length === 0) return;

          const quem = professorNome
            ? `Prof. ${professorNome} (${disciplinaNome})`
            : disciplinaNome;

          const resumo = alteracoes
            .map((alt) => {
              const campoTxt = decodificarCampo(alt.campo);
              const acao = textoAcao(alt.tipo);

              return alt.tipo === "NOTA_DELETADA"
                ? `${acao} ${campoTxt}`
                : `${acao} ${campoTxt}: ${alt.valorNovo}`;
            })
            .join("; ");

          // Define o título da notificação conforme o tipo da alteração
          const tipos = [...new Set(alteracoes.map((a) => a.tipo))];

          let titulo = "Notas atualizadas";
          let tipoPush = "NOTAS_ATUALIZADAS";

          if (tipos.length === 1) {
            switch (tipos[0]) {
              case "NOTA_LANCADA":
                titulo = "Lançamento de notas";
                tipoPush = "NOTA_LANCADA";
                break;

              case "NOTA_ALTERADA":
                titulo = "Notas alteradas";
                tipoPush = "NOTA_ALTERADA";
                break;

              case "NOTA_DELETADA":
                titulo = "Notas removidas";
                tipoPush = "NOTA_DELETADA";
                break;
            }
          }

          await enviarNotificacaoParaVarios(
            uidsEncarregados,
            titulo,
            `${quem} ${resumo}.`,
            {
              tipo: tipoPush,
              turmaNome: turmaNome ?? "",
              codigoTurma,
              codigoAluno,
              disciplina: disciplinaNome ?? "",
            }
          );
        }
      );
      await Promise.all(envios);
    } catch (err: any) {
      // Não bloqueante — a nota já foi gravada e commitada acima; só a
      // notificação em si falhou (ex.: erro transitório no Firestore ou
      // no FCM). Logamos code/message explicitamente porque
      // logger.error({ err }) sozinho às vezes não serializa err.message
      // de forma legível.
      logger.error("Falha ao notificar encarregados (não bloqueante)", {
        turmaId, disciplinaId,
        codigo: err?.code,
        mensagem: err?.message,
        err,
      });
    }

    return { totalGravadas, totalNotificadas };
  }
);

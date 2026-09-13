import * as logger from "firebase-functions/logger";
import * as crypto from "crypto";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";

const CHARS  = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const REGION = "us-central1";

// ─────────────────────────────────────────────────────────────────
//  Tipos de entrada (o Android envia)
// ─────────────────────────────────────────────────────────────────

interface AlunoInput {
  id: number;
  nome: string;
  genero: string;
  idade: number;
  numero: number;
  temDeficiencia: boolean;
  tipoDeficiencia: string;
  ehOrfao: boolean;
  tipoOrfao: string;
  notas: Record<string, string>;
  // NOVO — mesmo papel de TurmaInput.codigoUnico: código já conhecido
  // localmente, se este aluno já passou por um backup alguma vez.
  codigoUnico?: string;
}

interface DisciplinaInput {
  id: number;
  nome: string;
  professorNome: string;
  nomecarga: string;
  descricao: string;
  alunos: AlunoInput[];
  // NOVO — mesmo papel de TurmaInput.codigoUnico.
  codigoUnico?: string;
}

interface TurmaInput {
  id: number;
  nome: string;
  descricao: string;
  classe: string;
  diretor: string;
  cor: string;
  // NOVO — o Android agora envia o código que já tem gravado
  // localmente (turma.codigo_unico), quando a turma já passou por
  // backup ou restauração alguma vez. Ausente/vazio só para turma
  // que nunca fez backup.
  codigoUnico?: string;
}

interface CriarBackupRequest {
  turma: TurmaInput;
  disciplinas: DisciplinaInput[];
}

interface AlunoRespostaCodigo {
  id: number;           // id local recebido no request — só para correlação nesta mesma resposta
  codigoUnico: string;
}

interface DisciplinaRespostaCodigo {
  id: number;           // idem
  codigoUnico: string;
  alunos: AlunoRespostaCodigo[];
}

interface CriarBackupResponse {
  codigoTurma: string;
  totalAlunos: number;
  totalDisciplinas: number;
  totalNotas: number;
  // NOVO — devolve os códigos usados (reaproveitados ou recém-gerados)
  // para cada disciplina e aluno, correlacionados pelo id local que veio
  // no request. O Android usa isto só para gravar codigo_unico de volta
  // nas entidades locais (ver BackupTurmaEnviador) — o id em si nunca é
  // persistido como chave de nada.
  disciplinas: DisciplinaRespostaCodigo[];
}

// ─────────────────────────────────────────────────────────────────
//  Geração de códigos
//
//  ANTES: gerarCodigoUnicoTurma(turmaId) era determinístico a partir
//  do turma.id local do Android. Isso quebrava sempre que a turma
//  era restaurada num aparelho novo (ou reinstalação), porque o Room
//  gera um id NOVO na restauração (de propósito, ver
//  RestaurarBackupViewModel) — então o mesmo backup lógico passava a
//  calcular um código diferente e a Cloud Function criava um
//  documento novo em vez de atualizar o existente.
//
//  AGORA: o código da turma deixa de depender do turma.id. É gerado
//  aleatoriamente na primeira vez (turma nunca fez backup) e, a
//  partir daí, o PRÓPRIO código passa a ser a chave estável do
//  documento — sobrevive a qualquer restauração/reinstalação, porque
//  o Android grava esse código de volta na entidade Turma local
//  (ver TurmaDao.atualizarCodigoUnico) e volta a enviá-lo nos
//  próximos backups.
// ─────────────────────────────────────────────────────────────────

// ─────────────────────────────────────────────────────────────────
//  Geração de código com verificação de colisão.
//
//  33^10 (~1,88 × 10^15) combinações para aluno e 33^8 (~1,4 trilhão)
//  para turma/disciplina tornam colisão praticamente impossível na
//  prática — mas mesmo "praticamente impossível" não é "impossível", e
//  alunos_codigo é consultada publicamente pelo app do encarregado
//  (sem login de professor), então uma colisão aqui significa um
//  encarregado vendo dados de outro aluno. Por isso, ao contrário de
//  simplesmente gerar e usar, confere no Firestore se o código já está
//  em uso e tenta de novo se estiver.
// ─────────────────────────────────────────────────────────────────

async function gerarCodigoSemColisao(
  db: FirebaseFirestore.Firestore,
  colecao: string,
  gerar: () => string,
  maxTentativas = 5
): Promise<string> {
  for (let tentativa = 0; tentativa < maxTentativas; tentativa++) {
    const codigo = gerar();
    const codigoLimpo = limparCodigo(codigo);
    const snap = await db.collection(colecao).doc(codigoLimpo).get();
    if (!snap.exists) return codigo;
    logger.info("Colisão de código, tentando novamente", { colecao, tentativa, codigoLimpo });
  }
  // Praticamente inatingível dado o tamanho do espaço de códigos, mas
  // falhar alto aqui é melhor do que silenciosamente aceitar uma
  // colisão e misturar dados de dois alunos/turmas diferentes.
  throw new HttpsError(
    "internal",
    "Não foi possível gerar um código único. Tente novamente."
  );
}

function gerarCodigoUnicoTurmaAleatorio(): string {
  const bytes = crypto.randomBytes(8);
  let codigo = "";
  for (let i = 0; i < 8; i++) codigo += CHARS[bytes[i] % CHARS.length];
  return `${codigo.slice(0, 4)}-${codigo.slice(4, 8)}`;
}

// Mesmo formato/tamanho de gerarCodigoUnicoTurmaAleatorio — função
// própria só para deixar claro, no restante do arquivo, qual entidade
// está sendo codificada em cada chamada.
function gerarCodigoUnicoDisciplinaAleatorio(): string {
  const bytes = crypto.randomBytes(8);
  let codigo = "";
  for (let i = 0; i < 8; i++) codigo += CHARS[bytes[i] % CHARS.length];
  return `${codigo.slice(0, 4)}-${codigo.slice(4, 8)}`;
}

// Código de aluno: 10 caracteres (33^10 ≈ 1,88 × 10^15 combinações —
// bem acima dos 33^6 anteriores). Formato AAAA-BBBBBB (4+6) para manter
// legível ao ditar/copiar, mesmo padrão visual dos demais códigos.
function gerarCodigoUnicoAlunoAleatorio(): string {
  const bytes = crypto.randomBytes(10);
  let codigo = "";
  for (let i = 0; i < 10; i++) codigo += CHARS[bytes[i] % CHARS.length];
  return `${codigo.slice(0, 4)}-${codigo.slice(4, 10)}`;
}

function limparCodigo(codigo: string): string {
  return codigo.replace("-", "").toUpperCase();
}

function validarPayload(data: CriarBackupRequest): string | null {
  if (!data || typeof data !== "object") return "Payload ausente ou inválido";
  if (!data.turma || typeof data.turma.id !== "number") return "Dados da turma inválidos";
  if (!Array.isArray(data.disciplinas) || data.disciplinas.length === 0)
    return "A turma precisa ter ao menos uma disciplina";
  for (const disc of data.disciplinas) {
    if (!Array.isArray(disc.alunos)) return `Disciplina '${disc.nome}' sem lista de alunos`;
  }
  return null;
}

// ─────────────────────────────────────────────────────────────────
//  Função principal
// ─────────────────────────────────────────────────────────────────

export const criarBackupTurma = onCall(
  {
    region: REGION,
    enforceAppCheck: false,
  },
async (request): Promise<CriarBackupResponse> => {

    logger.info("AUTH", request.auth);
    logger.info("APPCHECK", request.app);

    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para fazer backup."
      );
    }

    const userId = request.auth.uid;
    const data   = request.data as CriarBackupRequest;

    const erroValidacao = validarPayload(data);
    if (erroValidacao) throw new HttpsError("invalid-argument", erroValidacao);

    const { turma, disciplinas } = data;
    const db = admin.firestore();

    const turmasCollection = db.collection("backups").doc(userId).collection("turmas");

    // ── Resolve o código e o documento certo desta turma ──
    //
    // Quatro casos, nesta ordem:
    //
    // 1) Android já mandou codigoUnico → é a chave. Usa direto,
    //    reaproveitando o documento existente (upsert idempotente).
    //
    // 2) Android não mandou codigoUnico, MAS existe um documento
    //    antigo salvo sob a chave legada (turma.id) que já tinha um
    //    codigoUnico gravado (backup feito antes desta correção,
    //    turma nunca restaurada desde então) → migra: reaproveita
    //    esse código como chave nova, sem apagar o documento antigo
    //    (fica órfão mas inofensivo; pode ser limpo depois com uma
    //    faxina separada, não aqui).
    //
    // 2.5) Nem codigoUnico nem chave legada — cenário real encontrado:
    //    app reinstalado / dados limpos DEPOIS de a turma já ter sido
    //    migrada para a chave nova em um backup anterior. Nesse caso a
    //    chave legada (turma.id) já não existe mais (foi consumida na
    //    migração anterior), e o Android "esqueceu" o codigoUnico junto
    //    com a reinstalação. Gerar um código novo aqui seria uma
    //    tragédia silenciosa: cria uma SEGUNDA turma na nuvem, órfã da
    //    primeira, e quebra todo vínculo de encarregado já feito com o
    //    código antigo (foi exatamente isto que aconteceu e motivou
    //    este comentário). Antes de desistir, procura entre as turmas
    //    já existentes deste professor uma que bata por
    //    nome+classe+diretor — não é uma chave perfeita (dois
    //    professores… não, aqui já é escopado por userId, então é só
    //    risco de duas turmas do MESMO professor com nome+classe+
    //    diretor idênticos, que é raro e aceitável como último
    //    recurso). Loga alto para investigar se acontecer.
    //
    // 3) Nenhum dos três → turma realmente nova, gera código aleatório
    //    e cria o documento pela primeira vez.

    let codigoTurma: string | undefined = data.turma.codigoUnico?.trim() || undefined;
    let turmaRef: FirebaseFirestore.DocumentReference;
    let documentoJaExistia = false;

    if (codigoTurma) {
      // Caso 1 — chave estável já conhecida pelo Android.
      turmaRef = turmasCollection.doc(limparCodigo(codigoTurma));
      const snap = await turmaRef.get();
      documentoJaExistia = snap.exists;
    } else {
      // Caso 2 — tenta achar pelo documento legado (chave = turma.id).
      const refLegada = turmasCollection.doc(String(turma.id));
      const snapLegada = await refLegada.get();
      const codigoLegado = snapLegada.exists
        ? (snapLegada.data()?.codigoUnico as string | undefined)
        : undefined;

      if (snapLegada.exists && codigoLegado) {
        logger.info("Migrando documento legado (chave turma.id) para chave por código", {
          userId, turmaIdLegado: turma.id, codigoLegado,
        });
        codigoTurma = codigoLegado;
        turmaRef = turmasCollection.doc(limparCodigo(codigoLegado));
        const snapNova = await turmaRef.get();
        documentoJaExistia = snapNova.exists;
      } else {
        // Caso 2.5 — busca por nome+classe+diretor entre as turmas já
        // existentes deste professor, antes de assumir que é nova.
        const candidatasSnap = await turmasCollection
          .where("nome", "==", turma.nome ?? "")
          .where("classe", "==", turma.classe ?? "")
          .where("diretor", "==", turma.diretor ?? "")
          .limit(1)
          .get();

        const candidata = candidatasSnap.docs[0];
        const codigoCandidata = candidata?.data()?.codigoUnico as string | undefined;

        if (candidata && codigoCandidata) {
          logger.warn(
            "codigoUnico ausente no payload e sem chave legada — recuperado por " +
            "nome+classe+diretor. Provável reinstalação/limpeza de dados do app " +
            "após a turma já ter migrado para a chave nova.",
            { userId, turmaIdRecebido: turma.id, codigoRecuperado: codigoCandidata }
          );
          codigoTurma = codigoCandidata;
          turmaRef = candidata.ref;
          documentoJaExistia = true;
        } else {
          // Caso 3 — turma genuinamente nova.
          codigoTurma = gerarCodigoUnicoTurmaAleatorio();
          turmaRef = turmasCollection.doc(limparCodigo(codigoTurma));
          documentoJaExistia = false;
        }
      }
    }

    const codigoTurmaLimpo = limparCodigo(codigoTurma);

    // ── Resolve a referência de cada disciplina pela mesma lógica da
    //    turma: codigoUnico já conhecido é a chave; sem ele, tenta achar
    //    por nome dentro desta turma (mesmo raciocínio do Caso 2.5 da
    //    turma, acima — cobre reinstalação/limpeza de dados do app);
    //    só gera código novo se nenhuma das duas bater.
    interface DisciplinaResolvida {
      input: DisciplinaInput;
      ref: FirebaseFirestore.DocumentReference;
      codigoRef: FirebaseFirestore.DocumentReference;
      codigo: string;
    }

    const disciplinasResolvidas: DisciplinaResolvida[] = [];
    for (const disc of disciplinas) {
      let codigo = disc.codigoUnico?.trim() || undefined;

      if (!codigo) {
        const candidataSnap = await turmaRef
          .collection("disciplinas")
          .where("nome", "==", disc.nome ?? "")
          .limit(1)
          .get();
        const codigoCandidata = candidataSnap.docs[0]?.data()?.codigoUnico as string | undefined;
        if (codigoCandidata) {
          logger.warn(
            "Disciplina sem codigoUnico no payload — recuperada por nome dentro da turma.",
            { userId, disciplinaIdRecebido: disc.id, codigoRecuperado: codigoCandidata }
          );
          codigo = codigoCandidata;
        }
      }

      if (!codigo) codigo = gerarCodigoUnicoDisciplinaAleatorio();

      const codigoLimpo = limparCodigo(codigo);
      disciplinasResolvidas.push({
        input: disc,
        ref: turmaRef.collection("disciplinas").doc(codigoLimpo),
        codigoRef: db.collection("backups_codigo").doc(codigoTurmaLimpo)
          .collection("disciplinas").doc(codigoLimpo),
        codigo,
      });
    }

    // ── Códigos de aluno: mesma lógica — codigoUnico já conhecido é a
    //    chave; sem ele, tenta achar por nome+número dentro da
    //    disciplina (mesmo raciocínio do Caso 2.5 da turma — cobre
    //    reinstalação/limpeza de dados do app depois que o aluno já
    //    tinha código gravado); só gera código novo (verificado contra
    //    colisão em alunos_codigo, coleção pública consultada pelo app
    //    do encarregado sem login de professor) se nenhuma das duas
    //    bater. Sem este fallback, qualquer payload que chegasse sem
    //    codigoUnico gerava um código NOVO a cada vez — quebrando
    //    silenciosamente todo vínculo de encarregado já feito com o
    //    código antigo, mesmo o aluno sendo sempre o mesmo.
    interface AlunoResolvido {
      input: AlunoInput;
      codigo: string;
    }

    const alunosResolvidosPorDisc = new Map<number, AlunoResolvido[]>();
    let totalAlunos = 0;
    let totalNotas  = 0;

    for (const { input: disc, ref: discRefResolvida } of disciplinasResolvidas) {
      const resolvidos: AlunoResolvido[] = [];
      for (const aluno of disc.alunos) {
        let codigo = aluno.codigoUnico?.trim() || undefined;

        if (!codigo) {
          const candidataSnap = await discRefResolvida
            .collection("alunos")
            .where("nome", "==", aluno.nome ?? "")
            .where("numero", "==", aluno.numero ?? 0)
            .limit(1)
            .get();
          const codigoCandidata = candidataSnap.docs[0]?.data()?.codigoUnicoAluno as string | undefined;
          if (codigoCandidata) {
            logger.warn(
              "Aluno sem codigoUnico no payload — recuperado por nome+número dentro da disciplina.",
              { userId, alunoIdRecebido: aluno.id, codigoRecuperado: codigoCandidata }
            );
            codigo = codigoCandidata;
          }
        }

        if (!codigo) {
          codigo = await gerarCodigoSemColisao(db, "alunos_codigo", gerarCodigoUnicoAlunoAleatorio);
        }

        totalAlunos++;
        totalNotas += Object.keys(aluno.notas || {}).length;
        resolvidos.push({ input: aluno, codigo });
      }
      alunosResolvidosPorDisc.set(disc.id, resolvidos);
    }

    const timestampAgora = admin.firestore.FieldValue.serverTimestamp();

    // Batches (limite 500 operações/batch)
    let batch            = db.batch();
    let opsNoBatchAtual  = 0;
    const batches: FirebaseFirestore.WriteBatch[] = [batch];

    function proximaOperacao(fn: (b: FirebaseFirestore.WriteBatch) => void) {
      if (opsNoBatchAtual >= 500) {
        batch = db.batch();
        batches.push(batch);
        opsNoBatchAtual = 0;
      }
      fn(batch);
      opsNoBatchAtual++;
    }

    proximaOperacao((b) =>
      b.set(turmaRef, {
        nome: turma.nome ?? "",
        descricao: turma.descricao ?? "",
        classe: turma.classe ?? "",
        diretor: turma.diretor ?? "",
        cor: turma.cor ?? "",
        codigoUnico: codigoTurma,
        // Guardamos o último id local recebido só para depuração —
        // NUNCA usar este campo como chave de nada; ele muda a cada
        // restauração/reinstalação.
        ultimoIdLocalAndroid: turma.id,
        estatisticas: { totalDisciplinas: disciplinas.length, totalAlunos, totalNotas },
        metadados: { backupTimestamp: timestampAgora, usuarioId: userId },
      }, { merge: true })
    );

    const backupCodigoRef = db.collection("backups_codigo").doc(codigoTurmaLimpo);
    proximaOperacao((b) =>
      b.set(backupCodigoRef, {
        turma: {
          id: turma.id,
          nome: turma.nome ?? "",
          descricao: turma.descricao ?? "",
          classe: turma.classe ?? "",
          diretor: turma.diretor ?? "",
          cor: turma.cor ?? "",
        },
        codigoUnico: codigoTurma,
        userId,
        backupTimestamp: timestampAgora,
      }, { merge: true })
    );

    // Resposta devolvida ao Android — códigos usados por disciplina e
    // aluno, para gravação local (ver BackupTurmaEnviador).
    const disciplinasResp: DisciplinaRespostaCodigo[] = [];

    for (const { input: disc, ref: discRef, codigoRef: discCodigoRef, codigo: codigoDisc } of disciplinasResolvidas) {
      proximaOperacao((b) =>
        b.set(discRef, {
          nome: disc.nome ?? "",
          professorNome: disc.professorNome ?? "",
          nomecarga: disc.nomecarga ?? "",
          descricao: disc.descricao ?? "",
          codigoUnico: codigoDisc,
          ultimoIdLocalAndroid: disc.id,
        }, { merge: true })
      );

      proximaOperacao((b) =>
        b.set(discCodigoRef, {
          nome: disc.nome ?? "",
          professorNome: disc.professorNome ?? "",
          nomecarga: disc.nomecarga ?? "",
          descricao: disc.descricao ?? "",
          codigoUnico: codigoDisc,
        }, { merge: true })
      );

      const alunosResolvidos = alunosResolvidosPorDisc.get(disc.id) ?? [];
      const alunosResp: AlunoRespostaCodigo[] = [];

      for (const { input: aluno, codigo: codigoAluno } of alunosResolvidos) {
        const codigoAlunoLimpo = limparCodigo(codigoAluno);
        const alunoRef       = discRef.collection("alunos").doc(codigoAlunoLimpo);
        const alunoCodigoRef = discCodigoRef.collection("alunos").doc(codigoAlunoLimpo);

        const alunoData = {
          nome: aluno.nome ?? "",
          genero: aluno.genero ?? "",
          idade: aluno.idade ?? 0,
          numero: aluno.numero ?? 0,
          codigoUnicoAluno: codigoAluno,
          temDeficiencia: aluno.temDeficiencia ?? false,
          tipoDeficiencia: aluno.tipoDeficiencia ?? "",
          ehOrfao: aluno.ehOrfao ?? false,
          tipoOrfao: aluno.tipoOrfao ?? "",
          notas: aluno.notas ?? {},
          ultimoIdLocalAndroid: aluno.id,
        };

        proximaOperacao((b) => b.set(alunoRef, alunoData, { merge: true }));
        proximaOperacao((b) => b.set(alunoCodigoRef, alunoData, { merge: true }));

        const indexRef = db.collection("alunos_codigo").doc(codigoAlunoLimpo);
        proximaOperacao((b) =>
          b.set(indexRef, {
            alunoNome: aluno.nome ?? "",
            alunoNumero: aluno.numero ?? 0,
            turmaNome: turma.nome ?? "",
            turmaClasse: turma.classe ?? "",
            codigoTurma,
            timestampGeracao: timestampAgora,
          }, { merge: true })
        );

        alunosResp.push({ id: aluno.id, codigoUnico: codigoAluno });
      }

      disciplinasResp.push({ id: disc.id, codigoUnico: codigoDisc, alunos: alunosResp });
    }

    // Executa batches em sequência
    try {
      for (const b of batches) await b.commit();
    } catch (err) {
      logger.error("Erro ao commitar backup", { userId, turmaId: turma.id, err });
      throw new HttpsError("internal", "Falha ao salvar o backup. Tente novamente.");
    }

    logger.info("Backup criado com sucesso", {
      userId, turmaId: turma.id, codigoTurma, totalAlunos, totalNotas, documentoJaExistia,
    });

    return {
      codigoTurma,
      totalAlunos,
      totalDisciplinas: disciplinas.length,
      totalNotas,
      disciplinas: disciplinasResp,
    };
  }
);

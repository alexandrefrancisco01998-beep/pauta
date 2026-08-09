import * as functions from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import ExcelJS from "exceljs";

/**
 * Mapa 2 — Mapa de Aproveitamento da Escola.
 *
 * Para cada turma da escola: busca alunos e as suas notas por disciplina
 * (mesma estrutura usada por SalaPdfGenerator: salas/{id}/alunos/{id}/notas/{disciplinaId},
 * campos campo_0..17, onde campo_5/11/17 = MT do 1º/2º/3º trimestre),
 * calcula a Nota Final por disciplina (média dos trimestres lançados),
 * a Média Geral do aluno (média das NF de todas as disciplinas) e o
 * resultado (aprovado/não aprovado, conforme a classe).
 *
 * Devolve o resumo por turma (para a tabela) e o Excel completo
 * em base64 (fundo branco, texto preto, cabeçalho cinza leve).
 *
 * Cada chamada é independente do Mapa Estatístico.
 */
export const gerarMapaAproveitamentoEscola = functions.onCall(
  { region: "us-central1", timeoutSeconds: 300, memory: "512MiB" },
  async (request) => {
    const escolaId = request.data?.escolaId as string;
    if (!escolaId) {
      throw new functions.HttpsError("invalid-argument", "escolaId é obrigatório");
    }

    const db = admin.firestore();

    const escolaDoc = await db.collection("escolas").doc(escolaId).get();
    if (!escolaDoc.exists) {
      throw new functions.HttpsError("not-found", "Escola não encontrada");
    }
    const escolaNome = (escolaDoc.data()?.nome as string) ?? "Escola";

    const turmasSnap = await db
      .collection("salas")
      .where("escolaId", "==", escolaId)
      .get();

    type ResultadoAluno = { nome: string; mg: number | null; aprovado: boolean | null };
    type TurmaProcessada = {
      turmaId: string;
      turmaNome: string;
      classe: string;
      alunos: ResultadoAluno[];
    };

    const turmasProcessadas: TurmaProcessada[] = [];

    // Processa turmas em paralelo (cada turma processa os seus alunos/disciplinas internamente)
    await Promise.all(
      turmasSnap.docs.map(async (turmaDoc) => {
        const turma = turmaDoc.data();
        const salaId = turmaDoc.id;

        const [disciplinasSnap, alunosSnap] = await Promise.all([
          db.collection("salas").doc(salaId).collection("disciplinas").get(),
          db.collection("salas").doc(salaId).collection("alunos").orderBy("nome").get(),
        ]);

        const disciplinas = disciplinasSnap.docs.map((d) => ({ id: d.id, nome: d.data().nome ?? "" }));

        const alunosResultado: ResultadoAluno[] = await Promise.all(
          alunosSnap.docs.map(async (alunoDoc) => {
            const nomeAluno = alunoDoc.data().nome ?? "";

            const notasPorDisciplina = await Promise.all(
              disciplinas.map(async (disc) => {
                const notaDoc = await db
                  .collection("salas")
                  .doc(salaId)
                  .collection("alunos")
                  .doc(alunoDoc.id)
                  .collection("notas")
                  .doc(disc.id)
                  .get();

                const campo = (i: number) => {
                  const v = notaDoc.get(`campo_${i}`);
                  const n = typeof v === "string" ? parseFloat(v.replace(",", ".")) : NaN;
                  return Number.isFinite(n) ? n : null;
                };
                // campo_5, campo_11, campo_17 = MT do 1º/2º/3º trimestre
                const mts = [campo(5), campo(11), campo(17)].filter((v): v is number => v !== null);
                if (mts.length === 0) return null;
                return Math.round(mts.reduce((a, b) => a + b, 0) / mts.length); // NF da disciplina
              })
            );

            const nfsValidas = notasPorDisciplina.filter((v): v is number => v !== null);
            const mg =
              nfsValidas.length === disciplinas.length && disciplinas.length > 0
                ? nfsValidas.reduce((a, b) => a + b, 0) / nfsValidas.length
                : null;

            return {
              nome: nomeAluno,
              mg,
              aprovado: mg === null ? null : mg >= 10,
            };
          })
        );

        turmasProcessadas.push({
          turmaId: salaId,
          turmaNome: turma.nome ?? "",
          classe: turma.classe ?? "",
          alunos: alunosResultado,
        });
      })
    );

    turmasProcessadas.sort((a, b) => a.turmaNome.localeCompare(b.turmaNome, "pt"));

    const linhasPorTurma = turmasProcessadas.map((t) => {
      const comResultado = t.alunos.filter((a) => a.aprovado !== null);
      const aprovados = comResultado.filter((a) => a.aprovado).length;
      const naoAprovados = comResultado.length - aprovados;
      const medias = t.alunos.map((a) => a.mg).filter((v): v is number => v !== null);
      const mediaGeral = medias.length > 0 ? medias.reduce((a, b) => a + b, 0) / medias.length : null;
      const taxaAproveitamento = comResultado.length > 0 ? (aprovados / comResultado.length) * 100 : 0;

      return {
        turmaId: t.turmaId,
        turmaNome: t.turmaNome,
        classe: t.classe,
        totalAlunos: t.alunos.length,
        aprovados,
        naoAprovados,
        mediaGeral,
        taxaAproveitamento,
      };
    });

    const totalAlunos = turmasProcessadas.reduce((soma, t) => soma + t.alunos.length, 0);
    const geradoEm = Date.now();

    const xlsxBase64 = await gerarExcelAproveitamento({
      escolaNome,
      geradoEm,
      linhasPorTurma,
    });

    return {
      escolaNome,
      geradoEm,
      totalAlunos,
      linhasPorTurma,
      xlsxBase64,
    };
  }
);

// ==================== EXCEL ====================

/** Cor de cabeçalho: cinza leve (equivalente ao #EBEBEB do PDF) */
const COR_CABECALHO = "FFEBEBEB"; // ARGB

/** Borda fina preta para todas as células de dados */
const BORDA_FINA: Partial<ExcelJS.Border> = { style: "thin", color: { argb: "FF000000" } };
const BORDAS_CELULA: Partial<ExcelJS.Borders> = {
  top: BORDA_FINA,
  left: BORDA_FINA,
  bottom: BORDA_FINA,
  right: BORDA_FINA,
};

async function gerarExcelAproveitamento(dados: {
  escolaNome: string;
  geradoEm: number;
  linhasPorTurma: Array<{
    turmaNome: string;
    classe: string;
    totalAlunos: number;
    aprovados: number;
    naoAprovados: number;
    mediaGeral: number | null;
    taxaAproveitamento: number;
  }>;
}): Promise<string> {
  const wb = new ExcelJS.Workbook();
  wb.creator = "Pautaa";
  wb.created = new Date(dados.geradoEm);

  const ws = wb.addWorksheet("Aproveitamento Escolar", {
    pageSetup: { paperSize: 9 /* A4 */, orientation: "landscape", fitToPage: true, fitToWidth: 1 },
  });

  // ── larguras das colunas ──────────────────────────────────────────────
  ws.columns = [
    { key: "turma",   width: 28 },
    { key: "classe",  width: 12 },
    { key: "aprov",   width: 14 },
    { key: "naprov",  width: 16 },
    { key: "media",   width: 14 },
    { key: "taxa",    width: 12 },
  ];

  const NCOLS = 6;
  const dataFormatada = new Date(dados.geradoEm).toLocaleString("pt-PT", {
    dateStyle: "long",
    timeStyle: "short",
  });

  // ── Cabeçalho institucional ───────────────────────────────────────────
  const addTitulo = (texto: string, tamanho: number, negrito = false) => {
    const row = ws.addRow([texto]);
    ws.mergeCells(row.number, 1, row.number, NCOLS);
    const cell = row.getCell(1);
    cell.font = { name: "Arial", size: tamanho, bold: negrito, color: { argb: "FF000000" } };
    cell.alignment = { horizontal: "center", vertical: "middle" };
    cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: "FFFFFFFF" } };
    row.height = tamanho + 8;
  };

  addTitulo("REPÚBLICA DE MOÇAMBIQUE", 14, true);
  addTitulo("MINISTÉRIO DA EDUCAÇÃO E CULTURA", 11, true);
  addTitulo(dados.escolaNome.toUpperCase(), 11, true);
  addTitulo("MAPA DE APROVEITAMENTO ESCOLAR", 11, true);
  addTitulo(`Gerado em ${dataFormatada}`, 8);
  ws.addRow([]); // espaço

  // ── Linha de cabeçalho da tabela ─────────────────────────────────────
  const HEADERS = ["TURMA", "CLASSE", "APROVADOS", "NÃO APROVADOS", "MÉDIA GERAL", "TAXA (%)"];
  const headerRow = ws.addRow(HEADERS);
  headerRow.height = 18;
  headerRow.eachCell((cell) => {
    cell.font = { name: "Arial", size: 9, bold: true, color: { argb: "FF000000" } };
    cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: COR_CABECALHO } };
    cell.alignment = { horizontal: "center", vertical: "middle", wrapText: true };
    cell.border = BORDAS_CELULA;
  });

  // ── Linhas de dados ───────────────────────────────────────────────────
  const fmt = (n: number | null) => (n === null ? "—" : parseFloat(n.toFixed(1)));

  dados.linhasPorTurma.forEach((l) => {
    const row = ws.addRow([
      l.turmaNome,
      l.classe,
      l.aprovados,
      l.naoAprovados,
      fmt(l.mediaGeral),
      parseFloat(l.taxaAproveitamento.toFixed(1)),
    ]);
    row.height = 16;

    row.eachCell({ includeEmpty: true }, (cell, colIdx) => {
      cell.font = { name: "Arial", size: 9, color: { argb: "FF000000" } };
      cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: "FFFFFFFF" } };
      cell.border = BORDAS_CELULA;

      // Coluna TAXA (%) em negrito; números centrados
      if (colIdx === 6) {
        cell.font = { ...cell.font, bold: true };
        cell.alignment = { horizontal: "center", vertical: "middle" };
      } else if (colIdx >= 3) {
        cell.alignment = { horizontal: "center", vertical: "middle" };
      } else {
        cell.alignment = { horizontal: "left", vertical: "middle" };
      }
    });
  });

  // ── Rodapé ────────────────────────────────────────────────────────────
  ws.addRow([]);
  const rodapeRow = ws.addRow(["Documento criado por Pautaa • gerado automaticamente"]);
  ws.mergeCells(rodapeRow.number, 1, rodapeRow.number, NCOLS);
  const rodapeCell = rodapeRow.getCell(1);
  rodapeCell.font = { name: "Arial", size: 7, italic: true, color: { argb: "FF666666" } };
  rodapeCell.alignment = { horizontal: "right" };

  // ── Serializar para base64 ────────────────────────────────────────────
  const buffer = await wb.xlsx.writeBuffer();
  return Buffer.from(buffer).toString("base64");
}

import * as functions from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import ExcelJS from "exceljs";

/**
 * Mapa 1 — Estatística de Alunos da Escola.
 *
 * Agrega, por TODAS as turmas vinculadas a `escolaId`, a contagem de
 * alunos por género (idêntico ao que SalaTotaisFragment já faz por
 * turma isolada — aqui é o mesmo cálculo, mas somado a nível da escola).
 *
 * Cada chamada é independente: não depende do Mapa de Aproveitamento.
 *
 * Estrutura Firestore usada (mesma do app):
 *   escolas/{escolaId}
 *   salas/{salaId}                -> escolaId, nome, classe
 *   salas/{salaId}/alunos/{id}    -> sexo: "H"|"M"
 */
export const gerarMapaEstatisticoEscola = functions.onCall(
  { region: "us-central1" },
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

    // 1. Todas as turmas desta escola
    const turmasSnap = await db
      .collection("salas")
      .where("escolaId", "==", escolaId)
      .get();

    const linhasPorTurma: Array<{
      turmaId: string;
      turmaNome: string;
      classe: string;
      totalHomens: number;
      totalMulheres: number;
      totalAlunos: number;
    }> = [];

    let totalHomens = 0;
    let totalMulheres = 0;

    // 2. Para cada turma, contar alunos por sexo (em paralelo)
    await Promise.all(
      turmasSnap.docs.map(async (turmaDoc) => {
        const turma = turmaDoc.data();
        const alunosSnap = await db
          .collection("salas")
          .doc(turmaDoc.id)
          .collection("alunos")
          .get();

        let h = 0;
        let m = 0;
        alunosSnap.forEach((alunoDoc) => {
          const sexo = String(alunoDoc.data()?.sexo ?? "").toUpperCase().trim();
          if (sexo === "H") h++;
          else if (sexo === "M") m++;
        });

        linhasPorTurma.push({
          turmaId: turmaDoc.id,
          turmaNome: turma.nome ?? "",
          classe: turma.classe ?? "",
          totalHomens: h,
          totalMulheres: m,
          totalAlunos: alunosSnap.size,
        });

        totalHomens += h;
        totalMulheres += m;
      })
    );

    linhasPorTurma.sort((a, b) => a.turmaNome.localeCompare(b.turmaNome, "pt"));

    const totalAlunos = totalHomens + totalMulheres;
    const geradoEm = Date.now();

    // 3. Excel (fundo branco, texto preto, cabeçalho cinza leve)
    const xlsxBase64 = await gerarExcelEstatistico({
      escolaNome,
      geradoEm,
      totalAlunos,
      totalHomens,
      totalMulheres,
      linhasPorTurma,
    });

    return {
      escolaNome,
      geradoEm,
      totalAlunos,
      totalHomens,
      totalMulheres,
      linhasPorTurma,
      xlsxBase64,
    };
  }
);

// ==================== EXCEL ====================

/** Cor de cabeçalho: cinza leve (equivalente ao #EBEBEB do PDF anterior) */
const COR_CABECALHO = "FFEBEBEB"; // ARGB

/** Borda fina preta para todas as células de dados */
const BORDA_FINA: Partial<ExcelJS.Border> = { style: "thin", color: { argb: "FF000000" } };
const BORDAS_CELULA: Partial<ExcelJS.Borders> = {
  top: BORDA_FINA,
  left: BORDA_FINA,
  bottom: BORDA_FINA,
  right: BORDA_FINA,
};

async function gerarExcelEstatistico(dados: {
  escolaNome: string;
  geradoEm: number;
  totalAlunos: number;
  totalHomens: number;
  totalMulheres: number;
  linhasPorTurma: Array<{
    turmaNome: string;
    classe: string;
    totalHomens: number;
    totalMulheres: number;
    totalAlunos: number;
  }>;
}): Promise<string> {
  const wb = new ExcelJS.Workbook();
  wb.creator = "Pautaa";
  wb.created = new Date(dados.geradoEm);

  const ws = wb.addWorksheet("Estatístico de Alunos", {
    pageSetup: { paperSize: 9 /* A4 */, orientation: "landscape", fitToPage: true, fitToWidth: 1 },
  });

  // ── larguras das colunas ──────────────────────────────────────────────
  ws.columns = [
    { key: "turma",    width: 28 },
    { key: "classe",   width: 12 },
    { key: "homens",   width: 10 },
    { key: "mulheres", width: 12 },
    { key: "total",    width: 10 },
  ];

  const NCOLS = 5;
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
  addTitulo("MAPA ESTATÍSTICO DE ALUNOS", 11, true);
  addTitulo(`Gerado em ${dataFormatada}`, 8);

  // ── Linha de totais resumidos ─────────────────────────────────────────
  const totalRow = ws.addRow([
    `Total de alunos: ${dados.totalAlunos}`,
    `Homens: ${dados.totalHomens}`,
    `Mulheres: ${dados.totalMulheres}`,
    "",
    "",
  ]);
  totalRow.height = 16;
  [1, 2, 3].forEach((colIdx) => {
    const cell = totalRow.getCell(colIdx);
    cell.font = { name: "Arial", size: 9, bold: true, color: { argb: "FF000000" } };
    cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: "FFFFFFFF" } };
    cell.alignment = { horizontal: "left", vertical: "middle" };
  });

  ws.addRow([]); // espaço

  // ── Linha de cabeçalho da tabela ─────────────────────────────────────
  const HEADERS = ["TURMA", "CLASSE", "H", "M", "TOTAL"];
  const headerRow = ws.addRow(HEADERS);
  headerRow.height = 18;
  headerRow.eachCell((cell) => {
    cell.font = { name: "Arial", size: 9, bold: true, color: { argb: "FF000000" } };
    cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: COR_CABECALHO } };
    cell.alignment = { horizontal: "center", vertical: "middle" };
    cell.border = BORDAS_CELULA;
  });

  // ── Linhas de dados ───────────────────────────────────────────────────
  dados.linhasPorTurma.forEach((l) => {
    const row = ws.addRow([
      l.turmaNome,
      l.classe,
      l.totalHomens,
      l.totalMulheres,
      l.totalAlunos,
    ]);
    row.height = 16;

    row.eachCell({ includeEmpty: true }, (cell, colIdx) => {
      cell.font = { name: "Arial", size: 9, color: { argb: "FF000000" } };
      cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: "FFFFFFFF" } };
      cell.border = BORDAS_CELULA;

      if (colIdx === 5) {
        // Coluna TOTAL em negrito
        cell.font = { ...cell.font, bold: true };
        cell.alignment = { horizontal: "center", vertical: "middle" };
      } else if (colIdx >= 2) {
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

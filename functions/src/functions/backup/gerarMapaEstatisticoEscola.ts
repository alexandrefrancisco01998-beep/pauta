import * as functions from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import ExcelJS from "exceljs";
import PDFDocument from "pdfkit";

/**
 * Mapa 1 — Estatística de Alunos da Escola.
 *
 * Agrega, por TODAS as turmas vinculadas a `escolaId`, a contagem de
 * alunos por género (idêntico ao que SalaTotaisFragment já faz por
 * turma isolada — aqui é o mesmo cálculo, mas somado a nível da escola).
 *
 * Devolve os dois formatos sempre — pdfBase64 e xlsxBase64 — para o
 * professor escolher no app qual quer exportar (dois botões).
 *
 * O PDF replica FIELMENTE o padrão visual de MapaTurmaScreen.kt
 * (mopaestatisco): cabeçalho enxuto — Título / Nome da Escola / Data /
 * linha separadora — sem bloco institucional, tabelas em
 * preto/branco/cinza.
 *
 * Estrutura Firestore usada (mesma do app):
 *   escolas/{escolaId}
 *   salas/{salaId}                -> escolaId, nome, classe
 *   salas/{salaId}/alunos/{id}    -> sexo: "H"|"M", idade: number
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
      idadesGenero: Record<string, { h: number; m: number }>;
    }> = [];

    let totalHomens = 0;
    let totalMulheres = 0;

    // 2. Para cada turma, contar alunos por sexo E por idade (em paralelo)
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
        const idadesGenero: Record<string, { h: number; m: number }> = {};

        alunosSnap.forEach((alunoDoc) => {
          const alunoData = alunoDoc.data();
          const sexo = String(alunoData?.sexo ?? "").toUpperCase().trim();
          const idade = Number(alunoData?.idade ?? 0);

          if (sexo === "H") h++;
          else if (sexo === "M") m++;

          if (idade > 0) {
            const chave = String(idade);
            if (!idadesGenero[chave]) idadesGenero[chave] = { h: 0, m: 0 };
            if (sexo === "H") idadesGenero[chave].h++;
            else if (sexo === "M") idadesGenero[chave].m++;
          }
        });

        linhasPorTurma.push({
          turmaId: turmaDoc.id,
          turmaNome: turma.nome ?? "",
          classe: turma.classe ?? "",
          totalHomens: h,
          totalMulheres: m,
          totalAlunos: alunosSnap.size,
          idadesGenero,
        });

        totalHomens += h;
        totalMulheres += m;
      })
    );

    linhasPorTurma.sort((a, b) => a.turmaNome.localeCompare(b.turmaNome, "pt"));

    const totalAlunos = totalHomens + totalMulheres;
    const geradoEm = Date.now();

    const dadosComuns = {
      escolaNome,
      geradoEm,
      totalAlunos,
      totalHomens,
      totalMulheres,
      linhasPorTurma,
    };

    // 3. Gera PDF e Excel em paralelo — o professor escolhe no app
    const [pdfBase64, xlsxBase64] = await Promise.all([
      gerarPdfEstatistico(dadosComuns),
      gerarExcelEstatistico(dadosComuns),
    ]);

    return {
      ...dadosComuns,
      pdfBase64,
      xlsxBase64,
    };
  }
);

// ==================== PDF (padrão MapaTurmaScreen.kt) ====================

/**
 * Paleta idêntica à do PDF local (mopaestatisco em MapaTurmaScreen.kt):
 * preto/branco/cinza, sem cor viva.
 */
const PDF_PRETO = "#000000";
const PDF_CINZA_ESCURO = "#646464"; // BaseColor(100,100,100)
const PDF_FUNDO_CINZA = "#F5F5F5"; // BaseColor(245,245,245)

interface DadosEstatistico {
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
    idadesGenero: Record<string, { h: number; m: number }>;
  }>;
}

function formatarDataPt(timestampMs: number): string {
  const data = new Date(timestampMs);
  return data.toLocaleDateString("pt-PT", {
    day: "2-digit",
    month: "long",
    year: "numeric",
  });
}

async function gerarPdfEstatistico(dados: DadosEstatistico): Promise<string> {
  return new Promise((resolve, reject) => {
    const doc = new PDFDocument({
      size: "A4",
      margin: 56.7, // 2cm, igual à margem do mopaestatisco
      info: {
        Author: "Pautaa",
        Creator: "Pautaa",
        Title: "Mapa Estatístico da Escola",
        Subject: "Estatísticas de alunos por turma",
      },
    });

    const chunks: Buffer[] = [];
    doc.on("data", (chunk) => chunks.push(chunk));
    doc.on("end", () => resolve(Buffer.concat(chunks).toString("base64")));
    doc.on("error", reject);

    const larguraUtil = doc.page.width - doc.page.margins.left - doc.page.margins.right;

    // ── Cabeçalho — EXATAMENTE como MapaTurmaScreen.kt:
    //    Título / Nome da Escola / Data / linha separadora.
    //    Sem bloco institucional (sem República/Ministério). ──────────
    doc
      .font("Helvetica-Bold")
      .fontSize(16)
      .fillColor(PDF_PRETO)
      .text("Mapa Estatístico da Escola", { align: "left" });
    doc.moveDown(0.15);

    doc
      .font("Helvetica")
      .fontSize(11)
      .fillColor(PDF_PRETO)
      .text(dados.escolaNome, { align: "left" });
    doc.moveDown(0.15);

    doc
      .font("Helvetica")
      .fontSize(9)
      .fillColor(PDF_CINZA_ESCURO)
      .text(`Gerado em ${formatarDataPt(dados.geradoEm)}`, { align: "left" });
    doc.moveDown(0.5);

    const yLinha = doc.y;
    doc
      .moveTo(doc.page.margins.left, yLinha)
      .lineTo(doc.page.margins.left + larguraUtil, yLinha)
      .lineWidth(0.5)
      .strokeColor(PDF_PRETO)
      .stroke();
    doc.moveDown(1);

    // ── Resumo (Total / Homens / Mulheres) ───────────────────────────
    doc
      .font("Helvetica-Bold")
      .fontSize(10)
      .fillColor(PDF_PRETO)
      .text(
        `Total: ${dados.totalAlunos}    Homens: ${dados.totalHomens}    Mulheres: ${dados.totalMulheres}`,
        { align: "left" }
      );
    doc.moveDown(1);

    // ── Grelha de idades, UMA SEÇÃO POR TURMA — reproduz fielmente
    //    adicionarTabelaEstatisticas() do MapaTurmaScreen.kt (mesmo
    //    layout: CLASSE | IDADE DOS ALUNOS EM ANOS | TOTAL). ────────────
    let y = doc.y;
    const alturaLinha = 20;
    const labelW = 0.14 * larguraUtil;
    const totalW = 0.12 * larguraUtil; // por coluna H / M / HM do bloco TOTAL

    const garantirEspaco = (altura: number) => {
      if (y + altura > doc.page.height - doc.page.margins.bottom) {
        doc.addPage();
        y = doc.page.margins.top;
      }
    };

    const celula = (
      texto: string,
      cx: number,
      cy: number,
      w: number,
      opcoes: { negrito?: boolean; fundo?: string; alinhamento?: "left" | "center" } = {}
    ) => {
      if (opcoes.fundo) {
        doc.rect(cx, cy, w, alturaLinha).fillAndStroke(opcoes.fundo, PDF_PRETO);
      } else {
        doc.rect(cx, cy, w, alturaLinha).strokeColor(PDF_PRETO).lineWidth(0.5).stroke();
      }
      doc
        .font(opcoes.negrito ? "Helvetica-Bold" : "Helvetica")
        .fontSize(8)
        .fillColor(PDF_PRETO)
        .text(texto, cx + 3, cy + 6, { width: w - 6, align: opcoes.alinhamento ?? "center" });
    };

    if (dados.linhasPorTurma.length === 0) {
      doc
        .font("Helvetica")
        .fontSize(9)
        .fillColor(PDF_CINZA_ESCURO)
        .text("Nenhuma turma com alunos cadastrados nesta escola.", doc.page.margins.left, y + 8);
      y += alturaLinha;
    }

    dados.linhasPorTurma.forEach((turma) => {
      const idades = Object.keys(turma.idadesGenero)
        .map(Number)
        .sort((a, b) => a - b);

      garantirEspaco(alturaLinha * 4 + 24);

      // Título da turma (Classe - Nome)
      doc
        .font("Helvetica-Bold")
        .fontSize(11)
        .fillColor(PDF_PRETO)
        .text(`${turma.classe} - ${turma.turmaNome}`, doc.page.margins.left, y);
      y += 18;

      if (idades.length === 0) {
        doc
          .font("Helvetica")
          .fontSize(9)
          .fillColor(PDF_CINZA_ESCURO)
          .text("Sem dados de idade para esta turma.", doc.page.margins.left, y);
        y += alturaLinha + 10;
        return;
      }

      // Larguras: cada idade ocupa 2 colunas (H, M); mais 3 colunas de TOTAL (H, M, HM)
      const larguraDisponivel = larguraUtil - labelW - totalW * 3;
      const colIdadeW = larguraDisponivel / (idades.length * 2);
      const x = doc.page.margins.left;

      garantirEspaco(alturaLinha * 3);

      // Linha 1: CLASSE | IDADE DOS ALUNOS EM ANOS | TOTAL
      celula("CLASSE", x, y, labelW, { negrito: true, fundo: PDF_FUNDO_CINZA });
      celula("IDADE DOS ALUNOS EM ANOS", x + labelW, y, colIdadeW * idades.length * 2, {
        negrito: true,
        fundo: PDF_FUNDO_CINZA,
      });
      celula("TOTAL", x + labelW + colIdadeW * idades.length * 2, y, totalW * 3, {
        negrito: true,
        fundo: PDF_FUNDO_CINZA,
      });
      y += alturaLinha;

      // Linha 2: rótulo de cada idade (colspan 2) | H | M | HM
      let cx = x + labelW;
      idades.forEach((idade) => {
        const rotulo = idade <= 9 ? `0${idade} anos` : `${idade} anos`;
        celula(rotulo, cx, y, colIdadeW * 2, { negrito: true, fundo: PDF_FUNDO_CINZA });
        cx += colIdadeW * 2;
      });
      celula("H", cx, y, totalW, { negrito: true, fundo: PDF_FUNDO_CINZA });
      celula("M", cx + totalW, y, totalW, { negrito: true, fundo: PDF_FUNDO_CINZA });
      celula("HM", cx + totalW * 2, y, totalW, { negrito: true, fundo: PDF_FUNDO_CINZA });
      y += alturaLinha;

      // Linha 3: vazio | H M por idade | totais gerais
      garantirEspaco(alturaLinha * 2);
      let somaH = 0;
      let somaM = 0;
      cx = x;
      celula("ALUNOS", cx, y, labelW, { negrito: true });
      cx += labelW;
      idades.forEach((idade) => {
        const par = turma.idadesGenero[String(idade)] ?? { h: 0, m: 0 };
        somaH += par.h;
        somaM += par.m;
        celula(String(par.h), cx, y, colIdadeW);
        cx += colIdadeW;
        celula(String(par.m), cx, y, colIdadeW);
        cx += colIdadeW;
      });
      celula(String(somaH), cx, y, totalW, { negrito: true });
      celula(String(somaM), cx + totalW, y, totalW, { negrito: true });
      celula(String(somaH + somaM), cx + totalW * 2, y, totalW, { negrito: true });
      y += alturaLinha;

      y += 14; // espaço antes da próxima turma
    });

    // ── Rodapé ────────────────────────────────────────────────────────
    garantirEspaco(40);
    y += 10;
    doc
      .moveTo(doc.page.margins.left, y)
      .lineTo(doc.page.margins.left + larguraUtil, y)
      .lineWidth(0.5)
      .strokeColor(PDF_PRETO)
      .stroke();
    doc
      .font("Helvetica")
      .fontSize(7)
      .fillColor(PDF_CINZA_ESCURO)
      .text("Pautaa  •  Documento gerado automaticamente", doc.page.margins.left, y + 6, {
        width: larguraUtil,
        align: "center",
      });

    doc.end();
  });
}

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

async function gerarExcelEstatistico(dados: DadosEstatistico): Promise<string> {
  const wb = new ExcelJS.Workbook();
  wb.creator = "Pautaa";
  wb.created = new Date(dados.geradoEm);

  const ws = wb.addWorksheet("Estatístico de Alunos", {
    pageSetup: { paperSize: 9 /* A4 */, orientation: "landscape", fitToPage: true, fitToWidth: 1 },
  });

  // ── larguras das colunas ──────────────────────────────────────────────
  ws.columns = [
    { key: "turma", width: 28 },
    { key: "classe", width: 12 },
    { key: "homens", width: 10 },
    { key: "mulheres", width: 12 },
    { key: "total", width: 10 },
  ];

  const NCOLS = 5;
  const dataFormatada = new Date(dados.geradoEm).toLocaleString("pt-PT", {
    dateStyle: "long",
    timeStyle: "short",
  });

  // ── Cabeçalho — mesmo padrão enxuto do PDF: Título / Escola / Data.
  //    Sem bloco institucional. ────────────────────────────────────────
  const addTitulo = (texto: string, tamanho: number, negrito = false) => {
    const row = ws.addRow([texto]);
    ws.mergeCells(row.number, 1, row.number, NCOLS);
    const cell = row.getCell(1);
    cell.font = { name: "Arial", size: tamanho, bold: negrito, color: { argb: "FF000000" } };
    cell.alignment = { horizontal: "left", vertical: "middle" };
    cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: "FFFFFFFF" } };
    row.height = tamanho + 8;
  };

  addTitulo("Mapa Estatístico da Escola", 14, true);
  addTitulo(dados.escolaNome, 11);
  addTitulo(`Gerado em ${dataFormatada}`, 8);

  ws.addRow([]); // espaço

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
    const row = ws.addRow([l.turmaNome, l.classe, l.totalHomens, l.totalMulheres, l.totalAlunos]);
    row.height = 16;

    row.eachCell({ includeEmpty: true }, (cell, colIdx) => {
      cell.font = { name: "Arial", size: 9, color: { argb: "FF000000" } };
      cell.fill = { type: "pattern", pattern: "solid", fgColor: { argb: "FFFFFFFF" } };
      cell.border = BORDAS_CELULA;

      if (colIdx === 5) {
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
  const rodapeRow = ws.addRow(["Pautaa • Documento gerado automaticamente"]);
  ws.mergeCells(rodapeRow.number, 1, rodapeRow.number, NCOLS);
  const rodapeCell = rodapeRow.getCell(1);
  rodapeCell.font = { name: "Arial", size: 7, italic: true, color: { argb: "FF666666" } };
  rodapeCell.alignment = { horizontal: "right" };

  // ── Serializar para base64 ────────────────────────────────────────────
  const buffer = await wb.xlsx.writeBuffer();
  return Buffer.from(buffer).toString("base64");
}


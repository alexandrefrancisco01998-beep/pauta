import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as ExcelJS from "exceljs";
import {
  Document,
  Packer,
  Paragraph,
  TextRun,
  Table,
  TableRow,
  TableCell,
  AlignmentType,
  PageOrientation,
  WidthType,
  ShadingType,
  VerticalAlign,
} from "docx";
import {
  AlunoPayload,
  CadernetaPayload,
  toNum,
  fmt,
  calcMACS,
  calcMT,
  calcMF,
  applyStyle,
  DOCX_BORDER,
} from "./_shared";

// ================================================================
// GERAR EXCEL
// ================================================================
async function gerarExcel(alunos: AlunoPayload[], disciplina: string, turma: string): Promise<Buffer> {
  const wb = new ExcelJS.Workbook();
  wb.creator = "Pautaa";
  const ws = wb.addWorksheet("Caderneta", {
    pageSetup: { paperSize: 9, orientation: "landscape", fitToPage: true, fitToWidth: 1, fitToHeight: 0 },
  });

  // ── Larguras das colunas ──────────────────────────────────────
  ws.getColumn(1).width  = 5;   // Nº
  ws.getColumn(2).width  = 28;  // Nome
  for (let c = 3; c <= 20; c++) ws.getColumn(c).width = 7;
  ws.getColumn(21).width = 8;   // MF

  // ── Estilos base ─────────────────────────────────────────────
  const styleDark = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FF2C3E50" } },
    font:      { bold: true, color: { argb: "FFFFFFFF" }, size: 10, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const, wrapText: true },
    border: {
      top:    { style: "thin" as const },
      bottom: { style: "thin" as const },
      left:   { style: "thin" as const },
      right:  { style: "thin" as const },
    },
  };
  const styleBlue = {
    ...styleDark,
    fill: { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FF2980B9" } },
  };
  const styleCalc = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FFD5E8F0" } },
    font:      { bold: true, size: 9, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const },
    border: styleDark.border,
  };
  const styleNormal = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FFFFFFFF" } },
    font:      { size: 9, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const },
    border: styleDark.border,
  };
  const styleMF = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FFE8F8E8" } },
    font:      { bold: true, size: 10, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const },
    border: styleDark.border,
  };

  // ── Título ────────────────────────────────────────────────────
  ws.mergeCells("A1:U1");
  const tituloCell = ws.getCell("A1");
  tituloCell.value = `CADERNETA DE NOTAS — ${disciplina.toUpperCase()} | Turma: ${turma}`;
  tituloCell.style = {
    fill:      { type: "pattern", pattern: "solid", fgColor: { argb: "FF1A252F" } },
    font:      { bold: true, color: { argb: "FFFFFFFF" }, size: 12, name: "Calibri" },
    alignment: { horizontal: "center", vertical: "middle" },
  };
  ws.getRow(1).height = 28;

  // ── Linha 2 — Trimestres (merge) ─────────────────────────────
  ws.mergeCells("A2:A3"); applyStyle(ws, "A2", styleDark); ws.getCell("A2").value = "Nº";
  ws.mergeCells("B2:B3"); applyStyle(ws, "B2", styleDark); ws.getCell("B2").value = "Aluno";

  ws.mergeCells("C2:H2"); applyStyle(ws, "C2", styleBlue); ws.getCell("C2").value = "1º Trimestre";
  ws.mergeCells("I2:N2"); applyStyle(ws, "I2", styleBlue); ws.getCell("I2").value = "2º Trimestre";
  ws.mergeCells("O2:T2"); applyStyle(ws, "O2", styleBlue); ws.getCell("O2").value = "3º Trimestre";

  ws.mergeCells("U2:U3"); applyStyle(ws, "U2", styleDark); ws.getCell("U2").value = "MF";

  ws.getRow(2).height = 22;

  // ── Linha 3 — Sub-colunas ─────────────────────────────────────
  const subCols = ["1ºACS","2ºACS","3ºACS","MACS","AT","MT"];
  const colLetras = ["C","D","E","F","G","H","I","J","K","L","M","N","O","P","Q","R","S","T"];
  colLetras.forEach((col, i) => {
    applyStyle(ws, `${col}3`, styleBlue);
    ws.getCell(`${col}3`).value = subCols[i % 6];
  });
  ws.getRow(3).height = 20;

  // ── Dados ──────────────────────────────────────────────────────
  alunos.forEach((aluno, idx) => {
    const row = idx + 4;
    const r   = `${row}`;
    const isEven = idx % 2 === 0;
    const bgRow = isEven ? "FFF0F4F8" : "FFFFFFFF";

    const styleRow = {
      ...styleNormal,
      fill: { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: bgRow } },
    };

    ws.getRow(row).height = 18;

    // Nº e Nome
    ws.getCell(`A${r}`).value = idx + 1;
    ws.getCell(`A${r}`).style = styleRow;

    ws.getCell(`B${r}`).value = aluno.nome;
    ws.getCell(`B${r}`).style = {
      ...styleRow,
      alignment: { horizontal: "left", vertical: "middle" },
      font: { size: 9, name: "Calibri" },
    };

    // Índices das notas: 0-17 conforme NotaActivity
    // ACS: 0,1,2 / MACS:3 / AT:4 / MT:5  (T1)
    //      6,7,8 / MACS:9 / AT:10/ MT:11 (T2)
    //     12,13,14/MACS:15/ AT:16/ MT:17 (T3)

    const colMap: Record<number, string> = {
      0:"C", 1:"D", 2:"E",  4:"G",  // T1 ACS + AT (MACS:F, MT:H = fórmula)
      6:"I", 7:"J", 8:"K", 10:"M",  // T2
     12:"O",13:"P",14:"Q", 16:"S",  // T3
    };

    Object.entries(colMap).forEach(([idx2, col]) => {
      const val = toNum(aluno.notas[parseInt(idx2)]);
      ws.getCell(`${col}${r}`).value = val;
      ws.getCell(`${col}${r}`).style = styleRow;
    });

    // MACS com fórmula real
    ws.getCell(`F${r}`).value = { formula: `=IFERROR(ROUND(AVERAGE(C${r},D${r},E${r}),1),"")` };
    ws.getCell(`F${r}`).style = styleCalc;

    ws.getCell(`L${r}`).value = { formula: `=IFERROR(ROUND(AVERAGE(I${r},J${r},K${r}),1),"")` };
    ws.getCell(`L${r}`).style = styleCalc;

    ws.getCell(`R${r}`).value = { formula: `=IFERROR(ROUND(AVERAGE(O${r},P${r},Q${r}),1),"")` };
    ws.getCell(`R${r}`).style = styleCalc;

    // MT = ROUND((MACS*2 + AT) / 3, 0)
    ws.getCell(`H${r}`).value = { formula: `=IFERROR(ROUND((F${r}*2+G${r})/3,0),"")` };
    ws.getCell(`H${r}`).style = styleCalc;

    ws.getCell(`N${r}`).value = { formula: `=IFERROR(ROUND((L${r}*2+M${r})/3,0),"")` };
    ws.getCell(`N${r}`).style = styleCalc;

    ws.getCell(`T${r}`).value = { formula: `=IFERROR(ROUND((R${r}*2+S${r})/3,0),"")` };
    ws.getCell(`T${r}`).style = styleCalc;

    // MF = ROUND(AVERAGE das MT não vazias)
    ws.getCell(`U${r}`).value = {
      formula: `=IFERROR(ROUND(AVERAGEIF(H${r}:H${r},"<>"&"",H${r}:H${r})+`
        + `AVERAGEIF(N${r}:N${r},"<>"&"",N${r}:N${r})+`
        + `AVERAGEIF(T${r}:T${r},"<>"&"",T${r}:T${r}))/`
        + `((IF(H${r}<>"",1,0)+IF(N${r}<>"",1,0)+IF(T${r}<>"",1,0)),0),"")`,
    };
    // Fórmula simplificada e correcta para MF
    ws.getCell(`U${r}`).value = {
      formula: `=IFERROR(ROUND(AVERAGE(IF(H${r}<>"",H${r}),IF(N${r}<>"",N${r}),IF(T${r}<>"",T${r})),0),"")`,
    };
    ws.getCell(`U${r}`).style = {
      ...styleMF,
      font: {
        ...styleMF.font,
        color: { argb: "FF006400" }, // verde escuro — será sobreposto se quiser condicional
      },
    };
  });

  // ── Freeze panes ─────────────────────────────────────────────
  ws.views = [{ state: "frozen", xSplit: 2, ySplit: 3, activeCell: "C4" }];

  const buffer = await wb.xlsx.writeBuffer();
  return Buffer.from(buffer);
}

// ================================================================
// GERAR WORD
// ================================================================
async function gerarWord(alunos: AlunoPayload[], disciplina: string, turma: string): Promise<Buffer> {
  const border = DOCX_BORDER;

  const cellOpts = (
    text: string,
    opts: {
      bold?: boolean;
      color?: string;
      bg?: string;
      width: number;
      columnSpan?: number;
      rowSpan?: number;
      size?: number;
    }
  ): TableCell => {
    return new TableCell({
      columnSpan: opts.columnSpan,
      rowSpan:    opts.rowSpan,
      width:      { size: opts.width, type: WidthType.DXA },
      shading:    opts.bg ? { fill: opts.bg, type: ShadingType.CLEAR } : undefined,
      borders:    border,
      margins:    { top: 40, bottom: 40, left: 60, right: 60 },
      verticalAlign: VerticalAlign.CENTER,
      children: [
        new Paragraph({
          alignment: AlignmentType.CENTER,
          children: [
            new TextRun({
              text,
              bold:  opts.bold ?? false,
              color: opts.color ?? "000000",
              size:  opts.size ?? 14,
              font:  "Calibri",
            }),
          ],
        }),
      ],
    });
  };

  const W_NUM   = 400;
  const W_NOME  = 2200;
  const W_COL   = 600;
  const W_MF    = 700;
  const W_TRI   = W_COL * 6;
  const W_TOTAL = W_NUM + W_NOME + W_TRI * 3 + W_MF;

  // Linha 1 do cabeçalho — agrupamento de trimestres
  const headerRow1 = new TableRow({
    tableHeader: true,
    height:      { value: 400, rule: "exact" },
    children: [
      cellOpts("Nº",          { bold: true, color: "FFFFFF", bg: "2C3E50", width: W_NUM,  rowSpan: 2 }),
      cellOpts("Aluno",       { bold: true, color: "FFFFFF", bg: "2C3E50", width: W_NOME, rowSpan: 2 }),
      cellOpts("1º Trimestre",{ bold: true, color: "FFFFFF", bg: "2980B9", width: W_TRI,  columnSpan: 6 }),
      cellOpts("2º Trimestre",{ bold: true, color: "FFFFFF", bg: "2980B9", width: W_TRI,  columnSpan: 6 }),
      cellOpts("3º Trimestre",{ bold: true, color: "FFFFFF", bg: "2980B9", width: W_TRI,  columnSpan: 6 }),
      cellOpts("MF",          { bold: true, color: "FFFFFF", bg: "2C3E50", width: W_MF,   rowSpan: 2 }),
    ],
  });

  const subCols = ["1ºACS","2ºACS","3ºACS","MACS","AT","MT"];
  const headerRow2 = new TableRow({
    tableHeader: true,
    height:      { value: 380, rule: "exact" },
    children: [
      ...Array(3).fill(null).flatMap(() =>
        subCols.map(c =>
          cellOpts(c, { bold: true, color: "FFFFFF", bg: "3498DB", width: W_COL, size: 13 })
        )
      ),
    ],
  });

  const dataRows = alunos.map((aluno, idx) => {
    const isEven = idx % 2 === 0;
    const bg     = isEven ? "F0F4F8" : "FFFFFF";

    const notas = aluno.notas;
    // Calcular valores para o Word (sem fórmulas — valores calculados)
    const acs1t1 = toNum(notas[0]);  const acs2t1 = toNum(notas[1]);  const acs3t1 = toNum(notas[2]);
    const att1   = toNum(notas[4]);
    const acs1t2 = toNum(notas[6]);  const acs2t2 = toNum(notas[7]);  const acs3t2 = toNum(notas[8]);
    const att2   = toNum(notas[10]);
    const acs1t3 = toNum(notas[12]); const acs2t3 = toNum(notas[13]); const acs3t3 = toNum(notas[14]);
    const att3   = toNum(notas[16]);

    const macs1 = calcMACS(acs1t1, acs2t1, acs3t1);
    const mt1   = calcMT(macs1, att1);
    const macs2 = calcMACS(acs1t2, acs2t2, acs3t2);
    const mt2   = calcMT(macs2, att2);
    const macs3 = calcMACS(acs1t3, acs2t3, acs3t3);
    const mt3   = calcMT(macs3, att3);
    const mf    = calcMF(mt1, mt2, mt3);

    const mfColor = mf !== null && mf < 10 ? "CC0000" : "006400";

    const cell = (val: string | null, calc = false) =>
      cellOpts(val ?? "", {
        bg:    calc ? "D5E8F0" : bg,
        bold:  calc,
        width: W_COL,
        size:  13,
      });

    return new TableRow({
      height: { value: 350, rule: "exact" },
      children: [
        cellOpts(`${idx + 1}`,  { bg, width: W_NUM,  size: 13 }),
        // Nome — alinhado à esquerda
        new TableCell({
          width:   { size: W_NOME, type: WidthType.DXA },
          shading: { fill: bg, type: ShadingType.CLEAR },
          borders: border,
          margins: { top: 40, bottom: 40, left: 80, right: 40 },
          verticalAlign: VerticalAlign.CENTER,
          children: [new Paragraph({
            alignment: AlignmentType.LEFT,
            children: [new TextRun({ text: aluno.nome, size: 14, font: "Calibri" })],
          })],
        }),
        // T1
        cell(fmt(acs1t1)), cell(fmt(acs2t1)), cell(fmt(acs3t1)),
        cell(fmt(macs1), true), cell(fmt(att1)), cell(fmt(mt1), true),
        // T2
        cell(fmt(acs1t2)), cell(fmt(acs2t2)), cell(fmt(acs3t2)),
        cell(fmt(macs2), true), cell(fmt(att2)), cell(fmt(mt2), true),
        // T3
        cell(fmt(acs1t3)), cell(fmt(acs2t3)), cell(fmt(acs3t3)),
        cell(fmt(macs3), true), cell(fmt(att3)), cell(fmt(mt3), true),
        // MF
        new TableCell({
          width:   { size: W_MF, type: WidthType.DXA },
          shading: { fill: "E8F8E8", type: ShadingType.CLEAR },
          borders: border,
          margins: { top: 40, bottom: 40, left: 60, right: 60 },
          verticalAlign: VerticalAlign.CENTER,
          children: [new Paragraph({
            alignment: AlignmentType.CENTER,
            children: [new TextRun({
              text:  fmt(mf),
              bold:  true,
              color: mfColor,
              size:  16,
              font:  "Calibri",
            })],
          })],
        }),
      ],
    });
  });

  const doc = new Document({
    sections: [{
      properties: {
        page: {
          size: {
            width:       15840,
            height:      12240,
            orientation: PageOrientation.LANDSCAPE,
          },
          margin: { top: 720, bottom: 720, left: 720, right: 720 },
        },
      },
      children: [
        // Título
        new Paragraph({
          alignment: AlignmentType.CENTER,
          spacing: { before: 0, after: 200 },
          children: [
            new TextRun({
              text:  `CADERNETA DE NOTAS — ${disciplina.toUpperCase()}`,
              bold:  true,
              size:  28,
              color: "1A252F",
              font:  "Calibri",
            }),
          ],
        }),
        new Paragraph({
          alignment: AlignmentType.CENTER,
          spacing: { before: 0, after: 300 },
          children: [
            new TextRun({
              text:  `Turma: ${turma}`,
              size:  22,
              color: "555555",
              font:  "Calibri",
            }),
          ],
        }),
        new Table({
          width:        { size: W_TOTAL, type: WidthType.DXA },
          columnWidths: [
            W_NUM, W_NOME,
            W_COL, W_COL, W_COL, W_COL, W_COL, W_COL,
            W_COL, W_COL, W_COL, W_COL, W_COL, W_COL,
            W_COL, W_COL, W_COL, W_COL, W_COL, W_COL,
            W_MF,
          ],
          rows: [headerRow1, headerRow2, ...dataRows],
        }),
      ],
    }],
  });

  return Packer.toBuffer(doc);
}

// ================================================================
// CLOUD FUNCTION — onCall v2
// ================================================================
export const gerarCaderneta = onCall(
  { memory: "512MiB", timeoutSeconds: 120 },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Autenticação necessária.");
    }

    const { alunos, disciplina, turma, formato } = request.data as CadernetaPayload;

    if (!alunos || !disciplina || !formato) {
      throw new HttpsError("invalid-argument", "Dados incompletos.");
    }

    try {
      let buffer: Buffer;
      let filename: string;
      const nome = disciplina.replace(/[^a-zA-Z0-9]/g, "_");

      if (formato === "xlsx") {
        buffer   = await gerarExcel(alunos, disciplina, turma);
        filename = `Caderneta_${nome}.xlsx`;
      } else if (formato === "docx") {
        buffer   = await gerarWord(alunos, disciplina, turma);
        filename = `Caderneta_${nome}.docx`;
      } else {
        throw new HttpsError("invalid-argument", "Formato inválido. Use 'xlsx' ou 'docx'.");
      }

      return {
        base64:   buffer.toString("base64"),
        filename: filename,
      };
    } catch (e: any) {
      console.error("gerarCaderneta error", e);
      throw new HttpsError("internal", `Erro ao gerar ficheiro: ${e.message}`);
    }
  }
);

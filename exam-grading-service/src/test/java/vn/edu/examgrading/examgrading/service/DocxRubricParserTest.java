package vn.edu.examgrading.examgrading.service;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDecimalNumber;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTVMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import vn.edu.examgrading.examgrading.service.DocxRubricParser.Cell;
import vn.edu.examgrading.examgrading.service.DocxRubricParser.NotDocxException;
import vn.edu.examgrading.examgrading.service.DocxRubricParser.Parsed;
import vn.edu.examgrading.examgrading.service.DocxRubricParser.Suggestion;
import vn.edu.examgrading.examgrading.service.DocxRubricParser.UnsupportedTableException;

class DocxRubricParserTest {

    /** Builds a minimal DOCX containing one table with the given cell texts. */
    private static byte[] buildDocx(String[][] rows) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFTable table = doc.createTable(rows.length, rows[0].length);
            // createTable already fills cells; clear and refill texts.
            int r = 0;
            for (XWPFTableRow row : table.getRows()) {
                int c = 0;
                for (XWPFTableCell cell : row.getTableCells()) {
                    cell.setText(rows[r][c]);
                    c++;
                }
                r++;
            }
            doc.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void parse_simpleTable_returnsCellsAndSuggestions() throws Exception {
        byte[] docx = buildDocx(new String[][]{
            {"Câu 1: Nêu khái niệm — 10 điểm", "Đúng", "Sai"},
            {"Câu 2: Trình bày — 8 điểm", "Đạt", "Không đạt"},
        });
        Parsed parsed = DocxRubricParser.parse(new ByteArrayInputStream(docx));

        assertEquals(2, parsed.rows().size());
        assertEquals(3, parsed.rows().get(0).cells().size());
        assertEquals("Câu 1: Nêu khái niệm — 10 điểm", parsed.rows().get(0).cells().get(0).text());
        assertEquals(1, parsed.rows().get(0).cells().get(0).rowspan());
        assertEquals(1, parsed.rows().get(0).cells().get(0).colspan());

        List<Suggestion> suggestions = parsed.suggestions();
        assertEquals(2, suggestions.size());
        assertEquals(1, suggestions.get(0).questionOrder());
        assertEquals(0, new BigDecimal("10").compareTo(suggestions.get(0).maxScore()));
        assertEquals(2, suggestions.get(1).questionOrder());
        assertEquals(0, new BigDecimal("8").compareTo(suggestions.get(1).maxScore()));
    }

    @Test
    void parse_verticalMerge_producesRowspan() throws Exception {
        byte[] docx;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFTable table = doc.createTable(3, 2);
            setText(table, 0, 0, "Tiêu chí chung");
            setText(table, 0, 1, "Câu 1 — 10 điểm");
            setText(table, 1, 0, "");
            setText(table, 1, 1, "Ghi chú");
            setText(table, 2, 0, "");
            setText(table, 2, 1, "Kết luận");
            // merge cell (0,0) down across rows 0-2
            markVMerge(table.getRow(0).getCell(0), STMerge.INT_RESTART);
            markVMerge(table.getRow(1).getCell(0), STMerge.INT_CONTINUE);
            markVMerge(table.getRow(2).getCell(0), STMerge.INT_CONTINUE);
            doc.write(out);
            docx = out.toByteArray();
        }

        Parsed parsed = DocxRubricParser.parse(new ByteArrayInputStream(docx));

        assertEquals(3, parsed.rows().size());
        // Row 0: merged cell emitted once with rowspan=3; rows 1-2 have only the right cell.
        assertEquals(2, parsed.rows().get(0).cells().size());
        Cell merged = parsed.rows().get(0).cells().get(0);
        assertEquals("Tiêu chí chung", merged.text());
        assertEquals(3, merged.rowspan());
        assertEquals(1, merged.colspan());
        assertEquals(1, parsed.rows().get(1).cells().size());
        assertEquals("Ghi chú", parsed.rows().get(1).cells().get(0).text());
        assertEquals(1, parsed.rows().get(2).cells().size());
        assertEquals("Kết luận", parsed.rows().get(2).cells().get(0).text());
    }

    @Test
    void parse_horizontalMerge_setsColspan() throws Exception {
        byte[] docx;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFTable table = doc.createTable(1, 2);
            setText(table, 0, 0, "Tiêu chí");
            // Real horizontal merge: covered columns have no tc at all.
            table.getRow(0).removeCell(1);
            markGridSpan(table.getRow(0).getCell(0), 2);
            doc.write(out);
            docx = out.toByteArray();
        }

        Parsed parsed = DocxRubricParser.parse(new ByteArrayInputStream(docx));
        assertEquals(1, parsed.rows().get(0).cells().size());
        assertEquals(2, parsed.rows().get(0).cells().get(0).colspan());
    }

    @Test
    void parse_nestedTable_throwsUnsupported() throws Exception {
        byte[] docx;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFTable table = doc.createTable(1, 1);
            XWPFTableCell cell = table.getRow(0).getCell(0);
            cell.setText("outer");
            // nested table inside the cell, injected at the XML level
            org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl nested =
                cell.getCTTc().addNewTbl();
            nested.set(doc.createTable(1, 1).getCTTbl());
            doc.write(out);
            docx = out.toByteArray();
        }
        assertThrows(UnsupportedTableException.class,
            () -> DocxRubricParser.parse(new ByteArrayInputStream(docx)));
    }

    @Test
    void parse_orphanVMergeContinue_throwsUnsupported() throws Exception {
        byte[] docx;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFTable table = doc.createTable(1, 2);
            setText(table, 0, 0, "a");
            setText(table, 0, 1, "b");
            markVMerge(table.getRow(0).getCell(0), STMerge.INT_CONTINUE); // continue without restart
            doc.write(out);
            docx = out.toByteArray();
        }
        assertThrows(UnsupportedTableException.class,
            () -> DocxRubricParser.parse(new ByteArrayInputStream(docx)));
    }

    @Test
    void parse_nonDocxBytes_throwsNotDocx() {
        assertThrows(NotDocxException.class,
            () -> DocxRubricParser.parse(new ByteArrayInputStream("not a docx".getBytes())));
    }

    @Test
    void parse_docxWithoutTable_throwsUnsupported() throws Exception {
        byte[] docx;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.createParagraph().createRun().setText("no table here");
            doc.write(out);
            docx = out.toByteArray();
        }
        assertThrows(UnsupportedTableException.class,
            () -> DocxRubricParser.parse(new ByteArrayInputStream(docx)));
    }

    private static void setText(XWPFTable table, int row, int col, String text) {
        table.getRow(row).getCell(col).setText(text);
    }

    private static void markVMerge(XWPFTableCell cell, int mergeKind) {
        CTTcPr tcPr = cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
        CTVMerge vMerge = tcPr.isSetVMerge() ? tcPr.getVMerge() : tcPr.addNewVMerge();
        vMerge.setVal(STMerge.Enum.forInt(mergeKind));
    }

    private static void markGridSpan(XWPFTableCell cell, int span) {
        CTTcPr tcPr = cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
        CTDecimalNumber gridSpan = tcPr.isSetGridSpan() ? tcPr.getGridSpan() : tcPr.addNewGridSpan();
        gridSpan.setVal(java.math.BigInteger.valueOf(span));
    }
}

package vn.edu.examgrading.examgrading.service;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;

/**
 * FR-004: parses the first table of a DOCX rubric into the {@code DOCX_TABLE}
 * contract ({@code rows[].cells[]{text,rowspan,colspan}}) plus heuristic
 * {@code scoreSuggestions}. Nested tables and abnormal merges are rejected —
 * the import must mirror the source grid 1-1 (BR-002/BR-003).
 */
public final class DocxRubricParser {
    private DocxRubricParser() { }

    /** 415 UNSUPPORTED_MEDIA_TYPE — the upload is not a readable DOCX. */
    public static final class NotDocxException extends IOException {
        public NotDocxException(String message, Throwable cause) { super(message, cause); }
    }
    /** 422 UNSUPPORTED_DOCX_TABLE — nested table or abnormal cell merge. */
    public static final class UnsupportedTableException extends IOException {
        public UnsupportedTableException(String message) { super(message); }
    }

    public record Cell(String text, int rowspan, int colspan) { }
    public record Row(List<Cell> cells) { }
    public record Suggestion(int questionOrder, BigDecimal maxScore, String sourceText) { }
    public record Parsed(List<Row> rows, List<Suggestion> suggestions) { }

    private enum VMerge { NONE, START, CONTINUE }

    private record RawCell(String text, int colspan, VMerge vmerge) { }
    private record Placed(int row, int col, RawCell cell) { }
    /** Mutable merge state; converted to a fixed rowspan when the merge closes. */
    private static final class OpenMerge {
        final int startCol; final int startRow; final int colspan; int lastRow;
        OpenMerge(int startCol, int startRow, int colspan) {
            this.startCol = startCol; this.startRow = startRow; this.colspan = colspan; this.lastRow = startRow;
        }
    }

    private static final Pattern QUESTION_ORDER = Pattern.compile(
        "(?i)(?:câu\\s*\\.?\\s*|c\\s*\\.\\s*|bài\\s*\\.?\\s*)(\\d{1,3})");
    private static final Pattern MAX_SCORE = Pattern.compile(
        "(?i)(\\d{1,2}(?:[.,]\\d+)?)\\s*(?:điểm|đ\\b|pts?\\b|points?\\b)");

    public static Parsed parse(InputStream input) throws IOException {
        List<XWPFTable> tables;
        try (XWPFDocument document = new XWPFDocument(input)) {
            tables = document.getTables();
        } catch (Exception e) {
            throw new NotDocxException("File không phải DOCX hợp lệ", e);
        }
        if (tables.isEmpty()) throw new UnsupportedTableException("DOCX không chứa bảng chấm");
        XWPFTable table = tables.get(0);

        List<List<Placed>> placements = new ArrayList<>();
        int gridCols = gridColumns(table);
        int rowIndex = 0;
        for (XWPFTableRow row : table.getRows()) {
            List<Placed> placed = new ArrayList<>();
            int col = 0;
            for (XWPFTableCell cell : row.getTableCells()) {
                if (hasNestedTable(cell)) throw new UnsupportedTableException("Ô bảng chứa bảng lồng nhau");
                int colspan = gridSpan(cell);
                VMerge vmerge = verticalMerge(cell);
                placed.add(new Placed(rowIndex, col, new RawCell(cellText(cell), colspan, vmerge)));
                col += colspan;
            }
            if (gridCols <= 0) gridCols = col;
            placements.add(placed);
            rowIndex++;
        }
        if (gridCols <= 0 || placements.isEmpty()) throw new UnsupportedTableException("Bảng chấm rỗng");
        for (List<Placed> placed : placements) {
            for (Placed p : placed) {
                if (p.col() < 0 || p.col() + p.cell().colspan() > gridCols) {
                    throw new UnsupportedTableException("Ô gộp vượt quá số cột của bảng");
                }
            }
        }

        List<Row> outRows = resolveMerges(placements, placements.size());
        return new Parsed(outRows, scoreSuggestions(outRows));
    }

    /** Emits one output row per source row; vertically merged cells collapse into rowspan. */
    private static List<Row> resolveMerges(List<List<Placed>> placements, int rowCount)
            throws UnsupportedTableException {
        // outCells[r][k] mutable holder so rowspan can be patched when the merge closes.
        List<List<Cell[]>> out = new ArrayList<>();
        for (int r = 0; r < rowCount; r++) out.add(new ArrayList<>());
        Map<Integer, OpenMerge> active = new LinkedHashMap<>();
        Map<OpenMerge, Cell[]> mergeCell = new LinkedHashMap<>();

        for (int r = 0; r < rowCount; r++) {
            for (Placed p : placements.get(r)) {
                RawCell cell = p.cell();
                switch (cell.vmerge()) {
                    case CONTINUE -> {
                        OpenMerge merge = active.get(p.col());
                        if (merge == null || merge.colspan != cell.colspan() || merge.lastRow != r - 1) {
                            throw new UnsupportedTableException("Ô gộp dọc không khớp ô bắt đầu");
                        }
                        merge.lastRow = r;
                    }
                    case START -> {
                        closeOverlapping(active, mergeCell, p.col(), cell.colspan());
                        Cell[] holder = new Cell[]{ new Cell(cell.text(), 1, cell.colspan()) };
                        out.get(r).add(holder);
                        OpenMerge merge = new OpenMerge(p.col(), r, cell.colspan());
                        active.put(p.col(), merge);
                        mergeCell.put(merge, holder);
                    }
                    case NONE -> {
                        closeOverlapping(active, mergeCell, p.col(), cell.colspan());
                        out.get(r).add(new Cell[]{ new Cell(cell.text(), 1, cell.colspan()) });
                    }
                }
            }
        }
        for (Integer col : new ArrayList<>(active.keySet())) closeMerge(active, mergeCell, col);

        List<Row> rows = new ArrayList<>();
        for (List<Cell[]> row : out) {
            List<Cell> cells = new ArrayList<>();
            for (Cell[] holder : row) cells.add(holder[0]);
            rows.add(new Row(cells));
        }
        return rows;
    }

    /** Closes every open merge whose column range intersects [col, col+colspan). */
    private static void closeOverlapping(Map<Integer, OpenMerge> active, Map<OpenMerge, Cell[]> mergeCell,
                                  int col, int colspan) {
        for (OpenMerge merge : new ArrayList<>(active.values())) {
            if (merge.startCol < col + colspan && col < merge.startCol + merge.colspan) {
                closeMerge(active, mergeCell, merge.startCol);
            }
        }
    }

    private static void closeMerge(Map<Integer, OpenMerge> active, Map<OpenMerge, Cell[]> mergeCell, int col) {
        OpenMerge merge = active.remove(col);
        if (merge == null) return;
        int rowspan = merge.lastRow - merge.startRow + 1;
        if (rowspan > 1) {
            Cell[] holder = mergeCell.remove(merge);
            holder[0] = new Cell(holder[0].text(), rowspan, holder[0].colspan());
        } else {
            mergeCell.remove(merge);
        }
    }

    private static int gridColumns(XWPFTable table) {
        var grid = table.getCTTbl().getTblGrid();
        return grid == null ? 0 : grid.getGridColList().size();
    }

    private static int gridSpan(XWPFTableCell cell) {
        CTTcPr pr = cell.getCTTc().getTcPr();
        if (pr == null || !pr.isSetGridSpan()) return 1;
        int span = pr.getGridSpan().getVal().intValue();
        return span > 0 ? span : 1;
    }

    private static VMerge verticalMerge(XWPFTableCell cell) {
        CTTcPr pr = cell.getCTTc().getTcPr();
        if (pr == null || !pr.isSetVMerge()) return VMerge.NONE;
        var val = pr.getVMerge().getVal();
        // vMerge without a val attribute means "continue" in OOXML.
        return val != null && val.intValue() == STMerge.INT_RESTART ? VMerge.START : VMerge.CONTINUE;
    }

    private static boolean hasNestedTable(XWPFTableCell cell) {
        if (!cell.getCTTc().getTblList().isEmpty()) return true;
        for (IBodyElement element : cell.getBodyElements()) {
            if (element instanceof XWPFTable) return true;
        }
        return false;
    }

    private static String cellText(XWPFTableCell cell) {
        List<String> parts = new ArrayList<>();
        for (XWPFParagraph paragraph : cell.getParagraphs()) {
            String text = paragraph.getText() == null ? "" : paragraph.getText().trim();
            if (!text.isEmpty()) parts.add(text);
        }
        return String.join(" ", parts);
    }

    /** Heuristic prefill only — suggestions never auto-activate anything (spec §6.4). */
    private static List<Suggestion> scoreSuggestions(List<Row> rows) {
        Map<Integer, Suggestion> byOrder = new LinkedHashMap<>();
        for (Row row : rows) {
            StringBuilder line = new StringBuilder();
            for (Cell cell : row.cells()) {
                if (!cell.text().isBlank()) {
                    if (line.length() > 0) line.append(' ');
                    line.append(cell.text());
                }
            }
            String text = line.toString();
            Matcher question = QUESTION_ORDER.matcher(text);
            if (!question.find()) continue;
            int order = Integer.parseInt(question.group(1));
            if (byOrder.containsKey(order)) continue;
            Matcher score = MAX_SCORE.matcher(text);
            if (!score.find()) continue;
            byOrder.put(order, new Suggestion(order,
                new BigDecimal(score.group(1).replace(',', '.')), text.length() > 500 ? text.substring(0, 500) : text));
        }
        return new ArrayList<>(byOrder.values());
    }
}

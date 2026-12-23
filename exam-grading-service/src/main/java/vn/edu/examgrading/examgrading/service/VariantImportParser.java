package vn.edu.examgrading.examgrading.service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/** Strict parser for structure.xlsx.  It deliberately returns all row errors
 * so the office can fix a folder in one pass. */
final class VariantImportParser {
    private static final List<String> HEADERS = List.of("exam_variant", "question", "child_question", "score");
    private VariantImportParser() { }

    static Parsed parse(InputStream input) {
        List<String> errors = new ArrayList<>();
        Map<String, List<Item>> byVariant = new LinkedHashMap<>();
        try (Workbook workbook = WorkbookFactory.create(input)) {
            if (workbook.getNumberOfSheets() != 1) return new Parsed(byVariant, List.of("structure.xlsx phải có đúng một sheet"));
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null) return new Parsed(byVariant, List.of("Thiếu hàng tiêu đề"));
            DataFormatter format = new DataFormatter(Locale.ROOT);
            for (int col = 0; col < HEADERS.size(); col++) {
                String actual = text(header.getCell(col), format);
                if (!HEADERS.get(col).equals(actual)) errors.add("Cột " + (col + 1) + " phải là " + HEADERS.get(col));
            }
            if (!errors.isEmpty()) return new Parsed(byVariant, errors);
            Map<String, Set<String>> seen = new LinkedHashMap<>();
            for (int index = sheet.getFirstRowNum() + 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index); if (row == null || blank(row, format)) continue;
                int line = index + 1;
                String variant = text(row.getCell(0), format);
                String questionText = text(row.getCell(1), format);
                String child = text(row.getCell(2), format).toLowerCase(Locale.ROOT);
                String scoreText = text(row.getCell(3), format);
                Integer question = positiveInt(questionText);
                BigDecimal score = decimal(scoreText);
                if (variant.isBlank()) errors.add("Dòng " + line + ": exam_variant là bắt buộc");
                if (question == null) errors.add("Dòng " + line + ": question phải là số nguyên dương");
                if (!child.isBlank() && !child.matches("[a-zA-Z0-9_-]+")) errors.add("Dòng " + line + ": child_question không hợp lệ");
                if (score == null || score.signum() < 0) errors.add("Dòng " + line + ": score phải là số không âm");
                if (variant.isBlank() || question == null || score == null || score.signum() < 0) continue;
                String key = question + "|" + child;
                if (!seen.computeIfAbsent(variant, ignored -> new java.util.HashSet<>()).add(key)) errors.add("Dòng " + line + ": trùng câu " + questionText + child);
                else byVariant.computeIfAbsent(variant, ignored -> new ArrayList<>()).add(new Item(question, child, score));
            }
        } catch (Exception exception) { errors.add("Không thể đọc structure.xlsx: " + exception.getMessage()); }
        if (byVariant.isEmpty() && errors.isEmpty()) errors.add("structure.xlsx không có dữ liệu");
        return new Parsed(byVariant, errors);
    }
    private static boolean blank(Row row, DataFormatter f) { for (int i=0;i<4;i++) if (!text(row.getCell(i), f).isBlank()) return false; return true; }
    private static String text(Cell cell, DataFormatter f) { return cell == null ? "" : f.formatCellValue(cell).trim(); }
    private static Integer positiveInt(String value) { try { int n=Integer.parseInt(value); return n > 0 ? n : null; } catch (Exception ignored) { return null; } }
    private static BigDecimal decimal(String value) { try { return value.isBlank() ? null : new BigDecimal(value); } catch (Exception ignored) { return null; } }
    record Item(int question, String child, BigDecimal score) { }
    record Parsed(Map<String, List<Item>> variants, List<String> errors) { }
}

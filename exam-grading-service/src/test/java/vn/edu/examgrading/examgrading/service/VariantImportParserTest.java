package vn.edu.examgrading.examgrading.service;

import static org.assertj.core.api.Assertions.assertThat;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class VariantImportParserTest {
    @Test void acceptsChildOnlyQuestionSoTheImporterCanCreateItsParent() throws Exception {
        byte[] workbook;
        try (XSSFWorkbook x = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var s=x.createSheet(); var h=s.createRow(0); String[] headers={"exam_variant","question","child_question","score"};
            for(int i=0;i<headers.length;i++) h.createCell(i).setCellValue(headers[i]);
            String[][] rows={{"100","1","","4"},{"100","2","","6"},{"100","2","a","3"},{"100","2","b","4"},{"101","1","a","3"}};
            for(int r=0;r<rows.length;r++){var row=s.createRow(r+1);for(int c=0;c<4;c++)row.createCell(c).setCellValue(rows[r][c]);}
            x.write(out); workbook=out.toByteArray();
        }
        var parsed=VariantImportParser.parse(new ByteArrayInputStream(workbook));
        assertThat(parsed.variants().get("100")).hasSize(4);
        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.variants().get("101")).hasSize(1);
    }
}

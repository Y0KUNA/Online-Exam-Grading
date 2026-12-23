package vn.edu.examgrading.submission.anonymize;

import java.io.File;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.api.Test;

/** Scratch: render demo-data/submission/v1.pdf and ../v1an.pdf page 0 like PageMasker does. */
class V1RenderScratchTest {

    @Test
    void render() throws Exception {
        for (String name : new String[]{"v1", "v1an"}) {
            String rel = "v1".equals(name) ? "../demo-data/submission/v1.pdf" : "../" + name + ".pdf";
            byte[] pdf = Files.readAllBytes(new File(rel).toPath());
            try (PDDocument doc = PDDocument.load(new java.io.ByteArrayInputStream(pdf))) {
                PDFRenderer r = new PDFRenderer(doc);
                for (int i = 0; i < doc.getNumberOfPages(); i++) {
                    var img = r.renderImageWithDPI(i, 100, ImageType.RGB);
                    ImageIO.write(img, "png", new File("C:/Users/ADMIN/AppData/Local/Temp/" + name + "_p" + i + ".png"));
                    System.out.println(name + " page " + i + " -> " + img.getWidth() + "x" + img.getHeight());
                }
            }
        }
    }
}

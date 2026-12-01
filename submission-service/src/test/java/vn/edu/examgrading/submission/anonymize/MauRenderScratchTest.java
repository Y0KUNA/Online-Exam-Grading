package vn.edu.examgrading.submission.anonymize;

import java.io.File;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.api.Test;

/** Scratch: render ../mau-giay-thi-i.pdf pages exactly like PageMasker does. */
class MauRenderScratchTest {

    @Test
    void render() throws Exception {
        byte[] pdf = Files.readAllBytes(new File("../mau-giay-thi-i.pdf").toPath());
        try (PDDocument doc = PDDocument.load(new java.io.ByteArrayInputStream(pdf))) {
            PDFRenderer r = new PDFRenderer(doc);
            for (int i = 0; i < doc.getNumberOfPages(); i++) {
                var img = r.renderImageWithDPI(i, 100, ImageType.RGB);
                ImageIO.write(img, "png", new File("C:/Users/ADMIN/AppData/Local/Temp/pdfbox_p" + i + ".png"));
                System.out.println("page " + i + " -> " + img.getWidth() + "x" + img.getHeight());
            }
        }
    }
}

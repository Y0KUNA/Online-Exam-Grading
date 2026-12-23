package vn.edu.examgrading.submission.anonymize;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.CropRegion;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.CutRegion;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.MaskRegions;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.RedactionRegion;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.Region;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression check on the real scanned template {@code ../mau-giay-thi-i.pdf}
 * (A3 landscape, 2 sides). Under the crop/cut model a template JSON without
 * cut regions is rejected with CUT_REGION_MISSING; the edge layout below is
 * the supported shape.
 */
class MauGiacThiProbeTest {

    private static final Path PDF = Path.of("../mau-giay-thi-i.pdf");

    private final PageMasker masker = new PageMasker(72, 50, 40_000_000L, 14400, 60);

    @Test
    void dbTemplateRegions_withoutCutRegion_rejected() {
        byte[] pdf;
        try {
            pdf = Files.readAllBytes(PDF);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        Region mask = new Region(0.05, 0.03, 0.90, 0.12);
        Region print = new Region(0.14, 0.06, 0.72, 0.06);
        MaskRegions dbTemplate = new MaskRegions(mask, print, "Helvetica-Bold", 12.0, "CENTER",
            1, 1, List.<CropRegion>of(), List.<CutRegion>of(), List.<RedactionRegion>of());

        PageMasker.MaskException ex = assertThrows(PageMasker.MaskException.class,
            () -> masker.anonymize(pdf, dbTemplate, "THÍ SINH"));
        assertEquals("CUT_REGION_MISSING", ex.getTechnicalCode());
    }

    @Test
    void edgeLayout_withMaskAndPrint_anonymizeRealPdf() throws Exception {
        byte[] pdf = Files.readAllBytes(PDF);
        Region mask = new Region(0.05, 0.03, 0.90, 0.12);
        Region print = new Region(0.14, 0.06, 0.72, 0.06);
        // A3-landscape double-page scan split into two A4 halves per side.
        MaskRegions edgeLayout = new MaskRegions(mask, print, "Helvetica-Bold", 12.0, "CENTER",
            1, 2,
            List.of(
                new CropRegion(1, 1, new Region(0.0, 0.0, 0.5, 1.0)),
                new CropRegion(1, 2, new Region(0.5, 0.0, 0.5, 1.0)),
                new CropRegion(2, 3, new Region(0.0, 0.0, 0.5, 1.0)),
                new CropRegion(2, 4, new Region(0.5, 0.0, 0.5, 1.0))),
            List.of(new CutRegion(1, new Region(0.495, 0.0, 0.01, 1.0))),
            List.<RedactionRegion>of());

        byte[] out = masker.anonymize(pdf, edgeLayout, "THÍ SINH");
        assertTrue(out.length > 0);
        try (PDDocument doc = PDDocument.load(new java.io.ByteArrayInputStream(out))) {
            assertEquals(4, doc.getNumberOfPages());
        }
    }
}

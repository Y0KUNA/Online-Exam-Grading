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
 * (A3 landscape, 2 sides) using the regions stored in {@code paper_template}
 * "Mau giay thi I": mask is a top strip, print sits inside it, and the JSON
 * declares no crops/cuts — anonymization must still succeed via §7
 * whiten + pseudonym, not fail with MASK_NOT_EDGE.
 */
class MauGiacThiProbeTest {

    private static final Path PDF = Path.of("../mau-giay-thi-i.pdf");

    private final PageMasker masker = new PageMasker(72, 50, 40_000_000L, 14400, 60);

    @Test
    void dbTemplateRegions_anonymizeRealPdf() throws Exception {
        byte[] pdf = Files.readAllBytes(PDF);
        // Regions parsed from paper_template.mask in submission_db ("Mau giay thi I").
        Region mask = new Region(0.05, 0.03, 0.90, 0.12);
        Region print = new Region(0.14, 0.06, 0.72, 0.06);
        MaskRegions dbTemplate = new MaskRegions(mask, print, "Helvetica-Bold", 12.0, "CENTER",
            1, 1, List.<CropRegion>of(), List.<CutRegion>of(), List.<RedactionRegion>of());

        byte[] out = masker.anonymize(pdf, dbTemplate, "THÍ SINH");
        assertTrue(out.length > 0);
        try (PDDocument doc = PDDocument.load(new java.io.ByteArrayInputStream(out))) {
            assertEquals(2, doc.getNumberOfPages());
        }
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

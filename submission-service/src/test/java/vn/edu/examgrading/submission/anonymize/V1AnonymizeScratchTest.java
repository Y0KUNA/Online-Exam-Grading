package vn.edu.examgrading.submission.anonymize;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.CutRegion;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.MaskRegions;
import vn.edu.examgrading.submission.repository.PaperTemplateRepository.Region;

/** Scratch: anonymize demo-data/submission/v1.pdf with the real DB template and write ../v1an.pdf. */
class V1AnonymizeScratchTest {

    @Test
    void anonymizeV1() throws Exception {
        byte[] pdf = Files.readAllBytes(Path.of("../demo-data/submission/v1.pdf"));
        PageMasker masker = new PageMasker(200, 100, 40_000_000L, 14400, 120);

        Region mask = new Region(0.82, 0.0, 0.18, 1.0);
        Region print = new Region(0.84, 0.05, 0.15, 0.06);
        // New crop/cut model: mask is the full-height right strip and doubles
        // as the cut region on template page 1.
        MaskRegions regions = new MaskRegions(mask, print, "Helvetica-Bold", 12.0, "CENTER",
            1, 2, List.of(), List.of(new CutRegion(1, mask)), List.of());

        byte[] out = masker.anonymize(pdf, regions, "PHÁCH 001");
        Files.write(Path.of("../v1an.pdf"), out);
        try (PDDocument doc = PDDocument.load(new java.io.ByteArrayInputStream(out))) {
            System.out.println("V1AN pages=" + doc.getNumberOfPages() + " bytes=" + out.length);
        }
    }
}

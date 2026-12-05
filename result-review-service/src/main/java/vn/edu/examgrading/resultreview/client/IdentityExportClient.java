package vn.edu.examgrading.resultreview.client;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Candidate identities are requested only while an Office export is produced. */
public interface IdentityExportClient {
    List<Map<String, Object>> candidatesForExport(UUID examId);
}

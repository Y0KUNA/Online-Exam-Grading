package vn.edu.examgrading.resultreview.client;

import java.util.Map;
import java.util.UUID;

/** Anonymous confirmed-score projection owned by Exam & Grading. */
public interface ExamGradingClient {
    Map<String, Object> exam(UUID examId);
    Map<String, Object> snapshot(UUID submissionId);
    Map<String, Object> councilContext(UUID submissionId);
}

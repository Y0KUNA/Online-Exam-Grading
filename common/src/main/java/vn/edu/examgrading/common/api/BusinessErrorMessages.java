package vn.edu.examgrading.common.api;

import java.util.Map;

/** User-facing Vietnamese messages for stable business error codes. */
public final class BusinessErrorMessages {
    private static final Map<String, String> MESSAGES = Map.ofEntries(
        Map.entry("SCORE_OUT_OF_RANGE", "Điểm của câu hỏi phải nằm trong khoảng từ 0 đến điểm tối đa."),
        Map.entry("MISSING_REQUIRED_SCORE", "Cần nhập điểm cho tất cả các câu hỏi trước khi hoàn thành lượt chấm."),
        Map.entry("CRITERIA_SUM_MISMATCH", "Tổng điểm các tiêu chí phải bằng điểm của câu hỏi."),
        Map.entry("ATTEMPT_NOT_EDITABLE", "Lượt chấm này đã hoàn thành hoặc không còn được phép chỉnh sửa."),
        Map.entry("ASSIGNMENT_NOT_FOUND", "Không tìm thấy phân công chấm."),
        Map.entry("EXAM_NOT_ACTIVE", "Kỳ thi chưa được kích hoạt hoặc đã kết thúc."),
        Map.entry("GRADER_COUNT_MISMATCH", "Số giám khảo được chọn không phù hợp với cấu hình kỳ thi."),
        Map.entry("GRADER_NOT_REGISTERED", "Giám khảo chưa được đăng ký cho kỳ thi này."),
        Map.entry("INVALID_ASSIGNMENT_MODE", "Hình thức phân công chấm không hợp lệ."),
        Map.entry("REVIEW_ID_REQUIRED", "Cần chọn hồ sơ cần phúc khảo."),
        Map.entry("REVIEW_NOT_AUTHORIZED", "Hồ sơ này chưa được cho phép xử lý theo thao tác đã chọn."),
        Map.entry("REVIEW_SUBMISSION_MISMATCH", "Hồ sơ rà soát không thuộc bài thi đã chọn."),
        Map.entry("CANDIDATE_ALREADY_BOUND", "Thí sinh này đã có bài thi trong kỳ thi."),
        Map.entry("DUPLICATE_CANDIDATE_NUMBER", "Số báo danh đã tồn tại trong kỳ thi."),
        Map.entry("CANDIDATE_EXAM_MISMATCH", "Thí sinh không thuộc kỳ thi đã chọn."),
        Map.entry("CANDIDATE_HAS_SUBMISSION", "Không thể thay đổi thí sinh vì đã có bài thi liên kết."),
        Map.entry("USERNAME_TAKEN", "Tên đăng nhập đã được sử dụng."),
        Map.entry("EMAIL_TAKEN", "Email đã được sử dụng."),
        Map.entry("PSEUDONYM_TAKEN", "Số phách này đã được sử dụng."),
        Map.entry("REVIEW_ALREADY_OPEN", "Bài thi này đang có một hồ sơ cần xử lý."),
        Map.entry("REVIEW_ALREADY_DECIDED", "Hồ sơ này đã được xử lý trước đó."),
        Map.entry("REVIEW_RESOLVED", "Hồ sơ này đã được giải quyết."),
        Map.entry("DECISION_NOT_ALLOWED", "Không thể áp dụng quyết định này cho hồ sơ hiện tại."),
        Map.entry("INSUFFICIENT_GRADING", "Chưa đủ lượt chấm để thực hiện thao tác này."),
        Map.entry("SCORE_DIFFERENCE", "Điểm giữa các giám khảo chênh lệch vượt ngưỡng cho phép."),
        Map.entry("INVALID_STATE", "Thao tác không phù hợp với trạng thái hiện tại của dữ liệu."),
        Map.entry("INVALID_STATUS", "Trạng thái được chọn không hợp lệ."),
        Map.entry("INVALID_CURSOR", "Dữ liệu phân trang không hợp lệ."),
        Map.entry("INVALID_LIMIT", "Số lượng bản ghi yêu cầu không hợp lệ."),
        Map.entry("REASON_REQUIRED", "Vui lòng nhập lý do."),
        Map.entry("CONFIRMATION_REQUIRED", "Vui lòng xác nhận trước khi thực hiện thao tác này."),
        Map.entry("CONFIRM_REQUIRED", "Vui lòng xác nhận trước khi thực hiện thao tác này."),
        Map.entry("TEMPLATE_NOT_FOUND", "Không tìm thấy mẫu giấy thi."),
        Map.entry("TEMPLATE_INACTIVE", "Mẫu giấy thi chưa được kích hoạt."),
        Map.entry("EXAM_TEMPLATE_REQUIRED", "Kỳ thi cần có mẫu giấy thi trước khi tiếp tục."),
        Map.entry("EXAM_NO_ACTIVE_RUBRIC", "Kỳ thi chưa có hướng dẫn chấm đang áp dụng."),
        Map.entry("QUESTION_TREE_LOCKED_AFTER_ASSIGNMENT", "Không thể sửa cấu trúc câu hỏi sau khi đã phân công chấm."),
        Map.entry("UNSUPPORTED_CONTENT_TYPE", "Chỉ hỗ trợ tệp PDF."),
        Map.entry("INVALID_FILE_SIZE", "Kích thước tệp không hợp lệ hoặc vượt quá giới hạn."),
        Map.entry("FILE_TOO_LARGE", "Tệp vượt quá dung lượng cho phép."),
        Map.entry("UPLOAD_EXPIRED", "Phiên tải tệp đã hết hạn. Vui lòng thử lại."),
        Map.entry("UPLOAD_NOT_FOUND", "Không tìm thấy phiên tải tệp."),
        Map.entry("REPLACE_NOT_ALLOWED", "Không thể thay thế bài thi ở trạng thái hiện tại."),
        Map.entry("ATTEMPTS_EXIST", "Không thể thực hiện thao tác vì bài thi đã có lượt chấm hoàn thành."),
        Map.entry("RESULTS_NOT_FINALIZED", "Chưa thể xuất kết quả vì kỳ thi chưa được chốt điểm."),
        Map.entry("UNSUPPORTED_FORMAT", "Định dạng xuất dữ liệu không được hỗ trợ."),
        Map.entry("INVALID_CREDENTIALS", "Tên đăng nhập hoặc mật khẩu không đúng."),
        Map.entry("USER_NOT_FOUND", "Không tìm thấy tài khoản."),
        Map.entry("RESOURCE_FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.")
    );

    private BusinessErrorMessages() { }

    public static String messageFor(String code) {
        if (code == null || code.isBlank()) return "Yêu cầu không thể thực hiện.";
        String exact = MESSAGES.get(code);
        if (exact != null) return exact;
        if (code.endsWith("_NOT_FOUND")) return "Không tìm thấy dữ liệu cần xử lý.";
        if (code.endsWith("_UNAVAILABLE")) return "Dịch vụ cần thiết hiện chưa sẵn sàng. Vui lòng thử lại sau.";
        return "Yêu cầu không thể thực hiện với dữ liệu hoặc trạng thái hiện tại.";
    }

    public static String messageFor(String code, Map<String, Object> details) {
        if ("SCORE_OUT_OF_RANGE".equals(code)) {
            String question = String.valueOf(details.getOrDefault("questionLabel", "Câu hỏi"));
            Object score = details.get("score");
            Object maximum = details.get("maxScore");
            if (score == null) return question + ": chưa nhập điểm.";
            if (score instanceof Number number && number.doubleValue() < 0) {
                return question + ": điểm không được nhỏ hơn 0.";
            }
            return question + ": điểm " + score + " vượt quá điểm tối đa " + maximum + ".";
        }
        return messageFor(code);
    }
}

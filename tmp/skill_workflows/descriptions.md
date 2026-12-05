# Phân công chấm bài

Chức năng phân công chấm bài tạo lượt phân công hàng loạt hoặc phân công chấm phúc khảo, rồi chuyển bài thi sang trạng thái GRADING.

**Lớp thực thể:**

- GradingAssignment lưu mã phân công, mã bài thi, mã giám khảo, mã review, trạng thái và cờ chấm lại. submissionId, graderId và reviewId là tham chiếu logic sang service khác.

GradingAssignment là bản ghi độc lập của mỗi lần giao bài nên không dùng composition với dữ liệu thuộc service khác.

**Lớp điều khiển:** AssignmentController nhận yêu cầu REST. bulk tạo phân công hàng loạt. assignReview tạo phân công chấm phúc khảo.

**Lớp nghiệp vụ:** AssignmentService điều phối bulkAssign và assignReview. bulkAssign kiểm tra cấu hình chấm. assignReview kiểm tra review đã được cho phép chấm lại.

**Lớp tích hợp và truy cập dữ liệu:** AssignmentRepository là lớp rút gọn đại diện cho JdbcAssignmentRepository và truy vấn JDBC. SubmissionClient gọi Submission Service qua REST để chuyển trạng thái. ReviewClient gọi Result Review Service qua REST để kiểm tra quyền chấm lại.

# Báo cáo vấn đề

Chức năng nhận báo cáo của giám khảo hoặc tự động mở review khi điểm chấm chéo chênh lệch vượt ngưỡng. Hệ thống chuyển bài thi sang REVIEW_REQUIRED.

**Lớp thực thể:**

- Review lưu mã review, mã bài thi, mã kỳ thi, loại lý do, nội dung lý do, trạng thái và trạng thái trước đó. submissionId và examId là tham chiếu logic sang service khác.

Review tồn tại độc lập để theo dõi vòng đời xử lý vấn đề; mỗi bài thi chỉ có một review đang mở hoặc đang được phép thực hiện hành động.

**Lớp điều khiển:** InternalReviewController nhận lời gọi nội bộ. graderFlag nhận vấn đề do giám khảo báo cáo. attemptConfirmed nhận thông báo sau khi một lượt chấm được xác nhận.

**Lớp nghiệp vụ:** ReviewWorkflowService có openGraderFlag để mở review GRADER_FLAG. evaluateAfterAttemptConfirmed đọc điểm đã xác nhận, kiểm tra cấu hình chấm chéo và mở review SCORE_DIFFERENCE khi chênh lệch vượt ngưỡng.

**Lớp tích hợp và truy cập dữ liệu:** ReviewRepository là lớp rút gọn đại diện cho truy vấn JDBC đối với review. ExamGradingClient gọi Exam Grading Service qua REST để lấy ảnh chụp điểm ẩn danh. SubmissionReviewClient gọi Submission Service qua REST để chuyển trạng thái bài thi.

# Xử lý bất đồng chuyên môn

Chức năng cho phép Hội đồng xem hồ sơ review ẩn danh, đối chiếu điểm chấm và ra quyết định.

**Lớp thực thể:**

- Review lưu loại lý do, lý do, trạng thái và mã bài thi cần xử lý.
- CouncilDecision lưu mã quyết định, loại quyết định, điểm cuối và lý do.

Review quan hệ composition 1–0..1 với CouncilDecision vì một review có tối đa một quyết định.

**Lớp điều khiển:** ReviewController cung cấp list, detail và decide. Controller nhận yêu cầu REST, chuyển yêu cầu cho ReviewService và trả kết quả.

**Lớp nghiệp vụ:** ReviewService có listOpenReviews, getReviewDetail và decide. Service dựng hồ sơ ẩn danh, kiểm tra trạng thái review, loại quyết định và thang điểm; sau đó lưu CouncilDecision, cập nhật Review và chuyển trạng thái bài thi.

**Lớp tích hợp và truy cập dữ liệu:** ReviewRepository là lớp rút gọn đại diện cho các truy vấn JDBC. ExamGradingClient lấy điểm, câu hỏi, rubric và tệp ẩn danh qua REST. SubmissionReviewClient chuyển bài thi sang COMPLETED khi review được giải quyết mà không cần chấm lại.

# Ghép phách và chốt điểm

Chức năng chốt điểm kiểm tra điều kiện chốt, lấy điểm đã xác nhận, xác định nguồn điểm cuối, lưu kết quả và chuyển bài thi sang FINALIZED. Code hiện chưa lưu danh tính thí sinh trong FinalResult.

**Lớp thực thể:**

- FinalResult lưu mã kết quả, mã bài thi, mã kỳ thi, điểm cuối, nguồn điểm, phiên bản, thời điểm chốt và hạn lưu trữ. submissionId và examId là tham chiếu logic sang service khác.

FinalResult được lưu theo phiên bản; mỗi bài thi chỉ có một kết quả hiện hành.

**Lớp điều khiển:** ReviewController hiện là điểm vào cho finalize. Phương thức này nhận yêu cầu chốt điểm từ Phòng khảo thí.

**Lớp nghiệp vụ:** Code hiện đặt trực tiếp quy tắc chốt điểm trong ReviewController. Controller kiểm tra trạng thái COMPLETED, review đang mở, điểm chấm đã xác nhận và điểm quyết định của Hội đồng.

**Lớp tích hợp và truy cập dữ liệu:** FinalizationRepository là lớp rút gọn đại diện cho truy vấn JDBC đối với review, council_decision và final_result. ExamGradingClient lấy ảnh chụp điểm qua REST. SubmissionReviewClient lấy trạng thái và chuyển bài thi sang FINALIZED qua REST.

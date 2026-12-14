# Kịch bản và biểu đồ tuần tự đã chuẩn hóa

Quy ước: tên phương thức chỉ ghi dạng tenPhuongThuc(), không dùng dấu backtick và không ghi tham số.

## Phân công chấm hàng loạt

1. Phòng khảo thí chọn bài thi và giám khảo.
2. Web Client gọi bulk() của AssignmentController.
3. AssignmentController gọi bulkAssign() của AssignmentService.
4. AssignmentService gọi findGradingConfiguration() của AssignmentRepository.
5. AssignmentRepository truy vấn cơ sở dữ liệu lấy cấu hình chấm.
6. AssignmentRepository trả cấu hình cho AssignmentService.
7. AssignmentService gọi insertBulkAssignment() của AssignmentRepository.
8. AssignmentRepository ghi phân công vào cơ sở dữ liệu.
9. AssignmentRepository gọi GradingAssignment() của GradingAssignment.
10. GradingAssignment thực thi constructor và đặt trạng thái ASSIGNED.
11. GradingAssignment trả đối tượng cho AssignmentRepository.
12. AssignmentRepository trả GradingAssignment cho AssignmentService.
13. AssignmentService gọi changeStatus() của SubmissionClient.
14. SubmissionClient gọi REST tới Submission Service.
15. SubmissionClient trả void cho AssignmentService.
16. AssignmentService trả danh sách phân công cho AssignmentController.
17. AssignmentController trả danh sách phân công cho Web Client.

```plantuml
@startuml
title Bulk Assignment Sequence
actor ExamOffice
boundary WebClient
control AssignmentController
control AssignmentService
database AssignmentRepository
control SubmissionClient
entity GradingAssignment
ExamOffice -> WebClient : 1. Chọn danh sách bài thi và giám khảo
activate WebClient
WebClient -> AssignmentController : 2. bulk()
activate AssignmentController
AssignmentController -> AssignmentService : 3. bulkAssign()
activate AssignmentService
AssignmentService -> AssignmentRepository : 4. findGradingConfiguration()
activate AssignmentRepository
AssignmentRepository -> AssignmentRepository : 5. findGradingConfiguration()
AssignmentRepository --> AssignmentService : 6. String
deactivate AssignmentRepository
AssignmentService -> AssignmentRepository : 7. insertBulkAssignment()
activate AssignmentRepository
AssignmentRepository -> AssignmentRepository : 8. insertBulkAssignment()
AssignmentRepository -> GradingAssignment : 9. GradingAssignment()
activate GradingAssignment
GradingAssignment -> GradingAssignment : 10. GradingAssignment()
GradingAssignment --> AssignmentRepository : 11. GradingAssignment
deactivate GradingAssignment
AssignmentRepository --> AssignmentService : 12. GradingAssignment
deactivate AssignmentRepository
AssignmentService -> SubmissionClient : 13. changeStatus()
activate SubmissionClient
SubmissionClient -> SubmissionClient : 14. changeStatus()
SubmissionClient --> AssignmentService : 15. void
deactivate SubmissionClient
AssignmentService --> AssignmentController : 16. List<GradingAssignment>
deactivate AssignmentService
AssignmentController --> WebClient : 17. List<GradingAssignment>
deactivate AssignmentController
WebClient --> ExamOffice : Hiển thị kết quả phân công
deactivate WebClient
@enduml
```

## Phân công chấm phúc khảo

1. Phòng khảo thí chọn bài thi đã được duyệt chấm lại.
2. Web Client gọi assignReview() của AssignmentController.
3. AssignmentController gọi assignReview() của AssignmentService.
4. AssignmentService gọi requireRegradeAuthorization() của ReviewClient.
5. ReviewClient gọi REST tới Result Review Service.
6. ReviewClient trả void cho AssignmentService.
7. AssignmentService gọi insertReviewAssignment() của AssignmentRepository.
8. AssignmentRepository ghi phân công chấm lại vào cơ sở dữ liệu.
9. AssignmentRepository gọi GradingAssignment() của GradingAssignment.
10. GradingAssignment thực thi constructor và đặt cờ chấm lại.
11. GradingAssignment trả đối tượng cho AssignmentRepository.
12. AssignmentRepository trả GradingAssignment cho AssignmentService.
13. AssignmentService gọi changeStatus() của SubmissionClient.
14. SubmissionClient gọi REST tới Submission Service.
15. SubmissionClient trả void cho AssignmentService.
16. AssignmentService trả phân công cho AssignmentController.
17. AssignmentController trả phân công cho Web Client.

## Giám khảo báo cáo vấn đề

1. Giám khảo gửi lý do báo cáo.
2. Exam Grading Service gọi graderFlag() của InternalReviewController.
3. InternalReviewController gọi openGraderFlag() của ReviewWorkflowService.
4. ReviewWorkflowService gọi findOpen() của ReviewRepository.
5. ReviewRepository truy vấn cơ sở dữ liệu kiểm tra review đang mở.
6. ReviewRepository trả kết quả cho ReviewWorkflowService.
7. ReviewWorkflowService gọi save() của ReviewRepository.
8. ReviewRepository ghi review loại GRADER_FLAG vào cơ sở dữ liệu.
9. ReviewRepository gọi Review() của Review.
10. Review thực thi constructor và đặt trạng thái OPEN.
11. Review trả đối tượng cho ReviewRepository.
12. ReviewRepository trả Review cho ReviewWorkflowService.
13. ReviewWorkflowService gọi changeStatus() của SubmissionReviewClient.
14. SubmissionReviewClient gọi REST tới Submission Service.
15. SubmissionReviewClient trả void cho ReviewWorkflowService.
16. ReviewWorkflowService trả Review cho InternalReviewController.
17. InternalReviewController trả Review cho Exam Grading Service.

## Hệ thống phát hiện chênh lệch điểm vượt ngưỡng

1. Exam Grading Service xác nhận một lượt chấm.
2. Exam Grading Service gọi attemptConfirmed() của InternalReviewController.
3. InternalReviewController gọi evaluateAfterAttemptConfirmed() của ReviewWorkflowService.
4. ReviewWorkflowService gọi snapshot() của ExamGradingClient.
5. ExamGradingClient gọi REST tới Exam Grading Service để lấy điểm đã xác nhận.
6. ExamGradingClient trả dữ liệu điểm cho ReviewWorkflowService.
7. ReviewWorkflowService tính chênh lệch và so sánh với ngưỡng.
8. ReviewWorkflowService gọi findOpen() của ReviewRepository.
9. ReviewRepository truy vấn cơ sở dữ liệu kiểm tra review đang mở.
10. ReviewRepository trả kết quả cho ReviewWorkflowService.
11. ReviewWorkflowService gọi save() của ReviewRepository.
12. ReviewRepository ghi review loại SCORE_DIFFERENCE vào cơ sở dữ liệu.
13. ReviewRepository gọi Review() của Review.
14. Review thực thi constructor và đặt trạng thái OPEN.
15. Review trả đối tượng cho ReviewRepository.
16. ReviewRepository trả Review cho ReviewWorkflowService.
17. ReviewWorkflowService gọi changeStatus() của SubmissionReviewClient.
18. SubmissionReviewClient gọi REST tới Submission Service.
19. SubmissionReviewClient trả void cho ReviewWorkflowService.
20. ReviewWorkflowService trả void cho InternalReviewController.
21. InternalReviewController trả void cho Exam Grading Service.

## Xử lý bất đồng chuyên môn

1. Hội đồng chọn review cần xử lý.
2. Web Client gọi detail() của ReviewController.
3. ReviewController truy vấn hồ sơ review trong cơ sở dữ liệu.
4. ReviewController gọi snapshot() của ExamGradingClient.
5. ExamGradingClient gọi REST tới Exam Grading Service.
6. ExamGradingClient trả điểm ẩn danh cho ReviewController.
7. ReviewController gọi councilContext() của ExamGradingClient.
8. ExamGradingClient gọi REST lấy bài làm ẩn danh, câu hỏi và rubric.
9. ExamGradingClient trả ngữ cảnh chấm cho ReviewController.
10. ReviewController trả hồ sơ cho Web Client.
11. Hội đồng nhập quyết định.
12. Web Client gọi decide() của ReviewController.
13. ReviewController kiểm tra trạng thái, loại quyết định và thang điểm.
14. ReviewController ghi CouncilDecision và cập nhật review trong cơ sở dữ liệu.
15. ReviewController gọi changeStatus() của SubmissionReviewClient.
16. SubmissionReviewClient gọi REST tới Submission Service.
17. SubmissionReviewClient trả void cho ReviewController.
18. ReviewController trả quyết định cho Web Client.

## Ghép phách và chốt điểm

1. Phòng khảo thí chọn chốt điểm.
2. Web Client gọi finalize() của ReviewController.
3. ReviewController gọi submission() của SubmissionReviewClient.
4. SubmissionReviewClient gọi REST tới Submission Service.
5. SubmissionReviewClient trả trạng thái cho ReviewController.
6. ReviewController truy vấn review mở và kết quả hiện có trong cơ sở dữ liệu.
7. ReviewController gọi snapshot() của ExamGradingClient.
8. ExamGradingClient gọi REST tới Exam Grading Service.
9. ExamGradingClient trả điểm đã xác nhận cho ReviewController.
10. ReviewController truy vấn điểm quyết định của Hội đồng.
11. ReviewController tính điểm cuối.
12. ReviewController ghi FinalResult vào cơ sở dữ liệu.
13. ReviewController gọi finalizeSubmission() của SubmissionReviewClient.
14. SubmissionReviewClient gọi REST tới Submission Service.
15. SubmissionReviewClient trả void cho ReviewController.
16. ReviewController trả FinalResult cho Web Client.

# Biểu đồ tuần tự bổ sung

## Phân công chấm phúc khảo

```plantuml
@startuml
title Regrade Assignment Sequence
actor ExamOffice
boundary WebClient
control AssignmentController
control AssignmentService
control ReviewClient
database AssignmentRepository
control SubmissionClient
entity GradingAssignment
ExamOffice -> WebClient : Chọn bài thi cần chấm lại
activate WebClient
WebClient -> AssignmentController : assignReview()
activate AssignmentController
AssignmentController -> AssignmentService : assignReview()
activate AssignmentService
AssignmentService -> ReviewClient : requireRegradeAuthorization()
activate ReviewClient
ReviewClient -> ReviewClient : requireRegradeAuthorization()
ReviewClient --> AssignmentService : void
deactivate ReviewClient
AssignmentService -> AssignmentRepository : insertReviewAssignment()
activate AssignmentRepository
AssignmentRepository -> AssignmentRepository : insertReviewAssignment()
AssignmentRepository -> GradingAssignment : GradingAssignment()
activate GradingAssignment
GradingAssignment -> GradingAssignment : GradingAssignment()
GradingAssignment --> AssignmentRepository : GradingAssignment
deactivate GradingAssignment
AssignmentRepository --> AssignmentService : GradingAssignment
deactivate AssignmentRepository
AssignmentService -> SubmissionClient : changeStatus()
activate SubmissionClient
SubmissionClient -> SubmissionClient : changeStatus()
SubmissionClient --> AssignmentService : void
deactivate SubmissionClient
AssignmentService --> AssignmentController : GradingAssignment
deactivate AssignmentService
AssignmentController --> WebClient : GradingAssignment
deactivate AssignmentController
WebClient --> ExamOffice : Hiển thị phân công chấm lại
deactivate WebClient
@enduml
```

## Giám khảo báo cáo vấn đề

```plantuml
@startuml
title Grader Issue Report Sequence
actor Grader
boundary WebClient
control AssignmentController
control AssignmentService
control ReviewClient
Grader -> WebClient : Nhập lý do và gửi báo cáo
activate WebClient
WebClient -> AssignmentController : reportIssue()
activate AssignmentController
AssignmentController -> AssignmentService : reportIssue()
activate AssignmentService
AssignmentService -> ReviewClient : openGraderFlag()
activate ReviewClient
ReviewClient -> ReviewClient : openGraderFlag()
ReviewClient --> AssignmentService : void
deactivate ReviewClient
AssignmentService --> AssignmentController : void
deactivate AssignmentService
AssignmentController --> WebClient : void
deactivate AssignmentController
WebClient --> Grader : Hiển thị bài thi cần xem xét
deactivate WebClient
@enduml
```

## Hệ thống phát hiện chênh lệch điểm

```plantuml
@startuml
title Score Difference Detection Sequence
actor ExamGradingService
control InternalReviewController
control ReviewWorkflowService
control ExamGradingClient
database ReviewRepository
control SubmissionReviewClient
ExamGradingService -> InternalReviewController : attemptConfirmed()
activate InternalReviewController
InternalReviewController -> ReviewWorkflowService : evaluateAfterAttemptConfirmed()
activate ReviewWorkflowService
ReviewWorkflowService -> ExamGradingClient : snapshot()
activate ExamGradingClient
ExamGradingClient -> ExamGradingClient : snapshot()
ExamGradingClient --> ReviewWorkflowService : String
deactivate ExamGradingClient
ReviewWorkflowService -> ReviewWorkflowService : evaluateAfterAttemptConfirmed()
ReviewWorkflowService -> ReviewRepository : findOpen()
activate ReviewRepository
ReviewRepository -> ReviewRepository : findOpen()
ReviewRepository --> ReviewWorkflowService : Review
deactivate ReviewRepository
ReviewWorkflowService -> ReviewRepository : save()
activate ReviewRepository
ReviewRepository -> ReviewRepository : save()
ReviewRepository --> ReviewWorkflowService : Review
deactivate ReviewRepository
ReviewWorkflowService -> SubmissionReviewClient : changeStatus()
activate SubmissionReviewClient
SubmissionReviewClient -> SubmissionReviewClient : changeStatus()
SubmissionReviewClient --> ReviewWorkflowService : void
deactivate SubmissionReviewClient
ReviewWorkflowService --> InternalReviewController : void
deactivate ReviewWorkflowService
InternalReviewController --> ExamGradingService : void
deactivate InternalReviewController
@enduml
```

## Xử lý bất đồng chuyên môn

```plantuml
@startuml
title Council Decision Sequence
actor Council
boundary WebClient
control ReviewController
control ExamGradingClient
control SubmissionReviewClient
Council -> WebClient : Chọn review cần xử lý
activate WebClient
WebClient -> ReviewController : detail()
activate ReviewController
ReviewController -> ReviewController : detail()
ReviewController -> ExamGradingClient : snapshot()
activate ExamGradingClient
ExamGradingClient -> ExamGradingClient : snapshot()
ExamGradingClient --> ReviewController : String
deactivate ExamGradingClient
ReviewController --> WebClient : Review
deactivate ReviewController
WebClient --> Council : Hiển thị hồ sơ ẩn danh
deactivate WebClient
Council -> WebClient : Nhập quyết định
activate WebClient
WebClient -> ReviewController : decide()
activate ReviewController
ReviewController -> ReviewController : decide()
ReviewController -> SubmissionReviewClient : changeStatus()
activate SubmissionReviewClient
SubmissionReviewClient -> SubmissionReviewClient : changeStatus()
SubmissionReviewClient --> ReviewController : void
deactivate SubmissionReviewClient
ReviewController --> WebClient : CouncilDecision
deactivate ReviewController
WebClient --> Council : Hiển thị quyết định
deactivate WebClient
@enduml
```

## Ghép phách và chốt điểm

```plantuml
@startuml
title Finalization Sequence
actor ExamOffice
boundary WebClient
control ReviewController
control SubmissionReviewClient
control ExamGradingClient
ExamOffice -> WebClient : Chọn chốt điểm
activate WebClient
WebClient -> ReviewController : finalize()
activate ReviewController
ReviewController -> SubmissionReviewClient : submission()
activate SubmissionReviewClient
SubmissionReviewClient -> SubmissionReviewClient : submission()
SubmissionReviewClient --> ReviewController : String
deactivate SubmissionReviewClient
ReviewController -> ReviewController : finalize()
ReviewController -> ExamGradingClient : snapshot()
activate ExamGradingClient
ExamGradingClient -> ExamGradingClient : snapshot()
ExamGradingClient --> ReviewController : String
deactivate ExamGradingClient
ReviewController -> SubmissionReviewClient : finalizeSubmission()
activate SubmissionReviewClient
SubmissionReviewClient -> SubmissionReviewClient : finalizeSubmission()
SubmissionReviewClient --> ReviewController : void
deactivate SubmissionReviewClient
ReviewController --> WebClient : FinalResult
deactivate ReviewController
WebClient --> ExamOffice : Hiển thị kết quả chốt điểm
deactivate WebClient
@enduml
```

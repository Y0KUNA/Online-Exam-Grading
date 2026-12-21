---
type: "query"
date: "2026-12-08T10:42:25.999499+00:00"
question: "hiện tại hệ thống phân công chấm chéo như thế nào"
contributor: "graphify"
outcome: "useful"
source_nodes: ["AssignmentService", "InternalReviewController", "AssignmentModal"]
---

# Q: hiện tại hệ thống phân công chấm chéo như thế nào

## Answer

Expanded from original query via vocab: [assignment, assignments, grader, graders, grading, candidate, submission, roster, schedule]. Hệ thống hiện phân công thủ công theo lô: Hội đồng chọn các bài READY_FOR_GRADING và chọn đúng graderCount giám khảo; dịch vụ tạo một grading_assignment cho từng cặp bài-giám khảo, do đó mọi giám khảo đã chọn đều nhận mọi bài được chọn. Kỳ thi phải ACTIVE; danh sách không trùng; nếu registry theo kỳ thi đã có dữ liệu thì chỉ giám khảo đã đăng ký, active và có role GRADER được dùng. Khi đủ lượt CONFIRMED, Result so mọi cặp điểm với threshold: trong ngưỡng thì COMPLETED, vượt ngưỡng thì REVIEW_REQUIRED với SCORE_DIFFERENCE để Hội đồng chốt điểm. Có pseudonym cho giám khảo, các assignment đánh nhãn GK1..GKn. Không có thuật toán tự chọn hay round-robin phân tải trong triển khai hiện tại.

## Outcome

- Signal: useful

## Source Nodes

- AssignmentService
- InternalReviewController
- AssignmentModal
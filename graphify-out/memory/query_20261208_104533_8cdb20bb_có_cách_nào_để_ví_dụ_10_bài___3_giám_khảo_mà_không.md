---
type: "query"
date: "2026-12-08T10:45:33.990543+00:00"
question: "có cách nào để ví dụ 10 bài >=3 giám khảo mà không tạo N*10 không?"
contributor: "graphify"
outcome: "useful"
source_nodes: ["AssignmentService"]
---

# Q: có cách nào để ví dụ 10 bài >=3 giám khảo mà không tạo N*10 không?

## Answer

Expanded from original query via vocab: [assignment, assignments, grader, graders, grading, submission, submissions, count]. Nếu mỗi trong 10 bài thực sự phải được ba giám khảo độc lập chấm, hệ thống phải lưu hoặc suy ra 30 quan hệ công việc: không thể giảm số lượt chấm logic. Có thể tránh tạo 30 dòng ngay khi phân công bằng mô hình batch/group assignment: lưu 1 batch, 10 submission-batch rows, 3 batch-grader rows và materialize grading_assignment khi giám khảo nhận bài hoặc bắt đầu chấm. Đây chỉ giảm dữ liệu khởi tạo, không giảm bản ghi chấm cuối cùng và làm tăng độ phức tạp concurrency/audit. Nếu mục tiêu thật sự là chỉ 10 assignment thì dùng phân bổ partition/round-robin, mỗi bài chỉ có một người chấm; đây không còn là chấm chéo. Mô hình hiện tại dùng một row grading_assignment cho mỗi cặp submission-grader.

## Outcome

- Signal: useful

## Source Nodes

- AssignmentService
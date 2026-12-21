---
type: "query"
date: "2026-12-09T05:14:43.189355+00:00"
question: "kiểm tra kịch bản upload bài thi xem các ngoại lệ có đúng không, chỉ hiện các thứ trên màn hình người dùng thấy được"
contributor: "graphify"
outcome: "useful"
source_nodes: ["SubmissionUploadServiceImpl", "ValidationWorker", "AnonymizationWorker"]
---

# Q: kiểm tra kịch bản upload bài thi xem các ngoại lệ có đúng không, chỉ hiện các thứ trên màn hình người dùng thấy được

## Answer

Expanded from original query via vocab: [upload, validation, anonymization, ready, failed, review, required, content, max, template, status]. Các ngoại lệ lõi là đúng: kích thước khai báo vượt 50 MiB hoặc content type khác application/pdf bị từ chối ngay khi khởi tạo upload; PDF hỏng chuyển FAILED; PDF đọc được nhưng kích thước lệch mẫu chuyển REVIEW_REQUIRED. Trên UI, các trạng thái được nhìn thấy là Đang tải lên, Đã tải lên · chờ kiểm tra, Đang kiểm tra PDF, Đang ẩn danh, Sẵn sàng chấm, Cần xử lý, Xử lý thất bại. Màn hình cũng hiển thị mã sự cố và cho Thử lại; riêng REVIEW_REQUIRED có Bỏ qua lệch mẫu sau xác nhận. Luồng chính phải ghi nhận xử lý bất đồng bộ thay vì nói tải xong là Sẵn sàng chấm ngay. Nên đánh số ngoại lệ 5.1, 5.2, 5.3.

## Outcome

- Signal: useful

## Source Nodes

- SubmissionUploadServiceImpl
- ValidationWorker
- AnonymizationWorker
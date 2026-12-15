# Tài liệu API

Tài liệu này là điểm bắt đầu để tích hợp với hệ thống số hóa và quản lý chấm bài tự luận. Đặc tả máy-đọc được (OpenAPI 3.0.3) là nguồn chuẩn cho danh sách endpoint, request/response và mã lỗi chi tiết.

## Môi trường cục bộ

- Gateway: `http://localhost:8080`
- Identity service: `http://localhost:8081`
- Submission service: `http://localhost:8082`
- Exam & Grading service: `http://localhost:8083`
- Result & Review service: `http://localhost:8084`

Client bên ngoài chỉ gọi qua Gateway. Các endpoint `/internal/**` chỉ dành cho giao tiếp giữa các service và không được Gateway định tuyến công khai.

## Xác thực và định dạng chung

Ngoại trừ đăng nhập, JWKS và đường dẫn storage đã ký, API yêu cầu header:

```http
Authorization: Bearer <access-token>
Content-Type: application/json
```

Token được lấy qua `POST /api/v1/auth/login`; khóa công khai JWT có tại `GET /.well-known/jwks.json`. ID dùng UUID; thời gian dùng ISO-8601 UTC. Lỗi nghiệp vụ tuân theo dạng:

```json
{
  "code": "BUSINESS_RULE_VIOLATION",
  "message": "Diễn giải lỗi",
  "requestId": "uuid",
  "details": {}
}
```

Các mã phổ biến: `400` dữ liệu không hợp lệ, `401` chưa xác thực, `403` không đủ quyền, `404` không tìm thấy, `409` trạng thái xung đột, `422` vi phạm quy tắc nghiệp vụ và `503` phụ thuộc tạm thời không sẵn sàng.

## Vai trò

| Vai trò | Phạm vi chính |
|---|---|
| `EXAM_OFFICE` | Quản lý kỳ thi, thí sinh, bài nộp, phân công, phúc khảo và chốt kết quả |
| `GRADER` | Xem bài đã được giao, tạo lượt chấm, nhập điểm và báo vấn đề |
| `COUNCIL` | Xem hồ sơ phúc khảo và ra quyết định hội đồng |

## Luồng API quan trọng

1. Đăng nhập bằng `POST /api/v1/auth/login` để nhận JWT.
2. Văn phòng tạo kỳ thi tại `POST /api/v1/exams`, cấu hình câu hỏi/rubric rồi kích hoạt kỳ thi.
3. Tải bài làm theo ba bước: khởi tạo `POST /api/v1/exams/{examId}/submissions`, gửi PDF đến URL storage đã ký, sau đó xác nhận bằng `POST /api/v1/submissions/{submissionId}/complete`.
4. Theo dõi trạng thái qua `GET /api/v1/submissions/{submissionId}` hoặc SSE `GET /api/v1/exams/{examId}/submissions/events`.
5. Phân công chấm, tạo lượt chấm và xác nhận điểm trong nhóm `/api/v1/grading/**`.
6. Xử lý phúc khảo trong `/api/v1/reviews/**`, sau đó chốt điểm tại `POST /api/v1/submissions/{submissionId}/finalize` và xuất kết quả.

Đường dẫn `/storage/**` là proxy cho thao tác upload/download đã ký với MinIO, không phải API nghiệp vụ. Không tự thêm JWT vào request đã ký nếu policy upload/download không yêu cầu.

## OpenAPI contracts

| Phạm vi | Contract | Nội dung |
|---|---|---|
| API công khai tổng hợp | [gateway.yaml](contracts/openapi/gateway.yaml) | Điểm gọi qua Gateway và route storage |
| Danh tính | [identity.yaml](contracts/openapi/identity.yaml) | Đăng nhập, người dùng, thí sinh và liên kết số phách |
| Bài nộp | [submission.yaml](contracts/openapi/submission.yaml) | Upload, trạng thái, file, template và ẩn danh |
| Kỳ thi & chấm | [exam-grading.yaml](contracts/openapi/exam-grading.yaml) | Kỳ thi, rubric, phân công và lượt chấm |
| Kết quả & phúc khảo | [result-review.yaml](contracts/openapi/result-review.yaml) | Review, quyết định, chốt và xuất kết quả |

Có thể mở các tệp YAML bằng Swagger Editor, Postman hoặc Redoc để xem và thử API. Khi contract khác với source code đang chạy, controller của service là hành vi thực tế; hãy cập nhật contract trong cùng thay đổi để giữ chúng đồng bộ.

## Tham khảo

- [Quy ước và hợp đồng API đầy đủ](specification/source/05-api-contracts-ver-final.md)
- [Hướng dẫn OpenAPI contracts](contracts/openapi/README.md)
- [Vận hành hạ tầng cục bộ](operations/local-infrastructure.md)

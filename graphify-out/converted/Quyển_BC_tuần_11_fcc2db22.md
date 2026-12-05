<!-- converted from Quyển_BC_tuần_11.docx -->

BỘ KHOA HỌC VÀ CÔNG NGHỆ
HỌC VIỆN CÔNG NGHỆ BƯU CHÍNH VIỄN THÔNG
----------o0o ----------


ĐỒ ÁN
TỐT NGHIỆP ĐẠI HỌC


ĐỀ TÀI:
HỆ THỐNG SỐ HÓA VÀ QUẢN LÝ
CHẤM BÀI THI TỰ LUẬN TRỰC TUYẾN

| Giảng viên hướng dẫn: | Nguyễn Mạnh Hùng |
| --- | --- |
| Sinh viên thực hiện: | Lê Quang Huy - B22DCCN382 Bùi Xuân Trường - B22DCCN878 |
| Khóa: | 2022 - 2027 |
| Hệ đào tạo: | Đại học chính quy |





Hà Nội, 2026

NHẬN XÉT CỦA GIẢNG VIÊN PHẢN BIỆN ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ...........................................................................................................................................
Điểm: ….. (Bằng chữ ) 					Ngày ….. tháng……năm 20....
Giảng viên phản biện


NHẬN XÉT CỦA GIẢNG VIÊN HƯỚNG DẪN ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ........................................................................................................................................... ...........................................................................................................................................
Điểm: ….. (Bằng chữ ) 					Ngày ….. tháng……năm 20....
Giảng viên hướng dẫn

# LỜI CẢM ƠN

Đầu tiên, em xin được gửi lời cảm ơn đến Ban Giám đốc Học Viện Công Nghệ Bưu chính Viễn thông đã tạo môi trường tốt cho em có thể học tập, tiếp thu được những kiến thức bổ ích trong những năm qua.
Em xin bày tỏ lòng biết ơn của em tới PGS.TS. Nguyễn Mạnh Hùng vì sự hướng dẫn tận tình, chu đáo, tạo điều kiện thuận lợi cho em trong quá trình thực hiện và hoàn thành đồ án tốt nghiệp. Em xin cảm ơn tất cả các thầy các cô, đặc biết là các thầy cô trong khoa Công nghệ thông tin 1 đã tận tình, chỉ dạy những kiến thức để em có thể hoàn thành được đồ án tốt nghiệp cũng như là hành trang để em bước lên con đường sự nghiệp sau này.
Cuối cùng, em xin chúc các thầy cô, gia đình và bạn bè sức khỏe dồi dào, hạnh phúc, thành công trong sự nghiệp. Em xin chân thành cảm ơn!
# MỤC LỤC

LỜI CẢM ƠN	i
MỤC LỤC	ii
DANH MỤC HÌNH ẢNH	vi
DANH MỤC BẢNG BIỂU	viii
DANH MỤC TỪ VIẾT TẮT	ix
MỞ ĐẦU	1
CHƯƠNG I: TỔNG QUAN HỆ THỐNG SỐ HÓA VÀ  QUẢN LÝ CHẤM BÀI THI TỰ LUẬN TRỰC TUYẾN	3
1.1. Giới thiệu tổng quan về chấm thi tự luận và số hóa khảo thí	3
1.2. Khảo sát các sản phẩm và giải pháp tương tự	3
1.2.1. Giải pháp ẩn danh hóa bằng cơ chế vật lý/thủ tục	3
1.2.2. Nền tảng số hóa chấm bài trực tuyến	4
1.2.3. Nghiên cứu học thuật về giảm thiên vị và chấm nhiều người	4
1.2.4. Nhận xét và khoảng trống	5
1.3. Tổng quan về hệ thống và quy trình quản lý hệ thống	5
1.3.1. Mô tả đề tài	5
1.3.2. Quy trình quản lý hệ thống	6
1.4. Cơ sở lý thuyết	7
1.4.1. Ẩn danh hóa và giả danh hóa	7
1.4.2. Rubric chấm điểm	7
1.4.3. Chấm độc lập, chấm chéo và độ nhất quán giữa các giám khảo	7
1.4.4. Kiến trúc microservice	8
1.4.5. Xử lý bất đồng bộ và kiến trúc hướng thông điệp	8
1.4.6. Lưu giữ và tối thiểu hóa dữ liệu	8
1.5. Công nghệ và kỹ thuật sử dụng	8
1.5.1. Java và Spring Boot	10
1.5.2. React, Typescript và Vite	10
1.5.3. PostgreSQL	10
1.5.4. Minio và S3 API	11
1.5.5. RabbitMQ	11
1.5.6. Apache PDFBox và Apache POI	11
1.5.7. Docker và Docker Compose	12
1.5.8. Server-Sent Events	12
1.6. Kết luận chương I	12
CHƯƠNG II: PHÂN TÍCH HỆ THỐNG	13
2.1. Phân tích yêu cầu hệ thống	13
2.1.1. Xác định các tác nhân của hệ thống	13
2.1.2. Xác định và mô tả các ca sử dụng	14
2.2. Biểu đồ Use case	14
2.2.1. Biểu đồ Use case tổng quan	14
2.2.2. Biểu đồ Use case phân rã	15
2.3. Kịch bản	18
2.3.1. Kịch bản cho chức năng Upload bài thi	18
2.3.2. Kịch bản cho chức năng Phân công chấm	19
2.3.3. Kịch bản cho chức năng Chấm bài được giao	20
2.3.4. Kịch bản cho chức năng Báo cáo vấn đề (flag review)	21
2.3.5. Kịch bản cho chức năng Quyết định bất đồng chuyên môn (Hội đồng)	21
2.3.6. Kịch bản cho chức năng Ghép phách & Chốt điểm	22
2.4. Kết luận chương II	23
CHƯƠNG III: THIẾT KẾ HỆ THỐNG	24
3.1. Kiến trúc tổng thể hệ thống	24
3.2. Biểu đồ lớp thực thể	24
3.2.1. Xác định các lớp	24
3.2.2. Biểu đồ lớp thực thể	26
3.3. Mô tả cấu trúc dữ liệu	27
3.3.1. Identity/Pseudonym Service	27
3.3.2. Submission Service	27
3.3.3. Exam & Grading Service	28
3.3.4. Result/Review Service	29
3.4. Thiết kế chi tiết chức năng	30
3.4.1. Thiết kế chi tiết chức năng Upload bài thi	30
3.4.2. Thiết kế chi tiết chức năng Phân công chấm bài	38
3.4.3. Thiết kế chi tiết chức năng Chấm bài	42
3.4.4. Thiết kế chi tiết chức năng Báo cáo vấn đề	49
3.4.5. Thiết kế chi tiết chức năng Quyết định bất đồng chuyên môn	53
3.4.6. Thiết kế chi tiết chức năng Ghép phách	57
3.5. Kết luận chương III	62
CHƯƠNG IV: CÀI ĐẶT HỆ THỐNG	63
4.1. Các yêu cầu về cài đặt hệ thống	63
4.1.1. Yêu cầu phần cứng	63
4.1.2. Yêu cầu phần mềm	63
4.2. Giao diện ứng dụng	63
4.3. Kết luận chương IV	67
KẾT LUẬN	68
TÀI LIỆU THAM KHẢO	70


# DANH MỤC HÌNH ẢNH
Hình 2.1 Biểu đồ Use Case tổng quan	14
Hình 2.2 UC Xử lý bài thi	15
Hình 2.3 UC Phân công chấm bài	16
Hình 2.4 UC Chấm bài	16
Hình 2.5 UC Báo cáo vấn đề	17
Hình 2.6 UC Giải quyết bất đồng chuyên môn	17
Hình 2.7 UC Ghép phách & Chốt điểm	18
Hình 3.1 Kiến trúc tổng thể hệ thống	24
Hình 3.2 Biểu đồ lớp thực thể	26
Hình 3.3 Cơ sở dữ liệu của Identity/Pseudonym Service	27
Hình 3.4 Cơ sở dữ liệu của Submission Service	28
Hình 3.5 Cơ sở dữ liệu Exam & Grading Service	29
Hình 3.6 Cơ sở dữ liệu Result/Review Service	30
Hình 3.7 Biểu đồ lớp chi tiết chức năng Upload bài thi	32
Hình 3.8. Biểu đồ tuần tự chức năng Upload bài thi	37
Hình 3.9 Biểu đồ lớp chi tiết chức năng Phân công chấm bài	39
Hình 3.10 Biểu đồ tuần tự chức năng Phân công chấm hàng loạt	41
Hình 3.11 Biểu đồ tuần tự chức năng Phân công chấm phúc khảo	42
Hình 3.12 Biểu đồ lớp chi tiết chức năng Chấm bài	44
Hình 3.13 Biểu đồ tuần tự chức năng Chấm bài	49
Hình 3.14 Biểu đồ lớp chi tiết chức năng Báo cáo vấn đề	50
Hình 3.15 Biểu đồ tuần tự chức năng Báo cáo vấn đề - Giám khảo báo cáo vấn đề	51
Hình 3.16 Biểu đồ tuần tự chức năng Báo cáo vấn đề - Hệ thống phát hiện vấn đề	53
Hình 3.17 Biểu đồ lớp chi tiết chức năng Quyết định bất đồng chuyên môn	54
Hình 3.18 Biểu đồ tuần tự chức năng Quyết định bất đồng chuyên môn	57
Hình 3.19 Biểu đồ lớp chi tiết chức năng ghép phách	59
Hình 3.20 Biểu đồ tuần tự chức năng Ghép phách	61
Hình 4.1 Giao diện kỳ thi	63
Hình 4.2 Giao diện Tạo kỳ thi mới	64
Hình 4.3 Giao diện phân công chấm bài	64
Hình 4.4 Giao diện màn hình chính của Giám khảo	65
Hình 4.5 Giao diện màn hình bài làm được phân công chấm	65
Hình 4.6 Giao diện chấm bài	66
Hình 4.7 Giao diện Vấn đề	66


# DANH MỤC BẢNG BIỂU
Bảng 1.1 Tổng hợp công nghệ, phương án thay thế và lý do lựa chọn	9
Bảng 2.1 Các tác nhân của hệ thống	13
Bảng 2.2 Các ca sử dụng	14
Bảng 2.3 Kịch bản scenario Upload bài thi	18
Bảng 2.4 Kịch bản scenario Phân công chấm	19
Bảng 2.5 Kịch bản scenario Chấm bài được giao	20
Bảng 2.6 Kịch bản scenario Báo cáo vấn đề	21
Bảng 2.7 Kịch bản scenario Quyết định bất đồng chuyên môn	21
Bảng 2.8 Kịch bản scenario Ghép phách & Chốt điểm	22

# DANH MỤC TỪ VIẾT TẮT
| STT | Từ viết tắt | Từ đầy đủ | Ý nghĩa |
| --- | --- | --- | --- |
| 1 | API | Application Programming Interface | Giao diện lập trình ứng dụng |
| 2 | CSV | Comma-Separated Values | Định dạng dữ liệu dạng bảng, phân tách bằng dấu phẩy |
| 3 | CSPRNG | Cryptographically Secure Pseudo-Random Number Generator | Bộ sinh số giả ngẫu nhiên an toàn về mặt mật mã |
| 4 | DOCX | Office Open XML Document | Định dạng tài liệu Microsoft Word |
| 5 | FR | Functional Requirement | Yêu cầu chức năng |
| 6 | GK | Giám khảo | Ký hiệu dùng để phân biệt các lượt chấm của giám khảo |
| 7 | HMAC | Hash-based Message Authentication Code | Mã xác thực thông điệp dựa trên hàm băm |
| 8 | HTTP | Hypertext Transfer Protocol | Giao thức truyền tải siêu văn bản |
| 9 | JWT | JSON Web Token | Chuẩn token dùng để truyền thông tin xác thực |
| 10 | MVP | Minimum Viable Product | Phiên bản sản phẩm tối thiểu có thể vận hành |
| 11 | PDF | Portable Document Format | Định dạng tài liệu điện tử |
| 12 | REST | Representational State Transfer | Phong cách kiến trúc dùng để xây dựng dịch vụ Web |
| 13 | SSE | Server-Sent Events | Cơ chế máy chủ gửi sự kiện đến trình duyệt qua kết nối HTTP |
| 14 | XLSX | Excel Open XML Spreadsheet | Định dạng bảng tính Microsoft Excel |

# MỞ ĐẦU
Trong hoạt động khảo thí, chấm thi tự luận là một quá trình có yêu cầu cao về tính chính xác, công bằng và bảo mật. Khác với bài thi trắc nghiệm có thể tự động hóa phần lớn quá trình chấm điểm, bài thi tự luận vẫn phụ thuộc vào việc giám khảo đọc, phân tích nội dung bài làm và đánh giá dựa trên đáp án hoặc rubric. Vì vậy, quy trình chấm thi cần bảo đảm nhiều yêu cầu như ẩn danh thí sinh, chấm độc lập, chấm chéo, xử lý các trường hợp chênh lệch điểm, phúc khảo và kiểm soát quyền truy cập vào bài thi.
Sự phát triển của công nghệ số hóa tài liệu và các nền tảng Web tạo điều kiện chuyển một phần hoặc toàn bộ quy trình chấm thi sang môi trường trực tuyến. Một số nền tảng đã áp dụng chấm bài trực tuyến kết hợp với cơ chế ẩn danh và rubric. Tại Việt Nam, một số công đoạn trong quy trình khảo thí cũng đã được hỗ trợ bằng phần mềm, tuy nhiên bài thi tự luận vẫn còn những công đoạn cần xử lý thủ công. Đây là cơ sở để nhóm lựa chọn bài toán xây dựng hệ thống số hóa và quản lý chấm bài thi tự luận trực tuyến.
Đề tài “Hệ thống số hóa và quản lý chấm bài thi tự luận trực tuyến” được xây dựng nhằm số hóa vòng đời xử lý bài thi tự luận từ khi tiếp nhận bản scan đến khi chốt và xuất kết quả. Hệ thống tập trung vào các chức năng chính gồm quản lý kỳ thi và rubric, quản lý thí sinh, tiếp nhận và kiểm tra bài thi PDF, sinh phách và ẩn danh bài thi, phân công chấm, chấm độc lập và chấm chéo, xử lý các trường hợp cần review, ghép phách, chốt kết quả và xuất dữ liệu.
Nội dung báo cáo được tổ chức thành bốn chương chính:
- Chương I trình bày tổng quan về chấm thi tự luận, khảo sát các giải pháp liên quan, giới thiệu đề tài, quy trình quản lý và các công nghệ được sử dụng.
- Chương II tập trung vào phân tích yêu cầu, các ca sử dụng, kịch bản, biểu đồ lớp phân tích, kiến trúc tổng thể, cấu trúc dữ liệu và cơ sở dữ liệu.
- Chương III đi sâu vào quá trình thiết kế biểu đồ lớp chi tiết, kịch bản và biểu đồ tuần tự cho các chức năng cốt lõi của hệ thống.
- Chương IV mô tả môi trường cài đặt hệ thống, quá trình cài đặt hệ thống và trình bày kết quả thực hiện hệ thống.

| TT | Thành viên | Chức năng đảm nhiệm |
| --- | --- | --- |
| 1 | Lê Quang Huy | Phân công chấm bài |
| 2 | Lê Quang Huy | Chấm bài |
| 3 | Lê Quang Huy | Giải quyết bất đồng chuyên môn |
| 4 | Bùi Xuân Trường | Upload bài thi |
| 5 | Bùi Xuân Trường | Báo cáo vấn đề |
| 6 | Bùi Xuân Trường | Ghép phách & Chốt điểm |
Phân công nhiệm vụ

# CHƯƠNG I: TỔNG QUAN HỆ THỐNG SỐ HÓA VÀ 
QUẢN LÝ CHẤM BÀI THI TỰ LUẬN TRỰC TUYẾN
Nội dung chương này trình bày những kiến thức tổng quan về chấm thi tự luận truyền thống và xu hướng số hóa quy trình khảo thí, giới thiệu đề tài nghiên cứu, đồng thời mô tả tổng quan hệ thống và quy trình quản lý của hệ thống được xây dựng trong đồ án. Đây là cơ sở lý thuyết và thực tiễn làm tiền đề cho việc phân tích và thiết kế hệ thống ở các chương tiếp theo.
## 1.1. Giới thiệu tổng quan về chấm thi tự luận và số hóa khảo thí
Chấm thi tự luận là hình thức đánh giá năng lực thí sinh thông qua bài làm viết tay, đòi hỏi giám khảo đọc, phân tích và cho điểm dựa trên đáp án/rubric đã xây dựng. Khác với thi trắc nghiệm có thể chấm tự động, chấm tự luận phụ thuộc hoàn toàn vào đánh giá chuyên môn của con người, do đó luôn tồn tại các yêu cầu nghiệp vụ đặc thù nhằm đảm bảo tính công bằng và khách quan:
Cắt phách (ẩn danh hóa): che thông tin định danh thí sinh trên bài thi trước khi giao cho giám khảo, tránh thiên vị [1].
Chấm độc lập và chấm chéo: một bài thi có thể được từ hai giám khảo trở lên chấm độc lập, sau đó so sánh chênh lệch điểm để đảm bảo tính nhất quán. [2]
Phúc khảo: cơ chế chấm lại khi có khiếu nại hoặc phát hiện bất thường [2].
Bảo mật quy trình: bài thi gốc và thông tin thí sinh phải được bảo vệ nghiêm ngặt trong suốt quá trình xử lý [2].
Trong mô hình truyền thống, các công đoạn trên được thực hiện thủ công: phòng khảo thí cắt phách bằng tay, luân chuyển bài giấy vật lý giữa các phòng chấm, ghi điểm vào phiếu và tổng hợp bằng bảng tính. Cách làm này tồn tại nhiều hạn chế:
Bài thi giấy phải luân chuyển vật lý giữa nhiều bên (phòng khảo thí, giám khảo, hội đồng), tốn thời gian và có rủi ro thất lạc, hư hỏng.
Khó truy vết trạng thái xử lý của từng bài thi tại một thời điểm (bài đã chấm chưa, đang ở khâu nào).
Tổng hợp điểm, đối chiếu chênh lệch giữa các giám khảo và xử lý phúc khảo tốn nhiều công sức thủ công, dễ sai sót.
Việc lưu trữ, bảo mật và quản lý vòng đời dữ liệu (bao lâu thì hủy dữ liệu chi tiết, giữ lại gì lâu dài) không có quy trình tự động hóa.
Sự phát triển của công nghệ số hóa văn bản (scan PDF), các nền tảng web, kiến trúc dịch vụ (microservice), hệ thống hàng đợi thông điệp và lưu trữ đối tượng đã mở ra khả năng số hóa toàn bộ vòng đời chấm thi tự luận: từ tiếp nhận bản scan, cắt phách điện tử, phân công chấm, chấm chéo, phúc khảo, đến chốt điểm và xuất kết quả.
## 1.2. Khảo sát các sản phẩm và giải pháp tương tự
### 1.2.1. Giải pháp ẩn danh hóa bằng cơ chế vật lý/thủ tục
Trước khi có phần mềm, nhiều cơ sở giáo dục đã xây dựng cơ chế ẩn danh thủ tục để giải quyết đúng bài toán tách bạch danh tính khỏi điểm số. Nhiều trường đại học châu Âu như Dublin City University và University of Sheffield sử dụng hệ thống chấm điểm ẩn danh riêng, và các trường hàng đầu Hoa Kỳ như Stanford và Harvard Law School cũng áp dụng cơ chế tương tự, trong đó hệ thống của Harvard Law School gán cho thí sinh một mã số giả danh cho tới khi kết thúc thời gian chấm — tiền thân của khái niệm "phách điện tử". Bên cạnh đó, mô hình "double envelope" từng phổ biến trong đấu thầu công và chấm thi, còn giải pháp thương mại Nemo Scan sử dụng một lớp bìa ẩn danh có bằng sáng chế gồm hai phần: một phần chứa thông tin thí sinh được che, phần còn lại để ghi điểm, sau đó dùng máy quét chuyên dụng đọc lại thông tin để ghép điểm [3]. Điểm chung của nhóm giải pháp này là dựa vào một bên thứ ba đáng tin cậy giữ vai trò ánh xạ.
### 1.2.2. Nền tảng số hóa chấm bài trực tuyến
Gradescope là nền tảng tiêu biểu nhất, khởi nguồn từ công cụ nội bộ Pandagrader tại UC Berkeley năm 2012. Quy trình chấm thi trên Gradescope bắt đầu bằng việc scan và tải bài thi giấy lên hệ thống, sau đó chấm qua giao diện trực tuyến, và mặc định nền tảng ẩn danh tính của thí sinh khỏi giám khảo và ngược lại nhằm giảm thiểu thiên vị. Việc chấm theo rubric thiết kế sẵn giúp tăng tính minh bạch cho thí sinh, đảm bảo nhất quán giữa nhiều giám khảo và cho phép điều chỉnh thang điểm sau này [4]. Các nền tảng thương mại khác như TAO Grader, Synap và BetterExaminations cũng có tính năng ẩn danh: tính năng Blind Marking giúp duy trì tính ẩn danh trong chấm, cho phép giảng viên đánh giá mà không thấy thông tin định danh, kèm quy tắc phân công chấm theo từng câu hỏi cho từng giám khảo cụ thể [5]. TAO Grader còn có cơ chế đối chiếu chất lượng người chấm: cho phép chỉ định người rà soát để xác nhận hoặc phản biện điểm số ban đầu, đảm bảo khách quan khi cần chấm hai vòng độc lập [6].
### 1.2.3. Nghiên cứu học thuật về giảm thiên vị và chấm nhiều người
Nghiên cứu về chấm chéo giữa người học (peer-grading) đề xuất cơ chế PEQA: được thiết kế nhằm loại bỏ thiên vị cá nhân trong chấm điểm, đồng thời chọn lọc trọng số và thưởng người chấm dựa trên độ chính xác [7] — cùng mục tiêu với bài toán chấm chéo trong đồ án, dù cơ chế khác nhau (đồ án dùng ngưỡng chênh lệch cố định thay vì trọng số động). Các nghiên cứu về đánh giá đồng đẳng trong môi trường e-learning cho thấy việc ẩn danh người chấm và người được chấm có thể hạn chế ảnh hưởng của các mối quan hệ cá nhân, đồng thời cải thiện một số khía cạnh của hoạt động đánh giá. Kết quả này là cơ sở tham khảo cho việc áp dụng cơ chế ẩn danh trong hệ thống [8].
Tại Việt Nam, quy trình chấm thi tự luận quy mô quốc gia đã được số hóa một phần qua "Hệ thống quản lý thi" và "Phần mềm hỗ trợ chấm thi" do Bộ Giáo dục và Đào tạo cung cấp. Việc nhập điểm thi phải thực hiện bằng phần mềm hỗ trợ chấm thi trong hệ thống quản lý thi do Bộ Giáo dục và Đào tạo cung cấp, với phân vùng vật lý nghiêm ngặt: những người làm việc trong khu vực làm phách chỉ được hoạt động trong phạm vi được cho phép, đúng chức trách được giao [9] [10]. Phần mềm này chủ yếu số hóa quá trình chấm thi các bài thi trắc nghiệm, bài thi tự luận vẫn phải phụ thuộc vào việc xử lý thủ công  — đây chính là khoảng trống mà đồ án hướng tới lấp đầy.
### 1.2.4. Nhận xét và khoảng trống
Cơ chế ẩn danh hóa (phách điện tử) và chấm nhiều vòng độc lập là yêu cầu đã kiểm chứng rộng rãi cả trong thực tiễn Việt Nam lẫn các nền tảng quốc tế (Gradescope, TAO Grader, Blind Grading Number) — đồ án kế thừa trực tiếp nguyên tắc này.
Các nền tảng quốc tế đã giải quyết tốt bài toán chấm trực tuyến có ẩn danh, nhưng là sản phẩm thương mại đóng, khó tùy biến quy trình phúc khảo/Hội đồng và chính sách lưu trữ theo đặc thù quy chế thi trong nước.
Giải pháp trong nước ở cấp quốc gia mới số hóa quy trình chấm thi trắc nghiệm, chưa triển khai cho bài thi tự luận.
Mục tiêu của đồ án: một hệ thống số hóa toàn trình (từ tiếp nhận bản scan đến chốt điểm và quản lý vòng đời dữ liệu), có ẩn danh hóa tự động, chấm chéo có ngưỡng cấu hình được, quy trình phúc khảo/Hội đồng tường minh, và chính sách lưu trữ dữ liệu tự động.
## 1.3. Tổng quan về hệ thống và quy trình quản lý hệ thống
### 1.3.1. Mô tả đề tài
Xuất phát từ thực tế và hạn chế nêu trên, cùng với những kiến thức đã được học và nghiên cứu trong quá trình học tại trường, nhóm đã lựa chọn đề tài "Xây dựng hệ thống số hóa và quản lý chấm bài thi tự luận trực tuyến".
Mục tiêu của đề tài là xây dựng một hệ thống cho phép:
Số hóa toàn bộ vòng đời xử lý bài thi tự luận viết tay từ bản scan PDF: tiếp nhận, gán thí sinh, cắt phách điện tử, phân công, chấm độc lập/chấm chéo, review, ghép phách, chốt và xuất kết quả.
Bảo vệ tuyệt đối danh tính thí sinh trong suốt quá trình chấm: giám khảo không có bất kỳ đường truy cập nào tới bản scan gốc hay thông tin định danh trước khi hoàn thành lượt chấm.
Cung cấp trạng thái xử lý minh bạch, truy vết được theo thời gian thực, thay cho việc theo dõi thủ công.
Hỗ trợ chấm chéo nhất quán bằng cách so sánh điểm giữa các giám khảo theo ngưỡng chênh lệch đã cấu hình, tự động đưa ra quyết định hoặc chuyển Hội đồng khi có bất đồng chuyên môn.
Tự động hóa chính sách lưu trữ dữ liệu (retention): xóa dữ liệu chi tiết nhạy cảm sau một khoảng thời gian quy định trong khi vẫn giữ lại kết quả cốt lõi lâu dài phục vụ tra cứu.
Hệ thống hướng đến các nhóm chức năng chính sau:
Tiếp nhận, kiểm tra hợp lệ và cắt phách điện tử bài thi PDF.
Phân công chấm, hỗ trợ chấm độc lập và chấm chéo.
Xử lý phúc khảo và các trường hợp bất đồng chuyên môn thông qua Hội đồng chấm thi.
Ghép phách, chốt điểm và xuất kết quả ra Excel/CSV.
Tự động xóa dữ liệu chi tiết theo chính sách lưu trữ sau khi đã chốt điểm.
Với hệ thống này, phòng khảo thí không cần luân chuyển bài giấy vật lý giữa các khâu xử lý; toàn bộ quy trình được theo dõi và thao tác qua giao diện web, giảm thiểu rủi ro thất lạc, sai sót và lộ danh tính thí sinh so với quy trình thủ công truyền thống.
### 1.3.2. Quy trình quản lý hệ thống
Hệ thống hướng đến ba nhóm đối tượng sử dụng chính: Phòng khảo thí (EXAM_OFFICE), Giám khảo (GRADER) và Hội đồng chấm thi (COUNCIL). Trong đó, Phòng khảo thí đóng vai trò trung tâm, chịu trách nhiệm khởi tạo và điều phối toàn bộ vòng đời xử lý của hệ thống.
Quy trình quản lý hệ thống bao gồm các thành phần sau:
Quản lý kỳ thi và rubric: Phòng khảo thí tạo kỳ thi, thiết lập câu hỏi/tiêu chí chấm điểm, xây dựng rubric (thủ công hoặc import từ DOCX) và kích hoạt rubric trước khi cho phép chấm.
Quản lý thí sinh và bài thi: Phòng khảo thí import danh sách thí sinh, upload bản scan PDF bài thi và gán cho thí sinh tương ứng. Hệ thống tự động kiểm tra tính hợp lệ của file (dung lượng, số trang, kích thước khớp mẫu) và thực hiện cắt phách điện tử mà không cần Phòng khảo thí can thiệp thủ công.
Phân công và chấm bài: Phòng khảo thí phân công bài thi (đã ẩn danh) cho giám khảo. Giám khảo truy cập hệ thống, chỉ nhìn thấy bài thi dưới dạng phách số và bản scan đã che thông tin định danh, tiến hành nhập điểm theo rubric và xác nhận lượt chấm.
Chấm chéo và xử lý bất đồng: Với các kỳ thi bật chấm chéo, hệ thống tự động so sánh điểm giữa các giám khảo. Nếu chênh lệch trong ngưỡng cho phép, hệ thống tự tính điểm trung bình; nếu vượt ngưỡng, hồ sơ được chuyển sang trạng thái cần xử lý và Hội đồng chấm thi sẽ đưa ra quyết định cuối cùng kèm lý do.
Phúc khảo: Khi có yêu cầu chấm lại, Phòng khảo thí khởi tạo một lượt chấm mới gắn với bài thi, độc lập với lịch sử chấm trước đó cho tới khi được xác nhận.
Ghép phách và chốt điểm: Sau khi không còn vướng mắc cần xử lý và đã đủ điều kiện, Phòng khảo thí yêu cầu hệ thống ghép phách (khôi phục liên kết giữa điểm số và danh tính thí sinh) và chốt kết quả cuối cùng.
Xuất kết quả và lưu trữ: Phòng khảo thí xuất kết quả ra Excel/CSV phục vụ công bố và lưu trữ. Sau khi chốt điểm, hệ thống tự động lên lịch xóa dữ liệu chi tiết (bản scan, điểm từng câu, số phách...) sau một khoảng thời gian quy định, trong khi vẫn giữ lại thông tin thí sinh, kỳ thi và điểm số cuối cùng phục vụ tra cứu lâu dài.
Toàn bộ quy trình trên được số hóa và tự động hóa tối đa ở các khâu kỹ thuật (kiểm tra file, cắt phách, tính toán chênh lệch điểm, lưu trữ), trong khi các quyết định mang tính chuyên môn (chấm điểm, giải quyết bất đồng, phúc khảo) vẫn hoàn toàn thuộc thẩm quyền con người, đúng với mục tiêu và phạm vi đã đặt ra cho đề tài.
## 1.4. Cơ sở lý thuyết
### 1.4.1. Ẩn danh hóa và giả danh hóa
Trong lĩnh vực bảo vệ dữ liệu, ẩn danh hóa (anonymization) là việc loại bỏ vĩnh viễn khả năng xác định một cá nhân từ dữ liệu, còn giả danh hóa (pseudonymization) là việc thay thông tin định danh bằng một mã thay thế [11], trong khi bảng ánh xạ giữa mã và danh tính thật được lưu giữ riêng biệt và có thể được dùng để khôi phục khi cần [12]. “Phách” trong chấm thi thuộc nhóm giả danh hóa: bài thi mang số phách thay vì tên thí sinh, và chỉ khi kết thúc giai đoạn chấm, số phách mới được ghép trở lại với danh tính.
Trong hệ thống, nguyên tắc này được thể hiện qua ba quyết định thiết kế: sinh phách số cho từng bài thi; lưu ánh xạ giữa thí sinh và phách trong một dịch vụ riêng, tách khỏi các dịch vụ phục vụ giám khảo; và chỉ cho phép ghép phách ở giai đoạn cuối, do Phòng khảo thí thực hiện. Việc kiểm soát truy cập theo vai trò (role-based access control) bảo đảm mỗi nhóm người dùng chỉ truy cập được phần dữ liệu thuộc trách nhiệm của mình.
### 1.4.2. Rubric chấm điểm
Rubric là bảng mô tả các tiêu chí đánh giá và mức điểm tương ứng cho từng câu hỏi hoặc từng bài làm. Có hai cách tiếp cận phổ biến: rubric phân tích (analytic), chia nhỏ điểm theo từng tiêu chí, và rubric tổng thể (holistic) [13], cho một điểm chung dựa trên ấn tượng tổng quát. Rubric phân tích giúp các giám khảo cùng áp dụng một thước đo, nhờ đó giảm sai lệch giữa các lượt chấm [13], tăng tính minh bạch và tạo điều kiện để đối chiếu điểm theo từng câu.
Trong hệ thống, rubric gồm các câu hỏi, các tiêu chí và điểm tối đa của từng tiêu chí, được Phòng khảo thí xây dựng hoặc import từ tệp DOCX và phải được kích hoạt trước khi cho phép chấm. Điều này bảo đảm mọi giám khảo của cùng một kỳ thi chấm theo cùng một cấu trúc điểm.
### 1.4.3. Chấm độc lập, chấm chéo và độ nhất quán giữa các giám khảo
Khi một bài thi được nhiều giám khảo chấm độc lập, mức độ đồng thuận giữa các giám khảo (inter-rater agreement) [14] là chỉ báo quan trọng của độ tin cậy kết quả chấm. Một cách đơn giản và dễ kiểm soát để đánh giá mức đồng thuận là so sánh trực tiếp chênh lệch giữa các điểm số. Hệ thống áp dụng cách này bằng một ngưỡng chênh lệch có thể cấu hình theo từng kỳ thi: nếu chênh lệch nằm trong ngưỡng, điểm cuối cùng là điểm trung bình; nếu vượt ngưỡng, bài thi được coi là có bất đồng chuyên môn và chuyển sang Hội đồng chấm thi.
Cách tiếp cận này đơn giản hơn các cơ chế gán trọng số động như PEQA [5], nhưng dễ giải thích, dễ kiểm chứng và phù hợp với cách các hội đồng chấm thi thường làm việc trong thực tế [2].
### 1.4.4. Kiến trúc microservice
Microservice là phong cách kiến trúc chia hệ thống thành các dịch vụ nhỏ [15], mỗi dịch vụ đảm nhiệm một nhóm nghiệp vụ, có thể phát triển và triển khai độc lập, và thường sở hữu cơ sở dữ liệu riêng (database-per-service) [16]. Ưu điểm của kiến trúc này là tách biệt trách nhiệm, cô lập dữ liệu nhạy cảm và khả năng mở rộng từng thành phần. Đổi lại, hệ thống phải đối mặt với độ phức tạp vận hành cao hơn [17], độ trễ giao tiếp qua mạng và bài toán nhất quán dữ liệu giữa các dịch vụ.
Đối với đề tài, ưu điểm cô lập dữ liệu đặc biệt có giá trị: dữ liệu định danh thí sinh có thể được giữ trong một dịch vụ riêng, không để lộ cho các dịch vụ phục vụ giám khảo. Để cân bằng với độ phức tạp, đồ án chọn mô hình rút gọn gồm một API Gateway và bốn dịch vụ nghiệp vụ.
### 1.4.5. Xử lý bất đồng bộ và kiến trúc hướng thông điệp
Các tác vụ tốn thời gian, như kiểm tra tệp PDF và cắt phách điện tử, không nên giữ yêu cầu của người dùng cho đến khi xử lý xong. Thay vào đó, hệ thống đưa tác vụ vào hàng đợi thông điệp (message queue) [18] để một bộ xử lý nền thực hiện, sau đó cập nhật trạng thái cho người dùng. Cách làm này làm giao diện phản hồi nhanh hơn và cho phép xử lý song song nhiều bài thi.
Xử lý bất đồng bộ kéo theo yêu cầu về tính lũy đẳng (idempotency) [18]: một thông điệp có thể bị gửi hoặc xử lý lại do sự cố, nhưng kết quả không được bị nhân đôi hay làm sai lệch trạng thái. Yêu cầu này được phản ánh trong thiết kế chi tiết ở Chương III, chẳng hạn khi chốt kết quả, hệ thống kiểm tra kết quả đã tồn tại trước khi tạo mới.
### 1.4.6. Lưu giữ và tối thiểu hóa dữ liệu
Nguyên tắc tối thiểu hóa dữ liệu yêu cầu chỉ thu thập và lưu giữ dữ liệu cần thiết cho mục đích xử lý, trong khoảng thời gian cần thiết. Nguyên tắc này phù hợp với tinh thần các quy định về bảo vệ dữ liệu cá nhân, chẳng hạn Nghị định 13/2023/NĐ-CP. Với hệ thống chấm thi, bản scan bài làm, điểm từng câu và số phách là dữ liệu chi tiết nhạy cảm, chỉ cần thiết trong thời gian chấm và phúc khảo; trong khi thông tin thí sinh, kỳ thi và điểm cuối cùng cần được giữ lâu dài để tra cứu. Vì vậy, đồ án thiết kế chính sách lưu trữ (retention) tự động: sau khi chốt điểm, dữ liệu chi tiết được lên lịch xóa sau một khoảng thời gian quy định, còn kết quả cốt lõi được giữ lại.

## 1.5. Công nghệ và kỹ thuật sử dụng
Các công nghệ của hệ thống được lựa chọn dựa trên yêu cầu của bài toán: dữ liệu nghiệp vụ có nhiều ràng buộc và cần nhất quán, tệp PDF cần lưu trữ riêng, tác vụ xử lý tài liệu cần chạy nền, giao diện cần cập nhật trạng thái theo thời gian thực, và toàn bộ hệ thống cần triển khai thuận tiện. Bảng 1.5 tổng hợp vai trò, các phương án thay thế đã xem xét và lý do lựa chọn; các mục tiếp theo trình bày chi tiết từng công nghệ.

Bảng 1.1 Tổng hợp công nghệ, phương án thay thế và lý do lựa chọn
| Công nghệ | Vai trò trong hệ thống | Phương án thay thế | Lý do lựa chọn |
| --- | --- | --- | --- |
| Java, Spring Boot | Xây dựng các microservice, cung cấp REST API | Node.js (NestJS), .NET | Hệ sinh thái trưởng thành, kiểu dữ liệu tĩnh, hỗ trợ sẵn bảo mật, truy cập dữ liệu và validation |
| React, TypeScript, Vite | Xây dựng giao diện người dùng | Angular, Vue | Mô hình component dễ tái sử dụng, kiểm soát kiểu dữ liệu, build và chạy thử nhanh |
| PostgreSQL | Lưu dữ liệu nghiệp vụ của từng service | MySQL, MongoDB | Hỗ trợ transaction, ràng buộc toàn vẹn, phù hợp dữ liệu quan hệ cần nhất quán như điểm số |
| MinIO, S3 API | Lưu tệp PDF bài thi | Lưu trên ổ đĩa cục bộ, dịch vụ S3 trên đám mây | Giao diện chuẩn S3, tự triển khai nội bộ, tách tệp khỏi cơ sở dữ liệu |
| RabbitMQ | Hàng đợi cho xử lý và ẩn danh bài thi | Apache Kafka | Phù hợp mô hình hàng đợi tác vụ, có acknowledgement từng thông điệp, vận hành đơn giản hơn |
| Apache PDFBox, Apache POI | Xử lý PDF; đọc DOCX và XLSX | iText và các thư viện khác | Thư viện mã nguồn mở thuộc hệ sinh thái Java, cấp phép Apache License 2.0 |
| Docker, Docker Compose | Đóng gói và triển khai hệ thống | Cài đặt thủ công, Kubernetes | Môi trường nhất quán, khởi chạy nhiều thành phần bằng một tệp cấu hình, phù hợp quy mô đồ án |
| Server-Sent Events | Cập nhật trạng thái xử lý theo thời gian thực | WebSocket, polling | Không cần phải cấu hình phức tạp, độ trễ thấp và tiết kiệm tài nguyên. |

### 1.5.1. Java và Spring Boot
Java là ngôn ngữ lập trình hướng đối tượng được phát triển bởi Sun Microsystems và công bố lần đầu vào năm 1995 [19]. Java được thiết kế với khả năng chạy trên nhiều nền tảng thông qua Java Virtual Machine (JVM), từ đó trở thành một trong những ngôn ngữ phổ biến trong phát triển ứng dụng doanh nghiệp.
Spring được giới thiệu vào năm 2003 nhằm đơn giản hóa việc phát triển các ứng dụng Java doanh nghiệp [20]. Spring Boot được phát triển sau đó và công bố phiên bản đầu tiên vào năm 2014, với mục tiêu đơn giản hóa việc cấu hình và triển khai các ứng dụng Spring.
Spring Boot cung cấp cơ chế cấu hình tự động và hỗ trợ nhiều thành phần cần thiết cho ứng dụng web như REST API, dependency injection, validation và security. Trong hệ thống, Java và Spring Boot được sử dụng để xây dựng các microservice xử lý nghiệp vụ, cung cấp API và thực hiện giao tiếp giữa các thành phần của hệ thống [21].

### 1.5.2. React, Typescript và Vite
React được Facebook giới thiệu vào năm 2013 và được phát triển nhằm xây dựng các giao diện người dùng có tính tương tác cao. React sử dụng mô hình component [22], cho phép chia giao diện thành các thành phần độc lập và có thể tái sử dụng.
TypeScript được Microsoft công bố vào năm 2012. Đây là ngôn ngữ mở rộng của JavaScript, bổ sung hệ thống kiểu dữ liệu tĩnh và được biên dịch thành JavaScript để chạy trên các môi trường hỗ trợ JavaScript [23].
Vite là công cụ phát triển frontend được Evan You, tác giả của Vue.js, giới thiệu vào năm 2020. Vite tập trung vào tốc độ khởi động máy chủ phát triển và quá trình build ứng dụng hiện đại [24].
Trong hệ thống, React được sử dụng để xây dựng giao diện người dùng, TypeScript được sử dụng để kiểm soát kiểu dữ liệu và Vite được sử dụng để phát triển và build ứng dụng frontend.
### 1.5.3. PostgreSQL
PostgreSQL bắt nguồn từ dự án POSTGRES được phát triển tại Đại học California, Berkeley từ năm 1986 dưới sự dẫn dắt của Michael Stonebraker [25]. Dự án được phát triển tiếp thành PostgreSQL vào năm 1996 [26] và trở thành một hệ quản trị cơ sở dữ liệu quan hệ mã nguồn mở được phát triển bởi cộng đồng.
PostgreSQL hỗ trợ transaction, constraint, khóa, chỉ mục và nhiều kiểu dữ liệu phục vụ các ứng dụng có dữ liệu nghiệp vụ phức tạp.
Trong hệ thống, PostgreSQL được sử dụng để lưu trữ dữ liệu người dùng, kỳ thi, bài thi, thông tin thí sinh, kết quả chấm và các dữ liệu nghiệp vụ khác. Hệ thống áp dụng mô hình database-per-service, trong đó mỗi microservice quản lý cơ sở dữ liệu riêng và không truy cập trực tiếp cơ sở dữ liệu của service khác.

### 1.5.4. Minio và S3 API
Amazon S3 được Amazon giới thiệu vào năm 2006, cung cấp mô hình lưu trữ đối tượng thông qua giao diện web và HTTP API. S3 trở thành một giao diện phổ biến cho việc lưu trữ và truy cập các tệp tin và đối tượng có kích thước lớn [27].
MinIO là hệ thống lưu trữ đối tượng mã nguồn mở được phát triển từ năm 2014. MinIO cung cấp API tương thích với Amazon S3 [28], cho phép các ứng dụng sử dụng giao diện S3 trong môi trường triển khai riêng.
Trong hệ thống, MinIO được sử dụng để lưu trữ các tệp PDF bài thi và các tệp liên quan. Ứng dụng tương tác với MinIO thông qua S3 API, giúp tách dữ liệu tệp khỏi cơ sở dữ liệu nghiệp vụ và tạo khả năng chuyển sang các hệ thống lưu trữ tương thích S3 trong những môi trường triển khai khác.
### 1.5.5. RabbitMQ
RabbitMQ là message broker mã nguồn mở được phát triển dựa trên giao thức AMQP. Dự án RabbitMQ bắt đầu vào năm 2007 [29] và sau đó trở thành một trong những hệ thống message broker được sử dụng phổ biến trong các ứng dụng phân tán.
RabbitMQ hỗ trợ trao đổi thông điệp giữa các thành phần thông qua exchange và queue, đồng thời cung cấp các cơ chế acknowledgement và xử lý lại thông điệp [30].
Trong hệ thống, RabbitMQ được sử dụng để thực hiện các tác vụ xử lý bất đồng bộ, đặc biệt là quá trình xử lý và ẩn danh bài thi sau khi người dùng tải tệp lên. Cách tiếp cận này giúp các tác vụ xử lý tài liệu được thực hiện ở background thay vì giữ request của người dùng trong suốt quá trình xử lý.
### 1.5.6. Apache PDFBox và Apache POI
Apache PDFBox là thư viện Java mã nguồn mở được phát triển trong hệ sinh thái Apache Software Foundation nhằm cung cấp khả năng tạo, đọc và thao tác với tài liệu PDF [31]. Dự án bắt đầu từ đầu những năm 2002 và sau đó trở thành một dự án thuộc Apache vào năm 2009 [32].
Apache POI cũng là một dự án thuộc Apache Software Foundation, được phát triển để cung cấp khả năng xử lý các định dạng tài liệu Microsoft Office từ Java. Apache POI hỗ trợ nhiều định dạng, trong đó có DOCX và XLSX [33].
Trong hệ thống, PDFBox được sử dụng để kiểm tra và xử lý các tệp PDF bài thi, đồng thời thực hiện một số thao tác trên bản sao của tài liệu phục vụ quá trình số hóa. Apache POI được sử dụng để đọc dữ liệu từ các tệp DOCX và XLSX, chẳng hạn thông tin kỳ thi và danh sách thí sinh.
### 1.5.7. Docker và Docker Compose
Docker được công bố lần đầu vào năm 2013 và nhanh chóng trở thành một nền tảng phổ biến cho việc đóng gói và triển khai ứng dụng bằng container [34]. Container cho phép ứng dụng và các thành phần phụ thuộc được đóng gói trong một môi trường thực thi độc lập.
Docker Compose được giới thiệu để hỗ trợ định nghĩa và quản lý nhiều container thông qua một tệp cấu hình [35]. Công cụ này đặc biệt phù hợp với các hệ thống gồm nhiều service và các thành phần hạ tầng đi kèm.
Trong hệ thống, Docker được sử dụng để đóng gói các thành phần của ứng dụng. Docker Compose được sử dụng để triển khai các microservice cùng với PostgreSQL, RabbitMQ và MinIO trong môi trường phát triển và kiểm thử.
### 1.5.8. Server-Sent Events
Server-Sent Events (SSE) là một kỹ thuật giao tiếp dựa trên HTTP, được chuẩn hóa trong HTML5 nhằm cho phép máy chủ gửi các sự kiện đến trình duyệt thông qua một kết nối HTTP được duy trì [36]. SSE được hỗ trợ bởi EventSource API trên các trình duyệt hiện đại. SSE sử dụng mô hình giao tiếp một chiều từ server đến client. Client thiết lập kết nối và server có thể gửi các sự kiện mới khi có dữ liệu thay đổi.
Trong hệ thống, SSE được sử dụng để cập nhật trạng thái của các tác vụ xử lý đến giao diện người dùng. Khi trạng thái của một tác vụ thay đổi, server có thể gửi sự kiện đến client thông qua kết nối SSE, giúp giao diện hiển thị thông tin cập nhật mà không cần thực hiện các request polling liên tục.
## 1.6. Kết luận chương I
Chương I đã trình bày những hạn chế của quy trình chấm thi tự luận thủ công truyền thống, giới thiệu đề tài số hóa và quản lý chấm bài thi tự luận trực tuyến, đồng thời mô tả tổng quan mục tiêu, phạm vi quy trình quản lý của hệ thống và các công nghệ được sử dụng trong đồ án. Những nội dung này là cơ sở quan trọng cho việc phân tích yêu cầu và thiết kế hệ thống, sẽ được trình bày chi tiết trong Chương II.


# CHƯƠNG II: PHÂN TÍCH HỆ THỐNG
Chương II sẽ trình bày về quy trình phân tích thiết kế hệ thống cụ thể là xác định yêu cầu, phân tích yêu cầu của hệ thống như biểu đồ ca sử dụng, biểu đồ lớp, kịch bản cùng cơ sở dữ liệu và thiết kế hệ thống theo kiến trúc hướng dịch vụ.
## 2.1. Phân tích yêu cầu hệ thống
### 2.1.1. Xác định các tác nhân của hệ thống
Bảng 2.1 Các tác nhân của hệ thống
| STT | Tên tác nhân | Mô tả |
| --- | --- | --- |
| 1 | Phòng khảo thí | Vai trò: quản trị toàn bộ quy trình khảo thí. Quyền hạn chính: quản lý kỳ thi, rubric và roster thí sinh; upload bài thi và gán thí sinh; xem được cả bản gốc lẫn bản ẩn danh; phân công chấm theo lô cho luồng thông thường và phân công từng bài cho các trường hợp được đánh dấu; xử lý các vấn đề thuộc phạm vi kỹ thuật/quy trình (không xử lý bất đồng chuyên môn); thực hiện ghép phách; xuất kết quả cuối cùng. |
| 2 | Giám khảo | Vai trò: chấm bài thủ công trên bản scan đã được ẩn danh. Quyền hạn chính: chỉ xem được các bài làm đã được phân công cho mình; xem bản ẩn danh cùng rubric tương ứng; nhập điểm và ghi chú theo từng câu; xác nhận hoàn tất lượt chấm; đánh dấu vấn đề cần xem xét khi phát hiện bất thường. Giới hạn quan trọng: không được xem danh tính thí sinh hay bản gốc dưới bất kỳ hình thức nào, và không được xem điểm/ghi chú của giám khảo khác trước khi tự mình hoàn thành lượt chấm. |
| 3 | Hội đồng chấm thi | Vai trò: giải quyết bất đồng chuyên môn giữa các giám khảo. Quyền hạn chính: xem các submission đang ở trạng thái bị đánh dấu (không kèm thông tin danh tính); xem điểm và ghi chú của từng giám khảo đã chấm; nhập điểm cuối cùng kèm lý do bắt buộc khi có bất đồng chuyên môn. Hội đồng không xử lý các trường hợp bị đánh dấu do lỗi kỹ thuật/quy trình, việc đó thuộc thẩm quyền Phòng khảo thí. |

### 2.1.2. Xác định và mô tả các ca sử dụng
Vì độ dài của quyển BC có giới hạn, nên nhóm đồ án sẽ chọn trình bày một số chức năng chính sau, các chức năng còn lại được phát triển theo quy trình tương tự.
Bảng 2.2 Các ca sử dụng
| STT | Tên use case | Mô tả |
| --- | --- | --- |
| 1 | Upload bài thi | Phòng khảo thí tải file bài thi của thí sinh lên và hệ thống thực hiện cắt phách cho bài thi |
| 2 | Phân công chấm bài | Phòng khảo thí phân công các bài thi của thí sinh để giám khảo thực hiện chấm bài |
| 3 | Chấm bài được giao | Giám khảo thực hiện chấm bài thi được giao |
| 4 | Báo cáo vấn đề | Giám khảo báo cáo vấn đề trong quá trình chấm. Hệ thống cũng có thể đánh dấu bài làm có chênh lệch điểm |
| 5 | Giải quyết bất đồng chuyên môn | Hội đồng chấm thi thực hiện chốt điểm cho các bài thi có chênh lệch điểm giữa các lần chấm |
| 6 | Ghép phách & Chốt điểm | Hệ thống thực hiện việc ghép phách để cho ra kết quả cuối cùng của bài thi |

## 2.2. Biểu đồ Use case
### 2.2.1. Biểu đồ Use case tổng quan

Hình 2.1 Biểu đồ Use Case tổng quan
Mô tả các UC:
- Upload bài thi: UC này cho phép phòng khảo thí tải file bài thi của thí sinh lên hệ thống
- Phân công chấm bài: UC này cho phép phòng khảo thí phân công bài thi cho các giám khảo để thực hiện chấm
- Chấm bài: UC này cho phép giám khảo thực hiện chấm bài thi được phân công chấm
- Báo cáo vấn đề: UC này cho phép giám khảo báo cáo vấn đề liên quan đến bài thi của thí sinh trong lúc chấm
- Giải quyết bất đồng chuyên môn: UC này cho phép hội đồng chấm thi thống nhất kết quả cuối của bài thi khi chấm chéo nếu có chênh lệch điểm vượt ngưỡng
- Ghép phách & Chốt điểm: UC này cho phép phòng khảo thí thực hiện ghép phách để cho ra điểm bài thi của thí sinh
### 2.2.2. Biểu đồ Use case phân rã
a. Phân rã Use case Upload bài thi

Hình 2.2 UC Xử lý bài thi

Mô tả UC:
- Upload file bài thi: UC này cho phép phòng khảo thí tải bài thi của một thí sinh lên hệ thống
- Theo dõi trạng thái xử lý bài thi: UC này cho phép phòng khảo thí theo dõi tiến độ xử lý của các file bài làm
- Xử lý sự cố cắt phách/sai template: UC này cho phép phòng khảo thí xử lý các bài thi cần được xem xét do nguyên nhân kỹ thuật/quy trình xảy ra khi upload
b. Phân rã Use case Phân công chấm bài

Hình 2.3 UC Phân công chấm bài
Mô tả UC:
- Phân công chấm hàng loạt: UC này cho phép Phòng khảo thí phân công các bài làm đến cho các giám khảo để thực hiện chấm bài
- Phân công chấm lại: UC này cho phép Phòng khảo thí phân công một bài thi có vấn đề để thực hiện chấm lại
c. Phân rã Use case Chấm bài

Hình 2.4 UC Chấm bài
Mô tả UC:
- Xem bài được giao và rubric: UC này cho phép giám khảo xem bản scan đã ẩn danh và rubric tương ứng cho bài làm được phân công
- Nhập và xác nhận điểm: UC này cho phép giám khảo nhập điểm và ghi chú cho từng câu hỏi và xác nhận hoàn tất lượt chấm
d. Phân rã Use case Báo cáo vấn đề

Hình 2.5 UC Báo cáo vấn đề
Mô tả UC:
- Tạo báo cáo: UC này cho phép Giám khảo tạo báo cáo vấn đề mới trong khi chấm
- Đối chiếu điểm chấm chéo: UC này cho phép hệ thống kiểm tra kết quả chấm chéo của các giám khảo và đánh dấu bài thi nếu có chênh lệch điểm vượt ngưỡng nhất định
e. Giải quyết bất đồng chuyên môn

Hình 2.6 UC Giải quyết bất đồng chuyên môn
Mô tả UC:
- Xem danh sách review: UC này cho phép Hội đồng chấm thi xem danh sách các bài thi có chênh lệch điểm cần giải quyết
- Quyết định điểm: UC này cho phép Hội đồng chấm thi nhập điểm cuối cho bài thi cần giải quyết
f. Phân rã Use case Ghép phách & Chốt điểm

Hình 2.7 UC Ghép phách & Chốt điểm
Mô tả UC:
- Ghép phách: UC này cho phép Phòng khảo thí thực hiện ghép phách của thí sinh để có kết quả bài thi cuối cùng
- Xuất kết quả: UC này cho phép phòng khảo thí xuất bảng điểm của kỳ thi ra file XLSX/CSV sau khi đã được ghép phách
## 2.3. Kịch bản
### 2.3.1. Kịch bản cho chức năng Upload bài thi
Bảng 2.3 Kịch bản scenario Upload bài thi
| Scenario | Upload bài thi |
| --- | --- |
| Tác nhân chính | EXAM_OFFICE |
| Tiền điều kiện | Kỳ thi đã tồn tại; roster thí sinh đã import; template phách đã cấu hình cho kỳ thi |
| Đảm bảo thành công | Bài thi được lưu trữ, sinh phách và ẩn danh thành công, chuyển trạng thái READY_FOR_GRADING |
| Chuỗi sự kiện chính | 1. EXAM_OFFICE chọn thí sinh và file PDF cần upload 2. Web Client gọi API khởi tạo upload với metadata (tên file, kích thước, loại file) 3. Hệ thống kiểm điều kiện, sinh submissionId, tạo bản ghi trạng thái UPLOADING, cấp policy upload có thời hạn 4. Hệ thống trả về đường dẫn và thông tin để upload trực tiếp 5. Web Client đẩy bytes file trực tiếp lên kho lưu trữ theo thông tin đã cấp 6. Web Client gọi API xác nhận hoàn tất upload 7. Hệ thống xác minh file đã lưu đúng và đủ kích thước, chuyển trạng thái UPLOADED rồi VALIDATING 8. Hệ thống kiểm định dạng PDF, số trang (1–20), kích thước khớp template (±5%), tính checksum 9. Hệ thống sinh phách ngẫu nhiên duy nhất cho bài thi 10. Hệ thống thực hiện ẩn danh (che vùng phách cố định, ghi số phách lên bản sao) 11. Hệ thống chuyển trạng thái READY_FOR_GRADING, thông báo realtime cho EXAM_OFFICE |
| Ngoại lệ | 2.1. fileSizeBytes vượt 50MB hoặc contentType không phải PDF → hệ thống từ chối khởi tạo upload 5.1. Upload sai chữ ký/hết hạn/vượt kích thước → kho lưu trữ từ chối trực tiếp, không tạo bản ghi file 6.1. Gọi xác nhận khi file chưa tồn tại trên kho lưu trữ → thông báo "Không tìm thấy file đã upload" 6.2. Gọi xác nhận sau khi hết hạn thời gian cho phép → thông báo "Phiên upload đã hết hạn" 6.3. Kích thước thực tế vượt giới hạn → xóa file, chuyển trạng thái FAILED 8.1. File PDF hỏng, không đọc được → chuyển trạng thái FAILED 8.2. Kích thước lệch template quá dung sai nhưng vẫn đọc được → chuyển REVIEW_REQUIRED 10.1. Lỗi kỹ thuật khi ẩn danh → tự động thử lại tối đa 3 lần, hết số lần vẫn lỗi → chuyển FAILED 10.2. Người dùng bỏ dở, không xác nhận hoàn tất upload → hệ thống tự động chuyển bản ghi sang FAILED sau khi hết hạn |

### 2.3.2. Kịch bản cho chức năng Phân công chấm
Bảng 2.4 Kịch bản scenario Phân công chấm
| Scenario | Phân công chấm |
| --- | --- |
| Tác nhân chính | EXAM_OFFICE |
| Tiền điều kiện | Có ít nhất một bài thi ở trạng thái sẵn sàng chấm; danh sách giám khảo đã xác định |
| Đảm bảo thành công | Bài thi được gán cho giám khảo, chuyển trạng thái đang chấm; giám khảo thấy bài được giao |
| Chuỗi sự kiện chính | 1. EXAM_OFFICE chọn danh sách bài thi cần phân công và danh sách giám khảo 2. Hệ thống kiểm từng bài thi đã ở trạng thái sẵn sàng chấm 3. Nếu kỳ thi bật chấm chéo, hệ thống tạo phân công cho đủ số giám khảo đã cấu hình cho mỗi bài 4. Hệ thống lưu bản ghi phân công, chuyển trạng thái bài thi sang "đang chấm" 5. Hệ thống trả kết quả danh sách phân công đã tạo 6. Giám khảo được phân công thấy bài thi mới khi truy cập danh sách bài được giao |
| Ngoại lệ | 2.1. Bài thi chưa sẵn sàng chấm (còn đang xử lý hoặc gặp sự cố) → dòng đó bị từ chối phân công, thông báo "Bài thi chưa sẵn sàng để chấm" 3.1. Số lượng giám khảo gửi lên không khớp số lượng đã cấu hình cho kỳ thi (khi bật chấm chéo) → hệ thống từ chối toàn bộ yêu cầu, thông báo "Số lượng giám khảo không khớp cấu hình" 1.1. Phân công lại cho một bài thi đang chờ phúc khảo mà bài thi đó chưa ở trạng thái chờ phúc khảo → hệ thống từ chối, thông báo "Bài thi không ở trạng thái chờ phúc khảo" |

### 2.3.3. Kịch bản cho chức năng Chấm bài được giao
Bảng 2.5 Kịch bản scenario Chấm bài được giao
| Scenario | Chấm bài được giao |
| --- | --- |
| Tác nhân chính | GRADER |
| Tiền điều kiện | GRADER đã được phân công chấm ít nhất một bài thi |
| Đảm bảo thành công | Điểm được nhập và xác nhận đầy đủ cho bài thi được giao, lượt chấm chuyển trạng thái đã xác nhận |
| Chuỗi sự kiện chính | 1. GRADER xem danh sách bài thi được giao (chỉ thấy số phách, không thấy danh tính thí sinh) 2. GRADER chọn một bài thi, hệ thống tạo lượt chấm mới ở trạng thái nháp 3. GRADER mở bài thi để xem — chỉ nhận bản PDF đã ẩn danh, câu hỏi và rubric tương ứng 4. GRADER nhập điểm cho từng câu, có thể kèm ghi chú; hệ thống tự lưu nháp 5. Sau khi nhập đủ các câu bắt buộc, GRADER nhấn "Xác nhận" 6. Hệ thống kiểm đủ điều kiện, tính tổng điểm, chuyển lượt chấm sang trạng thái "đã xác nhận" 7. Sau khi đủ các lượt chấm liên quan đã xác nhận, hệ thống tự động tính điểm cuối theo quy tắc chấm đơn hoặc chấm chéo |
| Ngoại lệ | 1.1. GRADER cố mở bài thi không thuộc phân công của mình → hệ thống từ chối, thông báo "Không có quyền truy cập" 4.1. Điểm nhập ngoài khoảng cho phép (nhỏ hơn 0 hoặc lớn hơn điểm tối đa câu) → hệ thống thông báo "Điểm nhập không hợp lệ", không lưu 5.1. Còn thiếu điểm của câu bắt buộc khi xác nhận → hệ thống thông báo "Vui lòng nhập đủ điểm các câu bắt buộc", không cho xác nhận 3.1. Trước khi lượt chấm được xác nhận, hệ thống không hiển thị điểm/ghi chú của giám khảo khác cho cùng bài thi 4.2. GRADER đánh dấu câu cần xem xét lại khi nhập điểm → hệ thống đồng thời tạo yêu cầu review, chuyển bài thi sang trạng thái chờ xử lý (xem 2.3.7) |


### 2.3.4. Kịch bản cho chức năng Báo cáo vấn đề (flag review)
Bảng 2.6 Kịch bản scenario Báo cáo vấn đề
| Scenario | Báo cáo vấn đề (flag review) |
| --- | --- |
| Tác nhân chính | GRADER; Hệ thống |
| Tiền điều kiện | GRADER đang chấm một bài thi, hoặc hệ thống vừa hoàn tất so sánh điểm chấm chéo |
| Đảm bảo thành công | Yêu cầu review được tạo, bài thi chuyển trạng thái chờ xử lý, EXAM_OFFICE hoặc Hội đồng nhận được yêu cầu |
| Chuỗi sự kiện chính | 1. GRADER phát hiện vấn đề trong lúc chấm (bài không đọc được, nghi ngờ lộ danh tính, nội dung bất thường) 2. GRADER nhập lý do và gửi báo cáo vấn đề 3. Hệ thống tạo yêu cầu review ở trạng thái "đang mở", chuyển bài thi sang trạng thái chờ xử lý 4. EXAM_OFFICE hoặc Hội đồng chấm thi xem chi tiết yêu cầu review tùy theo loại vấn đề |
| Ngoại lệ | 2.1. GRADER gửi báo cáo mà không nhập lý do → hệ thống thông báo "Vui lòng nhập lý do", không tạo yêu cầu 1.1. (Nhánh hệ thống tự động) Sau khi đủ lượt chấm chéo xác nhận, nếu có cặp điểm chênh lệch vượt ngưỡng cho phép → hệ thống tự động tạo yêu cầu review, không cần GRADER thao tác 4.1. Hội đồng chấm thi xem yêu cầu review nhưng không được cấp thông tin danh tính thí sinh hay bản gốc bài thi 4.2. Vấn đề thuộc lỗi kỹ thuật/quy trình (không phải bất đồng điểm) → do EXAM_OFFICE xử lý thay vì Hội đồng |

### 2.3.5. Kịch bản cho chức năng Quyết định bất đồng chuyên môn (Hội đồng)
Bảng 2.7 Kịch bản scenario Quyết định bất đồng chuyên môn
| Scenario | Quyết định bất đồng chuyên môn (Hội đồng) |
| --- | --- |
| Tác nhân chính | COUNCIL (Hội đồng chấm thi) |
| Tiền điều kiện | Tồn tại một yêu cầu review đang mở, thuộc loại bất đồng điểm giữa các giám khảo |
| Đảm bảo thành công | Hội đồng ra quyết định điểm cuối cùng có kèm lý do; yêu cầu review chuyển trạng thái đã giải quyết |
| Chuỗi sự kiện chính | 1. COUNCIL mở danh sách yêu cầu review cần xử lý 2. COUNCIL chọn một yêu cầu, xem dữ liệu chấm không kèm danh tính: các lượt chấm (theo nhãn ẩn danh), điểm từng câu, ghi chú của từng giám khảo, bản PDF đã ẩn danh 3. COUNCIL đối chiếu các lượt chấm, nhập điểm quyết định cuối cùng kèm lý do 4. Hệ thống lưu quyết định của Hội đồng, chuyển yêu cầu review sang trạng thái "đã giải quyết" |
| Ngoại lệ | 3.1. COUNCIL không nhập lý do quyết định → hệ thống thông báo "Vui lòng nhập lý do quyết định", không lưu 3.2. Điểm quyết định nhập ngoài thang điểm cho phép → hệ thống thông báo "Điểm nhập không hợp lệ" 1.1. COUNCIL cố ra quyết định trên yêu cầu review không thuộc loại bất đồng chuyên môn → hệ thống từ chối, thông báo "Yêu cầu này không thuộc thẩm quyền Hội đồng" 2.1. Trong suốt quá trình xem xét, hệ thống không cấp cho COUNCIL quyền xem danh tính thí sinh hoặc bản gốc bài thi |

### 2.3.6. Kịch bản cho chức năng Ghép phách & Chốt điểm
Bảng 2.8 Kịch bản scenario Ghép phách & Chốt điểm
| Scenario | Ghép phách & Chốt điểm |
| --- | --- |
| Tác nhân chính | EXAM_OFFICE |
| Tiền điều kiện | Bài thi không còn yêu cầu review nào đang mở; đã đủ điều kiện chấm (đơn hoặc chấm chéo đã đồng thuận/đã có quyết định Hội đồng) |
| Đảm bảo thành công | Bài thi được chốt điểm cuối cùng, ghép với danh tính thí sinh, chuyển trạng thái đã hoàn tất, xác định hạn lưu trữ dữ liệu chi tiết |
| Chuỗi sự kiện chính | 1. EXAM_OFFICE chọn bài thi đủ điều kiện và yêu cầu chốt kết quả 2. Hệ thống kiểm không còn yêu cầu review nào đang mở, đủ dữ liệu chấm 3. Hệ thống tính điểm cuối cùng theo đúng nguồn áp dụng: một giám khảo duy nhất, trung bình chấm chéo trong ngưỡng cho phép, hoặc theo quyết định Hội đồng 4. Hệ thống truy xuất thông tin danh tính thí sinh và thông tin kỳ thi/môn thi 5. Hệ thống lưu bản ghi kết quả cuối cùng bất biến, gộp thông tin danh tính và điểm số 6. Hệ thống chuyển trạng thái bài thi sang "đã hoàn tất", ghi nhận thời điểm chốt và hạn lưu trữ dữ liệu chi tiết (một năm kể từ thời điểm chốt) 7. Hệ thống thông báo kết quả chốt điểm thành công cho EXAM_OFFICE |
| Ngoại lệ | 1.1. Bài thi đã được chốt trước đó hoặc đang ở trạng thái lỗi → hệ thống từ chối, thông báo "Bài thi không ở trạng thái hợp lệ để chốt điểm" 2.1. Còn yêu cầu review đang mở → hệ thống từ chối, thông báo "Còn yêu cầu review chưa xử lý" 2.2. Chưa đủ dữ liệu chấm (thiếu lượt chấm đã xác nhận) → hệ thống từ chối, thông báo "Chưa đủ điều kiện để chốt điểm" 5.1. Có sự cố kỹ thuật giữa lúc lưu kết quả và cập nhật trạng thái bài thi → hệ thống cho phép thực hiện lại yêu cầu chốt điểm một cách an toàn, không tạo trùng kết quả |

## 2.4. Kết luận chương II
Chương này đã trình bày các bước xác định yêu cầu, phân tích yêu cầu và thiết kế hệ thống của hệ thống số hóa và quản lý chấm thi trực tuyến theo kiến trúc hướng dịch vụ. Các biểu đồ UML liên quan như biểu đồ các ca sử dụng, phân rã các ca sử dụng, kịch bản các ca sử dụng. Chương tiếp theo sẽ trình bày về quá trình phân tích thiết kế chi tiết hệ thống.

# CHƯƠNG III: THIẾT KẾ HỆ THỐNG
Chương III trình bày thiết kế chi tiết quá trình thiết kế hệ thống, bao gồm kiến trúc hệ thống, biểu đồ lớp phân tích, cơ sở dữ liệu của hệ thống và thiết kế sáu chức năng cốt lõi của hệ thống: Upload bài thi, Phân công chấm bài, Chấm bài, Báo cáo vấn đề, Quyết định bất đồng chuyên môn và Ghép phách. Với mỗi chức năng, nội dung gồm biểu đồ lớp thiết kế, sau đó là kịch bản và biểu đồ tuần tự của các chức năng đó.
## 3.1. Kiến trúc tổng thể hệ thống
Hệ thống được xây dựng theo kiến trúc microservice rút gọn, gồm một API Gateway và bốn service nghiệp vụ độc lập (Identity/Pseudonym, Submission, Exam & Grading, Result/Review), mỗi service sở hữu cơ sở dữ liệu PostgreSQL, giao tiếp nội bộ qua REST và RabbitMQ cho tác vụ bất đồng bộ, sử dụng MinIO/S3-compatible storage để lưu trữ file PDF, và Server-Sent Events (SSE) để cập nhật trạng thái xử lý theo thời gian thực cho người dùng.

Hình 3.1 Kiến trúc tổng thể hệ thống
## 3.2. Biểu đồ lớp thực thể
### 3.2.1. Xác định các lớp
Ta dùng kỹ thuật trích xuất danh từ trong các ca sử dụng và kịch bản. Các danh từ thu được gồm: Kỳ thi, Thí sinh, Số phách, Lịch sử phách, Mẫu giấy thi, Bài thi, Tệp bài thi (bản gốc và bản ẩn danh), Job xử lý, Câu hỏi, Tiêu chí chấm, Rubric, Phân công chấm, Lượt chấm, Điểm câu, Yêu cầu xem xét lại (review), Quyết định của Hội đồng, Kết quả cuối cùng, Biên nhận xóa dữ liệu, Giám khảo, Phòng khảo thí và Hội đồng chấm thi.
Ta loại ba nhóm danh từ khỏi danh sách này. Nhóm thứ nhất là danh từ chỉ actor, gồm Giám khảo, Phòng khảo thí và Hội đồng chấm thi. Các actor đã thể hiện ở biểu đồ Use Case và không phải lớp thực thể. Nhóm thứ hai là danh từ chỉ hành động hoặc trạng thái, không phải đối tượng dữ liệu. Job xử lý thuộc nhóm này và được gộp vào vòng đời của Bài thi. Nhóm thứ ba là danh từ trùng lặp ý nghĩa. Tệp bài thi bản gốc và bản ẩn danh được gộp thành một lớp, phân biệt bằng thuộc tính loại tệp.
Sau khi loại bỏ, ta thu được các danh từ làm ứng viên cho lớp thực thể:
- Kỳ thi (Exam)
- Thí sinh (Candidate)
- Số phách (Pseudonym)
- Mẫu giấy thi (PaperTemplate)
- Bài thi (Submission)
- Tệp bài thi (ExamFile)
- Câu hỏi (Question)
- Rubric (Rubric)
- Phân công chấm (GradingAssignment)
- Lượt chấm (GradingAttempt)
- Điểm câu (QuestionScore)
- Yêu cầu xem xét lại (Review)
- Quyết định Hội đồng (CouncilDecision)
- Kết quả cuối cùng (FinalResult)
Mối quan hệ giữa các thực thể được xác định như sau:
- Exam quan hệ 1-n với Question, Rubric, GradingAssignment, Candidate, Submission, Review và FinalResult. Một kỳ thi có nhiều câu hỏi, nhiều rubric, nhiều phân công chấm, nhiều thí sinh, nhiều bài thi, nhiều yêu cầu xem xét lại và nhiều kết quả cuối cùng.
- PaperTemplate quan hệ 1-n với Exam và Submission. Một mẫu giấy thi được dùng cho nhiều kỳ thi và nhiều bài thi.
- Candidate quan hệ 1-n với Pseudonym và FinalResult. Một thí sinh có thể có nhiều số phách và nhiều kết quả cuối cùng.
- Pseudonym quan hệ 1-1 với Submission. Mỗi số phách gắn với đúng một bài thi.
- Submission quan hệ 1-n với ExamFile, GradingAssignment và Review. Một bài thi có nhiều tệp, nhiều phân công chấm và nhiều yêu cầu xem xét lại.
- Submission quan hệ 1-1 với FinalResult. Mỗi bài thi có đúng một kết quả cuối cùng.
- Rubric quan hệ 1-n với GradingAttempt. Một rubric được dùng trong nhiều lượt chấm.
- GradingAssignment quan hệ 1-n với GradingAttempt. Một phân công chấm gồm nhiều lượt chấm.
- GradingAttempt quan hệ 1-n với QuestionScore. Một lượt chấm gồm nhiều điểm câu.
- Question quan hệ 1-n với QuestionScore. Một câu hỏi có nhiều điểm câu, mỗi điểm thuộc một lượt chấm.
- Review quan hệ 1-0..1 với CouncilDecision. Một yêu cầu xem xét lại có tối đa một quyết định của Hội đồng.
Các service trong hệ thống không có quan hệ trực tiếp với đối tượng của service khác. Chúng tham chiếu nhau qua ID (examId, submissionId, candidateId, templateId) và gọi là Logical Reference. Service giữ ID chỉ biết đối tượng được tham chiếu qua định danh, không truy cập trực tiếp dữ liệu của service khác. Tính nhất quán dữ liệu do tầng ứng dụng đảm bảo, bằng cách kiểm tra ID tồn tại khi tạo bản ghi hoặc đồng bộ qua sự kiện.
### 3.2.2. Biểu đồ lớp thực thể

Hình 3.2 Biểu đồ lớp thực thể

## 3.3. Mô tả cấu trúc dữ liệu
### 3.3.1. Identity/Pseudonym Service
Cơ sở dữ liệu của Identity/Pseudonym Service gồm năm bảng:Users, Graders, Candidate, Pseudonym và PseudonymHistory. Bảng Users lưu thông tin đăng nhập người dùng. Bảng Graders lưu thông tin của giám khảo Bảng Candidate lưu thông tin thí sinh. Bảng Pseudonym liên kết một thí sinh với số phách của bài thi. Bảng SubmissionBinding lưu trữ liên kết giữa thí sinh, bài nộp và số phách. Đây là nơi duy nhất trong hệ thống chứa liên kết giữa danh tính thí sinh và số phách. Ràng buộc UNIQUE(exam_id, value) bảo đảm phách không trùng trong một kỳ thi.
Cơ sở dữ liệu của Identity/Pseudonym Service:

Hình 3.3 Cơ sở dữ liệu của Identity/Pseudonym Service

### 3.3.2. Submission Service
Cơ sở dữ liệu của Submission Service gồm năm bảng: PaperTemplate, Submission, ExamFile, SubmissionEvent và ProcessingJob. Bảng Submission thông tin  của bài thi. Bảng ExamFile lưu khóa object của file gốc và file đã ẩn danh trên MinIO. Bảng ProcessingJob theo dõi các bước kiểm tra file và ẩn danh cùng số lần thử lại. Cơ sở dữ liệu này không lưu mã thí sinh hay giá trị phách, nên người truy cập vào đây không thể xác định bài thi của ai.
Cơ sở dữ liệu của Submission Service:

Hình 3.4 Cơ sở dữ liệu của Submission Service

### 3.3.3. Exam & Grading Service
Cơ sở dữ liệu của Exam & Grading Service gồm bảy bảng: Exam, ExamQuestion, Rubric, ExamGrader, GradingAssignment, GradingAttempt và QuestionScore. Bốn bảng đầu chứa cấu hình kỳ thi, câu hỏi, rubric và giám khảo tham gia chấm. Ba bảng còn lại chứa phân công, kết quả lượt chấm và điểm từng câu. Mỗi lượt chấm lại tạo một bản ghi mới trong GradingAttempt và không ghi đè lượt cũ, nên lịch sử chấm luôn đầy đủ.
Cơ sở dữ liệu của Exam & Grading Service:

Hình 3.5 Cơ sở dữ liệu Exam & Grading Service

### 3.3.4. Result/Review Service
Cơ sở dữ liệu của Result/Review Service gồm bốn bảng: Review, ReviewNote, CouncilDecision, FinalResult. Bảng Review lưu các yêu cầu xem xét lại. Bảng ReviewNote lưu các báo cáo của giám khảo. Bảng CouncilDecision lưu quyết định của Hội đồng kèm lý do bắt buộc. Bảng FinalResult lưu điểm cuối cùng dưới dạng bản chụp bất biến.
Cơ sở dữ liệu của Result/Review Service:

Hình 3.6 Cơ sở dữ liệu Result/Review Service
## 3.4. Thiết kế chi tiết chức năng
### 3.4.1. Thiết kế chi tiết chức năng Upload bài thi
a. Biểu đồ lớp chi tiết
Chức năng Upload bài thi gồm các bước nối tiếp nhau: nhận siêu dữ liệu, cấp quyền tải tệp lên kho lưu trữ, xác nhận hoàn tất, kiểm tra tệp và ẩn danh hóa. Biểu đồ lớp tách mỗi bước này thành lớp hoặc nhóm lớp riêng.
Lớp thực thể: Bốn thực thể lấy từ biểu đồ phân tích và cấu trúc dữ liệu của Submission Service:
Submission: trạng thái, số trang, kích thước khai báo và thực tế, hạn upload, mã lỗi, thời điểm chốt. Hai thuộc tính tạm thời uploadUrl và uploadFields chỉ phục vụ phản hồi API, không lưu vào cơ sở dữ liệu.
ExamFile: loại tệp (gốc hoặc ẩn danh), khóa đối tượng, SHA-256, kích thước.
ProcessingJob: bước, trạng thái, số lần thử, thời điểm thử lại kế tiếp.
PaperTemplate: tên, mô tả, trạng thái hoạt động và cấu hình vùng che thông tin thí sinh (mask).
Submission quan hệ composition 1–n với ExamFile và ProcessingJob. PaperTemplate quan hệ 1–n với Submission. ProcessingJob được tách riêng để theo dõi và thử lại từng bước độc lập.
Lớp điều khiển: SubmissionController thực hiện tiếp nhận và xử lý yêu cầu REST và điều phối đến lớp service đồng thời nhận siêu dữ liệu bài thi và trả thông tin tải lên, và complete, xác nhận hoàn tất upload.
Lớp nghiệp vụ: SubmissionUploadService có initUpload và completeUpload:
initUpload kiểm tra mẫu giấy thi, tạo Submission ở trạng thái UPLOADING, đăng ký ánh xạ thí sinh qua IdentityClient và sinh presigned POST có thời hạn qua ObjectStorageClient.
completeUpload xác minh tệp đã có trên kho lưu trữ, ghi ExamFile gốc, chuyển trạng thái sang UPLOADED, tạo job VALIDATE và ghi message vào bảng outbox để kích hoạt bước kiểm tra.
Lớp xử lý bất đồng bộ: Hai lớp Consumer nhận message từ hàng đợi để việc xử lý nặng không chặn request:
ValidationWorker nhận ValidateJobMessage. Lớp này chuyển trạng thái bài làm sang VALIDATING, tải bản gốc, kiểm tra định dạng PDF và số trang, tính SHA-256, đối chiếu kích thước trang với mẫu, đăng ký số phách qua IdentityClient, rồi ghi AnonymizeJobMessage vào outbox.
AnonymizationWorker nhận AnonymizeJobMessage. Lớp này chuyển trạng thái bài làm sang ANONYMIZING, tải bản gốc, lấy vùng che từ PaperTemplate, gọi PageMasker để che vùng thông tin và ghi số phách, lưu bản ẩn danh, ghi ExamFile loại ẩn danh và chuyển trạng thái sang READY_FOR_GRADING.
PageMasker («Component») thực hiện việc che vùng thông tin trên tệp PDF.
Lớp tích hợp và truy cập dữ liệu:
ObjectStorageClient gồm các thao tác cấp presigned POST, kiểm tra đối tượng (head), tải xuống (get) và tải lên (put).
IdentityClient gọi Identity Service qua REST với hai thao tác createBinding và createPseudonym để tạo số phách cho thí sinh. Thao tác createPseudonym nhận khóa idempotency để gọi lặp không tạo trùng số phách.
SubmissionRepository là lớp truy cập dữ liệu của Submission Service. Lớp này quản lý Submission, ExamFile, ProcessingJob và PaperTemplate. Lớp này đảm nhiệm việc chuyển trạng thái bằng khóa lạc quan (transition chỉ chuyển khi trạng thái hiện tại khớp trạng thái kỳ vọng), ghi sự kiện trạng thái (appendEvent) và ghi message vào bảng outbox (enqueueOutbox).


Hình 3.7 Biểu đồ lớp chi tiết chức năng Upload bài thi
b. Kịch bản & Biểu đồ tuần tự
Phòng khảo thí chọn thí sinh, chọn file PDF và nhấn nút upload trên Web Client.
Web Client gọi phương thức init() của lớp SubmissionController.
Phương thức init() của SubmissionController gọi phương thức initUpload() của lớp SubmissionUploadService.
Phương thức initUpload() kiểm tra kích thước và định dạng file.
Phương thức initUpload() gọi phương thức findTemplate() của lớp SubmissionRepository.
Phương thức findTemplate() truy vấn mẫu bài thi theo templateId.
Phương thức findTemplate() gọi lớp PaperTemplate để tạo đối tượng.
Lớp PaperTemplate đóng gói thông tin mẫu bài thi.
Lớp PaperTemplate trả đối tượng PaperTemplate cho phương thức findTemplate().
Phương thức findTemplate() trả đối tượng PaperTemplate cho phương thức initUpload().
Phương thức initUpload() kiểm tra mẫu đang hoạt động rồi gọi phương thức insertUploading() của lớp SubmissionRepository.
Phương thức insertUploading() ghi bài nộp mới vào cơ sở dữ liệu.
Phương thức insertUploading() gọi lớp Submission để tạo đối tượng.
Lớp Submission đóng gói thông tin vào đối tượng Submission với trạng thái UPLOADING.
Lớp Submission trả đối tượng Submission cho phương thức insertUploading().
Phương thức insertUploading() trả kết quả cho phương thức initUpload().
Phương thức initUpload() gọi phương thức createBinding() của lớp IdentityClient.
Phương thức createBinding() gửi yêu cầu đăng ký ánh xạ thí sinh tới Identity Service.
Phương thức createBinding() trả kết quả cho phương thức initUpload().
Phương thức initUpload() gọi phương thức presignPost() của lớp ObjectStorageClient.
Phương thức presignPost() sinh chính sách upload có thời hạn.
Phương thức presignPost() trả địa chỉ và các trường tải lên (Map<String, String>) cho phương thức initUpload().
Phương thức initUpload() gắn uploadUrl, uploadFields vào đối tượng Submission và trả đối tượng Submission cho SubmissionController.
SubmissionController trả đối tượng Submission cho Web Client.
Web Client dùng uploadUrl và uploadFields để tải file PDF lên kho lưu trữ và hiển thị tiến trình tải.
Sau khi tải xong, Web Client gọi phương thức complete() của lớp SubmissionController.
Phương thức complete() của SubmissionController gọi phương thức completeUpload() của lớp SubmissionUploadService.
Phương thức completeUpload() bắt đầu xử lý hoàn tất upload.
Phương thức completeUpload() gọi phương thức findById() của lớp SubmissionRepository.
Phương thức findById() truy vấn Submission theo submissionId.
Phương thức findById() gọi lớp Submission để đóng gói kết quả.
Lớp Submission đóng gói dữ liệu vào đối tượng Submission.
Lớp Submission trả đối tượng Submission cho phương thức findById().
Phương thức findById() trả đối tượng Submission cho phương thức completeUpload().
Phương thức completeUpload() gọi phương thức head() của lớp ObjectStorageClient.
Phương thức head() kiểm tra object trong kho lưu trữ.
Phương thức head() trả kích thước object (long) cho phương thức completeUpload().
Phương thức completeUpload() gọi phương thức insertOriginal() của lớp SubmissionRepository.
Phương thức insertOriginal() ghi thông tin file gốc vào cơ sở dữ liệu.
Phương thức insertOriginal() gọi lớp ExamFile để tạo đối tượng.
Lớp ExamFile đóng gói thông tin file gốc với loại ORIGINAL.
Lớp ExamFile trả đối tượng ExamFile cho phương thức insertOriginal().
Phương thức insertOriginal() trả kết quả cho phương thức completeUpload().
Phương thức completeUpload() gọi phương thức transition() của lớp SubmissionRepository để chuyển UPLOADING sang UPLOADED.
Phương thức transition() kiểm tra trạng thái hiện tại khớp trạng thái mong đợi.
Phương thức transition() gọi lớp Submission để cập nhật trạng thái.
Lớp Submission cập nhật status thành UPLOADED.
Lớp Submission trả đối tượng Submission cho phương thức transition().
Phương thức transition() trả kết quả cho phương thức completeUpload().
Phương thức completeUpload() gọi phương thức insertJob() của lớp SubmissionRepository.
Phương thức insertJob() ghi job VALIDATE vào cơ sở dữ liệu.
Phương thức insertJob() gọi lớp ProcessingJob để tạo đối tượng.
Lớp ProcessingJob đóng gói thông tin job với bước VALIDATE và trạng thái QUEUED.
Lớp ProcessingJob trả đối tượng ProcessingJob cho phương thức insertJob().
Phương thức insertJob() trả kết quả cho phương thức completeUpload().
Phương thức completeUpload() gọi phương thức enqueueOutbox() của lớp SubmissionRepository.
Phương thức enqueueOutbox() ghi message validate vào bảng outbox.
Phương thức enqueueOutbox() trả kết quả cho phương thức completeUpload().
Phương thức completeUpload() trả đối tượng Submission cho SubmissionController.
SubmissionController trả đối tượng Submission cho Web Client.
Web Client hiển thị thông báo upload thành công cho phòng khảo thí.
Message validate được giao bất đồng bộ cho phương thức processValidateJob() của lớp ValidationWorker.
Phương thức processValidateJob() gọi phương thức transition() của lớp SubmissionRepository để chuyển UPLOADED sang VALIDATING.
Phương thức transition() kiểm tra trạng thái hiện tại khớp trạng thái mong đợi.
Phương thức transition() gọi lớp Submission để cập nhật trạng thái.
Lớp Submission cập nhật status thành VALIDATING.
Lớp Submission trả đối tượng Submission cho phương thức transition().
Phương thức transition() trả kết quả cho phương thức processValidateJob().
Phương thức processValidateJob() gọi phương thức get() của lớp ObjectStorageClient.
Phương thức get() đọc object từ kho lưu trữ.
Phương thức get() trả nội dung file (byte[]) cho phương thức processValidateJob().
Phương thức processValidateJob() kiểm tra file PDF đọc được, tính sha256 và ghi số trang.
Phương thức processValidateJob() gọi phương thức findTemplate() của lớp SubmissionRepository.
Phương thức findTemplate() truy vấn mẫu bài thi theo templateId.
Phương thức findTemplate() gọi lớp PaperTemplate để tạo đối tượng.
Lớp PaperTemplate đóng gói thông tin mẫu bài thi.
Lớp PaperTemplate trả đối tượng PaperTemplate cho phương thức findTemplate().
Phương thức findTemplate() trả đối tượng PaperTemplate cho phương thức processValidateJob().
Phương thức processValidateJob() kiểm tra kích thước trang so với mẫu.
Phương thức processValidateJob() gọi phương thức createPseudonym() của lớp IdentityClient.
Phương thức createPseudonym() gửi yêu cầu sinh số phách tới Identity Service.
Phương thức createPseudonym() trả số phách (String) cho phương thức processValidateJob().
Phương thức processValidateJob() gọi phương thức enqueueOutbox() của lớp SubmissionRepository.
Phương thức enqueueOutbox() ghi message anonymize vào bảng outbox.
Phương thức enqueueOutbox() trả kết quả cho phương thức processValidateJob().
Phương thức processValidateJob() gọi phương thức updateJobStatus() của lớp SubmissionRepository.
Phương thức updateJobStatus() cập nhật job VALIDATE thành SUCCEEDED.
Phương thức updateJobStatus() trả kết quả cho phương thức processValidateJob().
Message anonymize được giao bất đồng bộ cho phương thức processAnonymizeJob() của lớp AnonymizationWorker.
Phương thức processAnonymizeJob() gọi phương thức transition() của lớp SubmissionRepository để chuyển VALIDATING sang ANONYMIZING.
Phương thức transition() kiểm tra trạng thái hiện tại khớp trạng thái mong đợi.
Phương thức transition() gọi lớp Submission để cập nhật trạng thái.
Lớp Submission cập nhật status thành ANONYMIZING.
Lớp Submission trả đối tượng Submission cho phương thức transition().
Phương thức transition() trả kết quả cho phương thức processAnonymizeJob().
Phương thức processAnonymizeJob() gọi phương thức get() của lớp ObjectStorageClient để lấy file gốc.
Phương thức get() đọc object từ kho lưu trữ.
Phương thức get() trả nội dung file (byte[]) cho phương thức processAnonymizeJob().
Phương thức processAnonymizeJob() gọi phương thức findMaskRegions() của lớp SubmissionRepository.
Phương thức findMaskRegions() truy vấn cấu hình vùng che theo templateId.
Phương thức findMaskRegions() gọi lớp PaperTemplate để đọc mẫu bài thi.
Lớp PaperTemplate đóng gói thông tin mẫu bài thi.
Lớp PaperTemplate trả đối tượng PaperTemplate cho phương thức findMaskRegions().
Phương thức findMaskRegions() trả vùng che (JSON) cho phương thức processAnonymizeJob().
Phương thức processAnonymizeJob() gọi phương thức anonymize() của lớp PageMasker.
Phương thức anonymize() che vùng phách, ghi số phách và cắt dải phách trên bản sao của file.
Phương thức anonymize() trả file đã ẩn danh (byte[]) cho phương thức processAnonymizeJob().
Phương thức processAnonymizeJob() gọi phương thức put() của lớp ObjectStorageClient để lưu bản đã ẩn danh.
Phương thức put() ghi object vào kho lưu trữ.
Phương thức put() trả kết quả lưu file cho phương thức processAnonymizeJob().
Phương thức processAnonymizeJob() gọi phương thức insertAnonymized() của lớp SubmissionRepository.
Phương thức insertAnonymized() ghi thông tin file ẩn danh vào cơ sở dữ liệu.
Phương thức insertAnonymized() gọi lớp ExamFile để tạo đối tượng.
Lớp ExamFile đóng gói thông tin file với loại ANONYMIZED.
Lớp ExamFile trả đối tượng ExamFile cho phương thức insertAnonymized().
Phương thức insertAnonymized() trả kết quả cho phương thức processAnonymizeJob().
Phương thức processAnonymizeJob() gọi phương thức transition() của lớp SubmissionRepository để chuyển ANONYMIZING sang READY_FOR_GRADING.
Phương thức transition() kiểm tra trạng thái hiện tại khớp trạng thái mong đợi.
Phương thức transition() gọi lớp Submission để cập nhật trạng thái.
Lớp Submission cập nhật status thành READY_FOR_GRADING.
Lớp Submission trả đối tượng Submission cho phương thức transition().
Phương thức transition() trả kết quả cho phương thức processAnonymizeJob().
Phương thức processAnonymizeJob() gọi phương thức updateJobStatus() của lớp SubmissionRepository.
Phương thức updateJobStatus() cập nhật job ANONYMIZE thành SUCCEEDED.
Phương thức updateJobStatus() trả kết quả cho phương thức processAnonymizeJob().

Hình 3.8. Biểu đồ tuần tự chức năng Upload bài thi
### 3.4.2. Thiết kế chi tiết chức năng Phân công chấm bài
a. Biểu đồ lớp chi tiết
Chức năng Phân công chấm bài gồm hai hoạt động độc lập: Phòng khảo thí phân công hàng loạt các bài thi của một kỳ thi cho giám khảo (createBulk), và phân công một giám khảo cho một bài thi đang chờ phúc khảo (createSingleReview). Cả hai dùng chung một bộ lớp nằm trong Exam & Grading Service.
Lớp thực thể.
Exam cung cấp các tham số chi phối việc phân công: số giám khảo mỗi bài (graderCount), có chấm chéo hay không (crossGradingEnabled), thang điểm, ngưỡng chênh lệch điểm, mẫu giấy thi và trạng thái kỳ thi.
GradingAssignment là một lượt phân công, gồm mã bài thi, mã kỳ thi, mã giám khảo, loại phân công (assignmentType: BULK hoặc SINGLE_REVIEW), thời điểm giao và trạng thái.
Quan hệ giữa hai lớp là aggregation 1–n: một kỳ thi có nhiều phân công, nhưng mỗi phân công vẫn là bản ghi riêng, gắn với một bài thi và một giám khảo.
Lớp điều khiển. AssignmentController có hai phương thức tương ứng hai hoạt động: createBulkAssignments nhận mã kỳ thi cùng danh sách bài thi và giám khảo, createSingleReviewAssignment nhận mã bài thi và giám khảo được chỉ định. Cả hai trả DTO phản hồi, không trả trực tiếp thực thể.
Lớp nghiệp vụ. AssignmentService có hai phương thức public là createBulk và createSingleReview, đều nhận UserContext để ghi nhận người thực hiện. Ba phương thức private thể hiện các quy tắc được tách riêng:
assertGradersDistinct kiểm tra danh sách giám khảo không trùng, để một giám khảo không bị giao chấm hai lần cho cùng một bài.
assertGraderCountMatches chỉ áp dụng khi kỳ thi bật chấm chéo: số giám khảo phải bằng graderCount.
planAssignments lập các lượt phân công cho một bài thi. Khi bật chấm chéo, mỗi giám khảo trong danh sách nhận một bản ghi cho bài đó. Khi không bật chấm chéo, mỗi bài chỉ giao cho một giám khảo, chia vòng tròn trong danh sách.
Lớp tích hợp và truy cập dữ liệu.
SubmissionClient.getStatus lấy trạng thái và kỳ thi của bài thi để kiểm tra điều kiện phân công. SubmissionClient.updateStatus chuyển bài sang trạng thái GRADING, kèm trạng thái kỳ vọng (READY_FOR_GRADING hoặc REVIEW_REQUIRED) để tránh ghi đè khi có thay đổi song song.
ExamRepository.findById đọc cấu hình kỳ thi.
GradingAssignmentRepository.saveAll lưu cả lô phân công trong một giao dịch.


Hình 3.9 Biểu đồ lớp chi tiết chức năng Phân công chấm bài
b. Kịch bản & Biểu đồ tuần tự
Phân công hàng loạt
Phòng khảo thí chọn danh sách bài thi và danh sách giám khảo trên Web Client, rồi nhấn “Phân công”.
Web Client gọi phương thức createBulkAssignments(examId, submissionIds, graderIds) của lớp AssignmentController.
AssignmentController gọi phương thức createBulk(examId, submissionIds, graderIds) của lớp AssignmentService.
AssignmentService gọi phương thức findById(examId) của lớp ExamRepository.
ExamRepository truy vấn bảng exam theo examId.
ExamRepository gọi lớp Exam để tạo đối tượng Exam.
Lớp Exam đóng gói thông tin kỳ thi vào đối tượng Exam.
Lớp Exam trả đối tượng Exam cho ExamRepository.
ExamRepository trả đối tượng Exam cho AssignmentService.
AssignmentService gọi phương thức assertExamActive(exam) của chính nó.
AssignmentService kiểm tra kỳ thi ở trạng thái ACTIVE.
AssignmentService gọi phương thức assertGradersDistinct(graderIds) của chính nó.
AssignmentService kiểm tra danh sách giám khảo không trùng.
AssignmentService gọi phương thức assertGraderCountMatches(exam, graderIds) của chính nó.
AssignmentService kiểm tra khi kỳ thi bật chấm chéo thì số giám khảo bằng graderCount.
[Vòng lặp: mỗi bài thi trong danh sách]
AssignmentService gọi phương thức getStatus(submissionId) của lớp SubmissionClient.
SubmissionClient gọi REST GET tới Submission Service để lấy trạng thái bài thi.
SubmissionClient trả trạng thái bài thi (String) cho AssignmentService.
AssignmentService kiểm tra bài thi ở trạng thái READY_FOR_GRADING và thuộc kỳ thi.
AssignmentService gọi phương thức planAssignments(exam, submissionId, graderIds, index) của chính nó.
AssignmentService chọn giám khảo: bật chấm chéo thì lấy mọi giám khảo, không bật thì lấy graderIds[index mod số giám khảo].
AssignmentService gọi lớp GradingAssignment để tạo bản ghi phân công (assignmentType = BULK, graderId).
GradingAssignment đặt status = ASSIGNED và assignedAt.
GradingAssignment trả đối tượng GradingAssignment cho AssignmentService.
AssignmentService trả List<GradingAssignment> của planAssignments.
[Hết vòng lặp]
AssignmentService gọi phương thức saveAll(assignments) của lớp GradingAssignmentRepository.
GradingAssignmentRepository ghi các bản ghi vào bảng grading_assignment trong một transaction.
GradingAssignmentRepository trả List<GradingAssignment> cho AssignmentService.
[Vòng lặp: mỗi bài thi đã phân công]
AssignmentService gọi phương thức updateStatus(submissionId, READY_FOR_GRADING, GRADING, reasonCode, idempotencyKey) của lớp SubmissionClient.
SubmissionClient gọi REST POST tới Submission Service để đổi trạng thái bài thi.
SubmissionClient báo hoàn tất đổi trạng thái (void) cho AssignmentService.
[Hết vòng lặp]
AssignmentService trả List<GradingAssignment> cho AssignmentController.
AssignmentController trả List<GradingAssignment> cho Web Client.
Web Client hiển thị danh sách phân công đã tạo cho Phòng khảo thí.



Hình 3.10 Biểu đồ tuần tự chức năng Phân công chấm hàng loạt
Phân công lại bài thi chờ phúc khảo
Phòng khảo thí chọn bài thi đang chờ phúc khảo và một giám khảo trên Web Client, rồi nhấn “Phân công”.
Web Client gọi phương thức createSingleReviewAssignment(submissionId, graderId, regrade) của lớp AssignmentController.
AssignmentController gọi phương thức createSingleReview(submissionId, graderId, regrade) của lớp AssignmentService.
AssignmentService gọi phương thức getStatus(submissionId) của lớp SubmissionClient.
SubmissionClient gọi REST GET tới Submission Service để lấy trạng thái bài thi.
SubmissionClient trả trạng thái bài thi (String) cho AssignmentService.
AssignmentService kiểm tra bài thi ở trạng thái REVIEW_REQUIRED.
AssignmentService gọi lớp GradingAssignment để tạo bản ghi phân công (assignmentType = SINGLE_REVIEW, graderId, isRegrade).
GradingAssignment đặt status = ASSIGNED và assignedAt.
GradingAssignment trả đối tượng GradingAssignment cho AssignmentService.
AssignmentService gọi phương thức saveAll(assignments) của lớp GradingAssignmentRepository.
GradingAssignmentRepository ghi bản ghi vào bảng grading_assignment.
GradingAssignmentRepository trả List<GradingAssignment> cho AssignmentService.
AssignmentService gọi phương thức updateStatus(submissionId, REVIEW_REQUIRED, GRADING, reasonCode, idempotencyKey) của lớp SubmissionClient.
SubmissionClient gọi REST POST tới Submission Service để đổi trạng thái bài thi.
SubmissionClient báo hoàn tất đổi trạng thái (void) cho AssignmentService.
AssignmentService trả GradingAssignment cho AssignmentController.
AssignmentController trả GradingAssignment cho Web Client.
Web Client hiển thị kết quả phân công cho Phòng khảo thí.


Hình 3.11 Biểu đồ tuần tự chức năng Phân công chấm phúc khảo
### 3.4.3. Thiết kế chi tiết chức năng Chấm bài
a. Biểu đồ lớp chi tiết
Chức năng Chấm bài (kịch bản 2.3.6) gồm các thao tác của giám khảo: xem danh sách bài được giao, bắt đầu một lượt chấm, mở ngữ cảnh chấm (tệp ẩn danh, câu hỏi, rubric), nhập điểm từng câu và xác nhận lượt chấm. Yêu cầu quan trọng nhất là giám khảo không được tiếp cận danh tính thí sinh.
Lớp thực thể.
GradingAssignment: mã giám khảo, loại phân công, trạng thái.
GradingAttempt: số lượt, cờ chấm lại, trạng thái, tổng điểm, thời điểm xác nhận.
QuestionScore: điểm, ghi chú, cờ cần xem xét.
Question: thứ tự, nội dung, điểm tối đa, câu bắt buộc.
Criterion: nhãn, điểm tối đa.
Rubric: phiên bản, trạng thái, nguồn.
GradingAssignment composition 1–n GradingAttempt; GradingAttempt composition 1–n QuestionScore; Question aggregation 1–n QuestionScore và 1–n Criterion.
Lớp điều khiển. GradingController có năm phương thức tương ứng năm thao tác của giám khảo: listMyAssignments, createAttempt, getContext, saveScore, confirm. Các phương thức trả DTO (AssignmentListDto, AttemptDto, GradingContextDto, QuestionScoreDto) không chứa trường thông tin thí sinh.
Lớp nghiệp vụ. GradingService điều phối nghiệp vụ chấm: listMyAssignments, startAttempt, buildContext, saveScore, confirmAttempt. Mọi phương thức nhận graderId do Gateway cung cấp để chỉ thao tác trên dữ liệu của chính giám khảo. Hai lớp hỗ trợ tách các quy tắc kiểm tra khỏi luồng chính:
AssignmentAuthorizer.assertOwnedByGrader kiểm tra phân công thuộc giám khảo và chưa bị hủy.
ScoreValidator có validateRange (điểm trong [0, điểm tối đa]), validateCriteriaSum (tổng điểm tiêu chí khớp điểm câu) và validateRequiredComplete (đủ các câu bắt buộc trước khi xác nhận).
Lớp tích hợp và truy cập dữ liệu.
SubmissionClient chỉ có getStatus và getAnonymizedAccess, không có phương thức cho tệp gốc, nên giám khảo không có đường truy cập danh tính qua thiết kế này.
ResultReviewClient có notifyAttemptConfirmed (thông báo cho Result/Review Service sau khi xác nhận) và createGraderFlagReview (khi giám khảo báo cáo vấn đề trong lúc chấm).
Năm «Repository» phục vụ đọc phân công, lượt chấm, điểm câu, câu hỏi và rubric. QuestionScoreRepository.upsert cho phép lưu nháp điểm nhiều lần trước khi xác nhận; GradingAttemptRepository.countBySubmissionAndStatus hỗ trợ đếm số lượt chấm đã xác nhận.


Hình 3.12 Biểu đồ lớp chi tiết chức năng Chấm bài
b. Kịch bản & Biểu đồ tuần tự
Giám khảo mở danh sách bài được giao trên Web Client.
Web Client gọi phương thức listMyAssignments() của lớp GradingController.
GradingController gọi phương thức listMyAssignments(graderId) của lớp AssignmentService.
AssignmentService gọi phương thức findByGraderId(graderId) của lớp GradingAssignmentRepository.
GradingAssignmentRepository truy vấn bảng grading_assignment theo grader_id.
GradingAssignmentRepository trả List<GradingAssignment> cho AssignmentService.
AssignmentService gọi phương thức getPseudonyms(submissionIds) của lớp IdentityClient.
IdentityClient gọi REST tới Identity Service để lấy số phách.
IdentityClient trả Map<UUID, String> (mã bài thi và số phách) cho AssignmentService.
AssignmentService gắn số phách vào thuộc tính pseudonym của từng GradingAssignment.
AssignmentService trả List<GradingAssignment> cho GradingController.
GradingController trả List<GradingAssignment> cho Web Client.
Web Client hiển thị danh sách bài (chỉ có số phách) cho Giám khảo.
Giám khảo chọn một bài và bắt đầu chấm.
Web Client gọi phương thức createAttempt(assignmentId) của lớp GradingController.
GradingController gọi phương thức createAttempt(assignmentId, graderId) của lớp GradingService.
GradingService gọi phương thức findByIdAndGraderId(assignmentId, graderId) của lớp GradingAssignmentRepository.
GradingAssignmentRepository truy vấn bảng grading_assignment theo id và grader_id.
GradingAssignmentRepository trả GradingAssignment cho GradingService.
GradingService gọi phương thức assertOwnedByGrader(assignment, graderId) của lớp AssignmentAuthorizer.
AssignmentAuthorizer đối chiếu graderId với chủ sở hữu của assignment.
AssignmentAuthorizer trả kết quả hợp lệ cho GradingService.
GradingService gọi phương thức findActiveByExamId(examId) của lớp RubricRepository.
RubricRepository truy vấn bảng rubric có status ACTIVE theo examId.
RubricRepository trả Rubric cho GradingService.
GradingService gọi phương thức countByAssignmentId(assignmentId) của lớp GradingAttemptRepository.
GradingAttemptRepository đếm số lượt chấm của assignment.
GradingAttemptRepository trả số lượt đã có cho GradingService.
GradingService gọi lớp GradingAttempt để tạo lượt chấm mới (attemptNo, rubricId).
GradingAttempt đóng gói thông tin và đặt status = DRAFT.
GradingAttempt trả đối tượng GradingAttempt cho GradingService.
GradingService gọi phương thức save(attempt) của lớp GradingAttemptRepository.
GradingAttemptRepository ghi bản ghi vào bảng grading_attempt.
GradingAttemptRepository trả GradingAttempt cho GradingService.
GradingService gọi phương thức markInProgress() của lớp GradingAssignment.
GradingAssignment đặt status = IN_PROGRESS.
GradingService gọi phương thức updateStatus(submissionId, READY_FOR_GRADING, GRADING, reasonCode) của lớp SubmissionClient.
SubmissionClient gọi REST tới Submission Service để đổi trạng thái.
SubmissionClient trả trạng thái mới của bài thi (String) cho GradingService.
GradingService trả GradingAttempt cho GradingController.
GradingController trả GradingAttempt cho Web Client.
Web Client gọi phương thức getContext(attemptId) của lớp GradingController.
GradingController gọi phương thức getContext(attemptId, graderId) của lớp GradingService.
GradingService gọi phương thức findById(attemptId) của lớp GradingAttemptRepository.
GradingAttemptRepository truy vấn bảng grading_attempt theo id.
GradingAttemptRepository trả GradingAttempt cho GradingService.
GradingService gọi phương thức getAnonymizedAccess(submissionId) của lớp SubmissionClient.
SubmissionClient gọi REST tới Submission Service để lấy đường dẫn tạm của file ANONYMIZED.
SubmissionClient trả đường dẫn tệp ẩn danh (String) cho GradingService.
GradingService gọi phương thức getPseudonym(submissionId) của lớp IdentityClient.
IdentityClient gọi REST tới Identity Service để lấy số phách.
IdentityClient trả số phách (String) cho GradingService.
GradingService gọi phương thức findByExamId(examId) của lớp QuestionRepository.
QuestionRepository truy vấn bảng question và criterion theo examId.
QuestionRepository trả List<Question> cho GradingService.
GradingService gọi phương thức findById(rubricId) của lớp RubricRepository.
RubricRepository truy vấn bảng rubric theo id.
RubricRepository trả Rubric cho GradingService.
GradingService gắn số phách và đường dẫn tệp ẩn danh vào GradingAttempt.
GradingService trả GradingAttempt cho GradingController.
GradingController đóng gói GradingContextDto (số phách, đường dẫn tệp ẩn danh, câu hỏi, rubric).
GradingController trả GradingContextDto cho Web Client.
Web Client hiển thị PDF ẩn danh, rubric và câu hỏi cho Giám khảo.
[Vòng lặp: mỗi câu hỏi]
Giám khảo nhập điểm và ghi chú cho câu hỏi.
Web Client gọi phương thức saveScore(attemptId, questionId, score) của lớp GradingController.
GradingController gọi phương thức saveScore(attemptId, graderId, questionId, score) của lớp GradingService.
GradingService gọi phương thức findById(attemptId) của lớp GradingAttemptRepository.
GradingAttemptRepository truy vấn bảng grading_attempt theo id.
GradingAttemptRepository trả GradingAttempt cho GradingService.
GradingService gọi phương thức findByExamId(examId) của lớp QuestionRepository.
QuestionRepository truy vấn bảng question và criterion theo examId.
QuestionRepository trả List<Question> cho GradingService.
GradingService gọi phương thức validateRange(score, maxScore) của lớp ScoreValidator.
ScoreValidator kiểm tra 0 ≤ score ≤ maxScore.
ScoreValidator trả kết quả hợp lệ cho GradingService.
GradingService gọi phương thức validateCriteriaSum(criterionScores, questionMax) của lớp ScoreValidator.
ScoreValidator kiểm tra tổng điểm tiêu chí khớp điểm tối đa của câu.
ScoreValidator trả kết quả hợp lệ cho GradingService.
GradingService gọi phương thức upsertScore(questionId, score, note, needsReview) của lớp GradingAttempt.
GradingAttempt tạo mới hoặc cập nhật QuestionScore của câu hỏi.
GradingService gọi phương thức upsert(score) của lớp QuestionScoreRepository.
QuestionScoreRepository ghi bản ghi vào bảng question_score.
QuestionScoreRepository trả QuestionScore cho GradingService.
GradingService trả QuestionScore cho GradingController.
GradingController trả QuestionScore cho Web Client.
Web Client thông báo đã ghi nhận điểm cho Giám khảo
[Hết vòng lặp]
Giám khảo nhấn “Xác nhận”.
Web Client gọi phương thức confirmAttempt(attemptId) của lớp GradingController.
GradingController gọi phương thức confirmAttempt(attemptId, graderId) của lớp GradingService.
GradingService gọi phương thức findById(attemptId) của lớp GradingAttemptRepository.
GradingAttemptRepository truy vấn bảng grading_attempt theo id.
GradingAttemptRepository trả GradingAttempt cho GradingService.
GradingService gọi phương thức findByAttemptId(attemptId) của lớp QuestionScoreRepository.
QuestionScoreRepository truy vấn bảng question_score theo attemptId.
QuestionScoreRepository trả List<QuestionScore> cho GradingService.
GradingService gọi phương thức findByExamId(examId) của lớp QuestionRepository.
QuestionRepository truy vấn bảng question và criterion theo examId.
QuestionRepository trả List<Question> cho GradingService.
GradingService gọi phương thức validateRequiredComplete(attempt, questions) của lớp ScoreValidator.
ScoreValidator kiểm tra mọi câu bắt buộc đã có điểm.
ScoreValidator trả kết quả hợp lệ cho GradingService.
GradingService tính totalScore (BigDecimal).
GradingService gọi phương thức confirm(totalScore) của lớp GradingAttempt.
GradingAttempt đặt status = CONFIRMED, totalScore và confirmedAt.
GradingService gọi phương thức save(attempt) của lớp GradingAttemptRepository.
GradingAttemptRepository cập nhật bản ghi trong bảng grading_attempt.
GradingAttemptRepository trả GradingAttempt (CONFIRMED) cho GradingService.
GradingService gọi phương thức markCompleted() của lớp GradingAssignment.
GradingAssignment đặt status = COMPLETED.
GradingService gọi bất đồng bộ phương thức notifyAttemptConfirmed(submissionId) của lớp ResultReviewClient.
ResultReviewClient gửi thông báo tới Result/Review Service.
GradingService trả GradingAttempt cho GradingController.
GradingController trả GradingAttempt cho Web Client.
Web Client hiển thị xác nhận thành công cho Giám khảo.


Hình 3.13 Biểu đồ tuần tự chức năng Chấm bài
### 3.4.4. Thiết kế chi tiết chức năng Báo cáo vấn đề
a. Biểu đồ lớp chi tiết
Chức năng Báo cáo vấn đề (kịch bản 2.3.7) có hai tình huống: giám khảo chủ động báo cáo (ví dụ bài không đọc được, nghi lộ danh tính), hệ thống tự động phát hiện chênh lệch điểm giữa các giám khảo.
Lớp thực thể. Review gồm mã review, mã bài thi, mã kỳ thi, loại lý do (reasonType: giám khảo báo cáo hoặc chênh lệch điểm), nội dung lý do, trạng thái, loại giải quyết, thời điểm mở và giải quyết.
Lớp điều khiển. Hai controller được tách theo đối tượng gọi. ReviewController phục vụ người dùng qua Gateway (createReview, getReview). InternalReviewController chỉ nhận lời gọi nội bộ giữa các service (onAttemptConfirmed, createFlagFromGrading), nên có thể áp dụng cơ chế xác thực nội bộ khác với API công khai.
Lớp nghiệp vụ. ReviewService có ba phương thức tương ứng ba tình huống: createReview, openScoreDifferenceReview, getReviewDetail. Quy tắc so sánh điểm được tách sang ScoreComparisonService với evaluate và compareAllPairs(totalScores, threshold), vì đây là quy tắc nghiệp vụ độc lập và ngưỡng thay đổi theo cấu hình kỳ thi mà không ảnh hưởng luồng tạo review.
Lớp tích hợp và truy cập dữ liệu.
GradingClient.getGradingSnapshot lấy các lượt chấm đã xác nhận; GradingClient.isAssignedTo kiểm tra giám khảo có được giao bài hay không.
SubmissionClient.updateStatus chuyển bài thi sang trạng thái cần xem xét.
ReviewRepository có save, findById và existsOpenBySubmission để không tạo hai review mở cho cùng một bài.

Hình 3.14 Biểu đồ lớp chi tiết chức năng Báo cáo vấn đề
b. Kịch bản & Biểu đồ tuần tự
GRADER chủ động báo cáo vấn đề
Giám khảo chọn bài đang chấm, nhập lý do và nhấn Báo cáo vấn đề trên Web Client.
Web Client gọi phương thức createReview(submissionId, reasonType, reason) của lớp ReviewController.
ReviewController gọi phương thức createReview(submissionId, userId, reasonType, reason) của lớp ReviewService.
ReviewService kiểm tra reason không trống và reasonType = GRADER_FLAG.
ReviewService gọi phương thức isAssignedTo(submissionId, graderId) của lớp GradingClient.
GradingClient trả kết quả true cho ReviewService.
ReviewService gọi phương thức getGradingSnapshot(submissionId) của lớp GradingClient.
GradingClient trả GradingSnapshotDto (chứa examId) cho ReviewService.
ReviewService gọi phương thức openReview(submissionId, examId, GRADER_FLAG, reason, graderId, GRADING) của chính nó.
ReviewService gọi phương thức existsOpenBySubmission(submissionId) của lớp ReviewRepository.
ReviewRepository trả kết quả false cho ReviewService.
ReviewService gọi lớp Review để tạo đối tượng Review.
Lớp Review đóng gói thông tin vào đối tượng Review.
Lớp Review trả đối tượng Review cho ReviewService.
ReviewService gọi phương thức save(review) của lớp ReviewRepository, với Review{status = OPEN, reasonType = GRADER_FLAG}.
ReviewRepository trả Review cho ReviewService.
ReviewService gọi phương thức updateStatus(submissionId, GRADING, REVIEW_REQUIRED, GRADER_FLAG) của lớp SubmissionClient.
SubmissionClient gọi REST POST tới Submission Service để đổi trạng thái bài thi.
SubmissionClient báo hoàn tất đổi trạng thái (void) cho ReviewService.
ReviewService trả Review cho ReviewController.
ReviewController trả Review cho Web Client.
Web Client thông báo đã báo cáo vấn đề, bài thi chuyển sang REVIEW_REQUIRED, cho Giám khảo.


Hình 3.15 Biểu đồ tuần tự chức năng Báo cáo vấn đề - Giám khảo báo cáo vấn đề
Hệ thống tự động phát hiện (SCORE_DIFFERENCE)
ResultReviewClient (của Exam & Grading Service, được GradingService gọi sau khi một lượt chấm CONFIRMED) gọi phương thức onAttemptConfirmed(submissionId) của lớp InternalReviewController.
InternalReviewController gọi phương thức evaluateAfterAttemptConfirmed(submissionId) của lớp ReviewService.
ReviewService gọi phương thức getGradingSnapshot(submissionId) của lớp GradingClient.
GradingClient gọi REST GET /internal/v1/submissions/{id}/grading-snapshot tới Exam & Grading Service (service credential).
GradingClient trả GradingSnapshotDto cho ReviewService.
ReviewService gọi phương thức evaluate(gradingSnapshot) của lớp ScoreComparisonService.
ScoreComparisonService gọi phương thức compareAllPairs(totalScores, threshold) để so sánh mọi cặp tổng điểm với threshold.
ScoreComparisonService trả true (có cặp vượt ngưỡng) cho ReviewService.
ReviewService gọi phương thức openReview(submissionId, examId, SCORE_DIFFERENCE, reason, openedBy, GRADING) của chính nó, với openedBy là SYSTEM.
ReviewService gọi phương thức existsOpenBySubmission(submissionId) của lớp ReviewRepository.
ReviewRepository truy vấn bảng review có status OPEN theo submission_id.
ReviewRepository trả kết quả “chưa có Review OPEN” (false) cho ReviewService.
ReviewService gọi lớp Review để tạo đối tượng Review mới (reasonType SCORE_DIFFERENCE).
Lớp Review đóng gói thông tin, đặt status = OPEN và openedAt.
Lớp Review trả đối tượng Review cho ReviewService.
ReviewService gọi phương thức save(review) của lớp ReviewRepository.
ReviewRepository ghi bản ghi vào bảng review.
ReviewRepository trả Review cho ReviewService.
ReviewService gọi phương thức updateStatus(submissionId, GRADING, REVIEW_REQUIRED, SCORE_DIFFERENCE) của lớp SubmissionClient.
SubmissionClient gọi REST POST /internal/v1/submissions/{id}/status tới Submission Service.
SubmissionClient báo hoàn tất đổi trạng thái sang REVIEW_REQUIRED (void) cho ReviewService.
ReviewService báo hoàn tất xử lý (void) cho InternalReviewController.
InternalReviewController trả 200 OK cho ResultReviewClient.


Hình 3.16 Biểu đồ tuần tự chức năng Báo cáo vấn đề - Hệ thống phát hiện vấn đề
### 3.4.5. Thiết kế chi tiết chức năng Quyết định bất đồng chuyên môn
a. Biểu đồ lớp chi tiết
Chức năng này (kịch bản 2.3.8) cho phép Hội đồng chấm thi xem hồ sơ review ở dạng ẩn danh và ra quyết định điểm cuối khi các giám khảo bất đồng. Thiết kế phải bảo đảm ba điều: Hội đồng không thấy danh tính thí sinh hay giám khảo, chỉ Hội đồng được quyết định, và điểm quyết định nằm trong thang điểm kỳ thi.
Lớp thực thể.
Review giữ các thuộc tính liên quan đến quyết định (loại lý do, lý do, trạng thái, loại giải quyết).
CouncilDecision gồm điểm cuối, nguồn quyết định (COUNCIL), lý do, người quyết định, thời điểm quyết định.
Quan hệ aggregation 1 – 0..1: một review có tối đa một quyết định, và review còn mở thì chưa có quyết định.
Lớp điều khiển. ReviewController có listOpenReviews và getReview, phục vụ việc xem hồ sơ. CouncilDecisionController.decide nhận finalScore và reason để ra quyết định. Việc tách hai controller phản ánh hai quyền khác nhau: xem hồ sơ và ra quyết định.
Lớp nghiệp vụ.
ReviewService (listOpenReviews, getReviewDetail) dựng hồ sơ ẩn danh: ẩn mã giám khảo, gán nhãn GK1, GK2 cho các lượt chấm, chỉ lấy tệp ẩn danh.
CouncilDecisionService.decide(reviewId, finalScore, reason, councilUserId) thực hiện giao dịch ghi quyết định. Hai phương thức private thể hiện hai điều kiện bắt buộc: assertCouncilAuthority (người dùng thuộc Hội đồng, review thuộc diện bất đồng chuyên môn, lý do không phải ẩn danh) và assertScoreInScale (điểm nằm trong thang điểm kỳ thi).
Lớp tích hợp và truy cập dữ liệu.
GradingClient.getGradingSnapshot lấy dữ liệu hồ sơ; GradingClient.getExamScale lấy thang điểm để kiểm tra.
SubmissionClient.getFileAccess(submissionId, ANONYMIZED) chỉ cấp tệp ẩn danh, nên Hội đồng không có đường truy cập tệp gốc.
ReviewRepository có findById, findOpen, save; CouncilDecisionRepository có save và findByReviewId.


Hình 3.17 Biểu đồ lớp chi tiết chức năng Quyết định bất đồng chuyên môn
b. Kịch bản & Biểu đồ tuần tự
Hội đồng mở danh sách review đang chờ xử lý trên Web Client.
Web Client gọi phương thức listOpenReviews() của lớp ReviewController.
ReviewController gọi phương thức listOpenReviews(user) của lớp ReviewService.
ReviewService gọi phương thức findOpen() của lớp ReviewRepository.
ReviewRepository truy vấn bảng review có status OPEN.
ReviewRepository gọi lớp Review để tạo đối tượng Review
Lớp Review đóng gói đối tượng Review
Lớp Review trả đối tượng Review cho ReviewRepository
ReviewRepository trả List<Review> cho ReviewService.
ReviewService trả List<Review> cho ReviewController.
ReviewController trả List<Review> cho Web Client.
Web Client hiển thị danh sách review cho COUNCIL.
COUNCIL chọn một review cần xem.
Web Client gọi phương thức getReview(reviewId) của lớp ReviewController.
ReviewController gọi phương thức getReviewDetail(reviewId, user) của lớp ReviewService.
ReviewService gọi phương thức findById(reviewId) của lớp ReviewRepository.
ReviewRepository truy vấn bảng review theo id.
ReviewRepository gọi lớp Review để tạo đối tượng Review
Lớp Review đóng gói đối tượng Review
Lớp Review trả đối tượng Review cho ReviewRepository
ReviewRepository trả Review cho ReviewService.
ReviewService gọi phương thức assertCouncilRole(user) của chính nó để kiểm tra người dùng có vai trò COUNCIL.
ReviewService gọi phương thức getGradingSnapshot(submissionId) của lớp GradingClient.
GradingClient gọi REST GET /internal/v1/submissions/{id}/grading-snapshot tới Exam & Grading Service.
GradingClient trả GradingSnapshotDto cho ReviewService.
ReviewService gọi phương thức getAnonymizedAccess(submissionId) của lớp SubmissionClient.
SubmissionClient gọi REST tới Submission Service để lấy quyền truy cập file ANONYMIZED.
SubmissionClient trả đường dẫn tạm của tệp ẩn danh (String) cho ReviewService.
ReviewService gắn các lượt chấm (bỏ graderId, đánh dấu theo thứ tự GK1, GK2) và đường dẫn tệp ẩn danh vào Review.
ReviewService trả Review cho ReviewController.
ReviewController trả Review cho Web Client.
Web Client hiển thị PDF ẩn danh, điểm GK1/GK2 và lý do review cho COUNCIL.
COUNCIL nhập finalScore và reason.
Web Client gọi phương thức decide(reviewId, finalScore, reason) của lớp CouncilDecisionController.
CouncilDecisionController gọi phương thức decide(reviewId, finalScore, reason, user) của lớp CouncilDecisionService.
CouncilDecisionService gọi phương thức findById(reviewId) của lớp ReviewRepository.
ReviewRepository truy vấn bảng review theo id.
ReviewRepository gọi lớp Review để tạo đối tượng Review
Lớp Review đóng gói đối tượng Review
Lớp Review trả đối tượng Review cho ReviewRepository
ReviewRepository trả Review cho CouncilDecisionService.
CouncilDecisionService gọi phương thức assertCouncilAuthority(review, user) của chính nó (kiểm tra COUNCIL, bất đồng chuyên môn, reasonType khác ANONYMIZATION).
CouncilDecisionService gọi phương thức getExamScale(examId) của lớp GradingClient.
GradingClient gọi REST tới Exam & Grading Service để lấy thang điểm kỳ thi.
GradingClient trả scale (BigDecimal) cho CouncilDecisionService.
CouncilDecisionService gọi phương thức assertScoreInScale(finalScore, examId) của chính nó.
CouncilDecisionService gọi lớp CouncilDecision để tạo đối tượng CouncilDecision (reviewId, finalScore, reason, decidedBy).
CouncilDecision đóng gói thông tin, đặt decisionSource = COUNCIL và decidedAt.
CouncilDecision trả đối tượng CouncilDecision cho CouncilDecisionService.
CouncilDecisionService gọi phương thức save(decision) của lớp CouncilDecisionRepository.
CouncilDecisionRepository ghi bản ghi vào bảng council_decision.
CouncilDecisionRepository trả CouncilDecision cho CouncilDecisionService.
CouncilDecisionService gọi phương thức resolve(COUNCIL_DECISION) của lớp Review.
Review đặt status = RESOLVED, resolutionType và resolvedAt.
Review báo hoàn tất cập nhật (void) cho CouncilDecisionService.
CouncilDecisionService gọi phương thức save(review) của lớp ReviewRepository.
ReviewRepository cập nhật bản ghi trong bảng review.
ReviewRepository trả Review cho CouncilDecisionService.
CouncilDecisionService gọi phương thức updateStatus(submissionId, REVIEW_REQUIRED, COMPLETED, REVIEW_RESOLVED) của lớp SubmissionClient.
SubmissionClient gọi REST POST /internal/v1/submissions/{id}/status tới Submission Service.
SubmissionClient báo hoàn tất đổi trạng thái sang COMPLETED (void) cho CouncilDecisionService.
CouncilDecisionService trả CouncilDecision cho CouncilDecisionController.
CouncilDecisionController trả CouncilDecision cho Web Client.
Web Client hiển thị quyết định đã được ghi nhận cho COUNCIL.


Hình 3.18 Biểu đồ tuần tự chức năng Quyết định bất đồng chuyên môn
### 3.4.6. Thiết kế chi tiết chức năng Ghép phách
a. Biểu đồ lớp chi tiết
Chức năng Ghép phách là bước cuối: kiểm tra điều kiện chốt, tính điểm cuối cùng, ghép số phách với danh tính thí sinh, lưu kết quả bất biến và đặt hạn lưu trữ dữ liệu chi tiết.
Lớp thực thể.
FinalResult lưu bản chụp đầy đủ tại thời điểm chốt: định danh và số báo danh thí sinh, tên kỳ thi, môn, điểm cuối, nguồn điểm, thời điểm chốt, hạn lưu trữ, trạng thái xóa dữ liệu. Dữ liệu được sao chép thành bản ghi bất biến để kết quả vẫn đọc được khi dữ liệu chi tiết bị xóa.
PurgeReceipt gồm service, trạng thái, thời điểm hoàn tất, là biên nhận xóa dữ liệu của từng service. FinalResult quan hệ composition 1–n với PurgeReceipt.
Lớp điều khiển. FinalizationController.finalize là điểm vào duy nhất, dành cho Phòng khảo thí.
Lớp nghiệp vụ.
FinalizationService.finalize(submissionId, user) điều phối quy trình chốt. Ba phương thức private tương ứng ba điều kiện nghiệp vụ: assertNoOpenReview, assertEnoughConfirmedAttempts, computeRetentionDeadline (một năm kể từ lúc chốt).
ScoreCalculationService.calculate(snapshot, councilDecision) tính điểm cuối theo một trong ba nguồn: singleGrader (một giám khảo), crossGradingMean (trung bình các lượt chấm chéo trong ngưỡng), hoặc điểm theo quyết định Hội đồng nếu có. Kết quả được làm tròn bằng roundHalfUp2 (HALF_UP, 2 chữ số thập phân). Việc tách lớp này giúp quy tắc tính điểm thay đổi mà không ảnh hưởng luồng chốt.
Lớp tích hợp và truy cập dữ liệu.
SubmissionClient (getStatus, markFinalized), GradingClient (getGradingSnapshot, getExamCore) và IdentityClient.getIdentity. Đây là điểm duy nhất trong thiết kế được phép lấy danh tính thí sinh từ số phách.
FinalResultRepository có findBySubmissionId (để chốt lại không tạo kết quả trùng) và save.
ReviewRepository.existsOpenBySubmission và CouncilDecisionRepository.findLatestBySubmission hỗ trợ kiểm tra điều kiện và xác định nguồn điểm.


Hình 3.19 Biểu đồ lớp chi tiết chức năng ghép phách
b. Kịch bản & Biểu đồ tuần tự
Phòng khảo thí chọn chốt kết quả trên Web Client.
Web Client gọi phương thức finalize(submissionId) của lớp FinalizationController.
FinalizationController gọi phương thức finalize(submissionId, user) của lớp FinalizationService.
FinalizationService gọi phương thức assertExamOffice(user) của chính nó.
FinalizationService gọi phương thức findBySubmissionId(submissionId) của lớp FinalResultRepository.
FinalResultRepository truy vấn bảng final_result theo submission_id.
FinalResultRepository trả null (chưa có kết quả chốt) cho FinalizationService.
FinalizationService gọi phương thức getStatus(submissionId) của lớp SubmissionClient.
SubmissionClient gọi REST GET /internal/v1/submissions/{id} tới Submission Service.
SubmissionClient trả trạng thái bài thi (String) cho FinalizationService.
FinalizationService gọi phương thức assertFinalizable(status) của chính nó.
FinalizationService gọi phương thức existsOpenBySubmission(submissionId) của lớp ReviewRepository.
ReviewRepository truy vấn bảng review có status OPEN theo submission_id.
ReviewRepository trả false cho FinalizationService.
FinalizationService gọi phương thức assertNoOpenReview(hasOpenReview) của chính nó.
FinalizationService gọi phương thức getGradingSnapshot(submissionId) của lớp GradingClient.
GradingClient gọi REST GET /internal/v1/submissions/{id}/grading-snapshot tới Exam & Grading Service.
GradingClient trả GradingSnapshotDto cho FinalizationService.
FinalizationService gọi phương thức assertEnoughConfirmedAttempts(snapshot) của chính nó.
FinalizationService gọi phương thức findLatestBySubmission(submissionId) của lớp CouncilDecisionRepository.
CouncilDecisionRepository truy vấn bảng council_decision theo submission.
CouncilDecisionRepository trả null (không có quyết định Hội đồng) cho FinalizationService.
FinalizationService gọi phương thức calculate(snapshot, councilDecision) của lớp ScoreCalculationService.
ScoreCalculationService gọi phương thức crossGradingMean(attempts) của chính nó.
ScoreCalculationService gọi phương thức roundHalfUp2(value) của chính nó.
ScoreCalculationService trả điểm cuối (BigDecimal) cho FinalizationService.
FinalizationService gọi phương thức resolveDecisionSource(snapshot, councilDecision) của chính nó để xác định nguồn quyết định (CROSS_GRADING khi chấm chéo và không có quyết định Hội đồng).
FinalizationService gọi phương thức getIdentity(submissionId) của lớp IdentityClient.
IdentityClient gọi REST GET /internal/v1/submissions/{id}/identity tới Identity Service.
IdentityClient trả IdentityDto cho FinalizationService.
FinalizationService gọi phương thức getExamCore(examId) của lớp GradingClient.
GradingClient gọi REST GET /internal/v1/exams/{examId}/core tới Exam & Grading Service.
GradingClient trả ExamCoreDto cho FinalizationService.
FinalizationService gọi phương thức computeRetentionDeadline(finalizedAt) của chính nó, với finalizedAt là thời điểm hiện tại.
FinalizationService gọi lớp FinalResult để tạo kết quả chốt từ danh tính, thông tin kỳ thi, điểm cuối và nguồn quyết định.
FinalResult đóng gói thông tin và đặt purgeStatus = PENDING.
FinalResult trả đối tượng FinalResult cho FinalizationService.
FinalizationService gọi phương thức save(result) của lớp FinalResultRepository.
FinalResultRepository ghi bản ghi vào bảng final_result (ràng buộc UNIQUE submission_id).
FinalResultRepository trả FinalResult cho FinalizationService.
FinalizationService gọi phương thức markFinalized(submissionId, finalizedAt, retentionDeadline) của lớp SubmissionClient.
SubmissionClient gọi REST POST /internal/v1/submissions/{id}/finalize tới Submission Service.
SubmissionClient báo hoàn tất chuyển trạng thái sang FINALIZED (void) cho FinalizationService.
FinalizationService trả FinalResult cho FinalizationController.
FinalizationController trả FinalResult cho Web Client.
Web Client hiển thị thông báo chốt điểm thành công cho Phòng khảo thí.


Hình 3.20 Biểu đồ tuần tự chức năng Ghép phách

## 3.5. Kết luận chương III
Chương III đã thiết kế chi tiết hệ thống và sáu chức năng cốt lõi của hệ thống bằng biểu đồ lớp, kịch bản và biểu đồ tuần tự, trong đó các yêu cầu về ẩn danh, xử lý bất đồng bộ, nhất quán trạng thái và tính chính xác của điểm số được thể hiện cụ thể trong từng lớp và phương thức. Đây là cơ sở để cài đặt hệ thống, sẽ được trình bày ở Chương IV.
# CHƯƠNG IV: CÀI ĐẶT HỆ THỐNG
Chương IV sẽ trình bày yêu cầu về phần mềm, phần cứng để cài đặt hệ thống cũng như giao diện của ứng dụng.
## 4.1. Các yêu cầu về cài đặt hệ thống
### 4.1.1. Yêu cầu phần cứng
- Môi trường triển khai: Hệ điều hành window 10, 11.
- RAM: lớn hơn 2GB
### 4.1.2. Yêu cầu phần mềm
- Java 21 LTS
- Spring Boot 3.x
- React 19
- PostgreSQL 16
- RabbitMQ 4.x
- Apache PDFBox 3.x
- Apache POI 5.x
- Docker + Docker Compose v2
## 4.2. Giao diện ứng dụng
- Giao diện Kỳ thi:

Hình 4.1 Giao diện kỳ thi
- Giao diện Tạo kỳ thi mới:

Hình 4.2 Giao diện Tạo kỳ thi mới
- Giao diện Phân công chấm bài:

Hình 4.3 Giao diện phân công chấm bài
-Giao diện màn hình chính của Giám khảo:

Hình 4.4 Giao diện màn hình chính của Giám khảo
- Giao diện màn hình bài làm được phân công chấm

Hình 4.5 Giao diện màn hình bài làm được phân công chấm



- Giao diện Chấm bài:

Hình 4.6 Giao diện chấm bài
- Giao diện báo cáo vấn đề:

- Giao diện Vấn đề:

Hình 4.7 Giao diện Vấn đề

## 4.3. Kết luận chương IV
Chương này đã trình bày được về môi trường cài đặt hệ thống cũng như trình bày các giao diện, chức năng, các dịch vụ của hệ thống số hóa và quản lý chấm bài thi tự luận trực tuyến theo kiến trúc hướng dịch vụ.

# KẾT LUẬN
1. Kết quả đạt được
Đồ án đã trình bày và xây dựng được các nội dung chính sau:
Giới thiệu tổng quan về bài toán số hóa và quản lý chấm bài thi tự luận trực tuyến.
Xây dựng kiến trúc Microservices cho hệ thống, bao gồm các dịch vụ quản lý định danh, bài nộp, kỳ thi và chấm điểm, kết quả và review.
Xây dựng chức năng tiếp nhận bài thi PDF, kiểm tra bài thi, lưu trữ tệp, sinh số phách và ẩn danh hóa bài làm.
Xây dựng các chức năng quản lý kỳ thi, rubric, câu hỏi, phân công bài thi cho giám khảo, lưu kết quả chấm theo từng câu hỏi và xuất kết quả.
Trong quá trình thực hiện đề tài, nhóm đã tích lũy được thêm kiến thức và kinh nghiệm về phát triển hệ thống theo kiến trúc Microservices, xây dựng REST API, xử lý giao tiếp giữa các service, quản lý cơ sở dữ liệu, lưu trữ tệp, xử lý hàng đợi thông điệp và triển khai các cơ chế bảo mật cơ bản cho hệ thống.
2. Ưu và nhược điểm
a) Ưu điểm
Đồ án đã trình bày được các kiến thức tổng quan về quy trình chấm bài thi tự luận, ẩn danh hóa bài thi và kiến trúc Microservices.
Kiến trúc hệ thống được chia thành các service theo từng nhóm nghiệp vụ, giúp mã nguồn có cấu trúc rõ ràng và thuận lợi cho việc mở rộng.
Hệ thống có sử dụng cơ chế xử lý bất đồng bộ cho các tác vụ nặng, giúp giảm thời gian chờ của người dùng.
b) Nhược điểm.
Một số kiểm tra quyền truy cập cần được gắn chặt hơn với người dùng đăng nhập thay vì sử dụng dữ liệu truyền trực tiếp từ API.
Giao diện người dùng mới ở mức minh họa, chưa hoàn thiện về trải nghiệm người dùng và các chức năng hỗ trợ.
Việc kiểm thử tích hợp giữa các service, cơ sở dữ liệu, RabbitMQ và MinIO cần được mở rộng hơn để đánh giá tính ổn định của hệ thống khi triển khai thực tế.
3. Hướng phát triển
Trong tương lai, nhóm đề xuất một số hướng phát triển như sau:
Tăng cường phân quyền, kiểm soát truy cập và lưu vết hoạt động của người dùng trong hệ thống.
Hoàn thiện giao diện người dùng theo hướng trực quan, thân thiện và hỗ trợ tốt hơn cho Phòng khảo thí, Giám khảo và Hội đồng chấm thi.
Bổ sung dashboard thống kê tiến độ xử lý bài thi, số lượng bài đã chấm, các bài cần review và kết quả chấm.
Mở rộng kiểm thử tích hợp, kiểm thử tải và tối ưu hiệu năng khi hệ thống có nhiều người dùng truy cập đồng thời.
Nghiên cứu tích hợp OCR để hỗ trợ đọc nội dung từ bài thi scan và áp dụng trí tuệ nhân tạo vào việc hỗ trợ phân tích, thống kê kết quả chấm.



# TÀI LIỆU THAM KHẢO

| [1] | J. M. Malouff and E. B. Thorsteinsson, "Bias in grading: A meta-analysis of experimental research findings," Australian Journal of Education, vol. 60, no. 3, pp. 245-256, 2016. |
| --- | --- |
| [2] | Bộ Giáo dục và Đào tạo, "Thông tư số 24/2024/TT-BGDĐT ngày 24/12/2024 ban hành Quy chế thi tốt nghiệp trung học phổ thông," 24 Dec. 2024. [Online]. Available: https://caselaw.vn/van-ban-phap-luat/412205-thong-tu-so-24-2024-tt-bgddt-ngay-24-12-2024-cua-bo-truong-bo-giao-duc-va-dao-tao-ve-quy-che-thi-tot-nghiep-trung-hoc-pho-thong. [Accessed 12 Oct. 2026]. |
| [3] | R. Giustolisi, "Design and Analysis of Secure Exam Protocols," Université du Luxembourg, 2015. |
| [4] | K. Lin, "A Berkeley View of Teaching CS at Scale," EECS Department, University of California, Berkeley, 2019. |
| [5] | BetterExaminations, "Exam Marking & Grading," [Online]. Available: https://www.betterexaminations.com/platform/marking-and-grading/. [Accessed 21 Oct. 2026]. |
| [6] | TAO Testing, "Online Manual Scoring," [Online]. Available: https://www.taotesting.com/manual-scoring/. [Accessed 21 Oct. 2026]. |
| [7] | A. Chakraborty, J. Jindal and S. Nath, "Removing Bias and Incentivizing Precision in Peer-grading," 2021. |
| [8] | F. Sousa, T. Alves, S. Gama, J. Jorge and D. Gonçalves, "Impact of Social Relationships on Peer Assessment in E-Learning," University of Lisbon, INESC-ID, Lisbon, 2024. |
| [9] | Thương hiệu Giáo Dục, "Các bước nhập điểm thi tự luận, trác nghiệm bằng phần mềm hỗ trợ chấm thi," 04 Jul. 2019. [Online]. Available: https://thuonghieucongluan.com.vn/cac-buoc-nhap-diem-thi-tu-luan-trac-nghiem-bang-phan-mem-ho-tro-cham-thi-a77828.html. [Accessed 21 Oct. 2026]. |
| [10] | H. Hồng, "Bài thi tốt nghiệp THPT 2025 được chấm như thế nào?," 26 Dec. 2024. [Online]. Available: https://dantri.com.vn/giao-duc/bai-thi-tot-nghiep-thpt-2025-duoc-cham-nhu-the-nao-20241226142901820.htm. [Accessed 21 Oct. 2026]. |
| [11] | European Parliament and Council, "Regulation (EU) 2016/679 (General Data Protection Regulation)," Official Journal of the European Union, 2016. |
| [12] | ENISA, "Pseudonymisation techniques and best practices," ENISA, 2019. |
| [13] | A. Jonsson and G. Svingby, "The use of scoring rubrics: Reliability, validity and educational consequences," Educational Research Review, vol. 2, no. 2, pp. 130-144, 2007. |
| [14] | K. A. Hallgren, "Computing inter-rater reliability for observational data: An overview and tutorial," Tutorials in Quantitative Methods for Psychology, vol. 8, no. 1, pp. 23-34, 2012. |
| [15] | J. Lewis and M. Fowler, "Microservices: a definition of this new architectural term," 2014. [Online]. Available: https://martinfowler.com/articles/microservices.html. [Accessed 12 Oct. 2026]. |
| [16] | C. Richardson, "Pattern: Database per service," [Online]. Available: https://microservices.io/patterns/data/database-per-service.html. [Accessed 21 Oct. 2026]. |
| [17] | S. Newman, Building Microservices, 2nd ed., Sebastopol, CA: O’Reilly Media, 2021. |
| [18] | G. Hohpe and B. Woolf, Enterprise Integration Patterns: Designing, Building, and Deploying Messaging Solutions, Boston: Addison-Wesley, 2003. |
| [19] | Oracle, "The Java Language Specification," [Online]. Available: https://docs.oracle.com/javase/specs/. [Accessed 21 Oct. 2026]. |
| [20] | Broadcom, "Spring Framework Reference: Overview," [Online]. Available: https://docs.spring.io/spring-framework/reference/overview.html. [Accessed 21 Oct. 2026]. |
| [21] | Broadcom, "Spring Boot Reference Documentation," [Online]. Available: https://docs.spring.io/spring-boot/. [Accessed 21 Oct. 2026]. |
| [22] | Meta Platform, "React Documentation," [Online]. Available: https://react.dev/. [Accessed 21 Oct. 2026]. |
| [23] | Microsoft, "TypeScript Documentation," [Online]. Available: https://www.typescriptlang.org/docs/. [Accessed 21 Oct. 2026]. |
| [24] | VoidZero, "Getting Started \| Vite," [Online]. Available: https://vite.dev/guide/. [Accessed 21 Oct. 2026]. |
| [25] | M. Stonebraker and L. A. Rowe, "The design of POSTGRES," ACM SIGMOD Record, vol. 15, no. 2, pp. 340-355, 1986. |
| [26] | The PostgreSQL Global Development Group, "PostgreSQL Documentation: A Brief History of PostgreSQL," [Online]. Available: https://www.postgresql.org/docs/current/history.html. [Accessed 21 Oct. 2026]. |
| [27] | AWS, "What is Amazon S3?," [Online]. Available: https://docs.aws.amazon.com/AmazonS3/latest/userguide/Welcome.html. [Accessed 21 Oct. 2026]. |
| [28] | MinIO, "MinIO Object Storage Documentation," [Online]. Available: https://min.io/docs/minio/linux/index.html. [Accessed 21 Oct. 2026]. |
| [29] | Broadcom, "Launch of RabbitMQ Open Source Enterprise Messaging," [Online]. Available: https://www.rabbitmq.com/resources/RabbitMQ_PressRelease_080207.pdf. [Accessed 21 Oct. 2026]. |
| [30] | Broadcom, "RabbitMQ Documentation," [Online]. Available: https://www.rabbitmq.com/docs. [Accessed 21 Oct. 2026]. |
| [31] | Apache, "Apache PDFBox® - A Java PDF Library," [Online]. Available: https://pdfbox.apache.org. [Accessed 21 Oct. 2026]. |
| [32] | Apache, "PDFBox Project Incubation Status," [Online]. Available: https://incubator.apache.org/projects/pdfbox.html. [Accessed 21 Oct. 2026]. |
| [33] | Apache, "Apache POI™ - the Java API for Microsoft Documents," [Online]. Available: https://poi.apache.org. [Accessed 21 Oct. 2026]. |
| [34] | D. Merkel, "Docker: Lightweight Linux containers for consistent development and deployment," Linux Journal, no. 239, 2014. |
| [35] | Docker, "Docker Compose," [Online]. Available: https://docs.docker.com/compose/. [Accessed 21 Oct. 2026]. |
| [36] | WHATWG, "HTML Living Standard: Server-sent events," [Online]. Available: https://html.spec.whatwg.org/multipage/server-sent-events.html. [Accessed 21 Oct. 2026]. |



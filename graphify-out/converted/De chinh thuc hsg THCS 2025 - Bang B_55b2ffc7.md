<!-- converted from De chinh thuc hsg THCS 2025 - Bang B.docx -->

| SỞ GIÁO DỤC VÀ ĐÀO TẠO TỈNH QUẢNG NINH ĐỀ THI CHÍNH THỨC | KỲ THI CHỌN HỌC SINH GIỎI CẤP TỈNH THCS NĂM 2025 Môn thi: TIN HỌC - Bảng B Ngày thi: 06/3/2025 Thời gian làm bài: 150 phút, không kể thời gian giao đề (Đề thi này có 03 trang) |
| --- | --- |
TỔNG QUAN ĐỀ THI
| Bài | Tên bài | Tệp chương trình | Tệp dữ liệu | Tệp kết quả | Bộ nhớ (MB) | Thời gian (giây) | Điểm |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Oẳn tù tì | rsp.* | rsp.inp | rsp.out | 1024 | 1 | 6 |
| 2 | Ước chung đặc biệt | div.* | div.inp | div.out | 1024 | 1 | 6 |
| 3 | Khung tranh | fra.* | fra.inp | fra.out | 1024 | 1 | 5 |
| 4 | Dãy số bitonic | bit.* | bit.inp | bit.out | 1024 | 1 | 3 |
Dấu * được thay thế bởi cpp hoặc py tương ứng với ngôn ngữ lập trình C++ hoặc Python.
Hãy lập trình giải các bài toán sau:
Bài 1. Oẳn tù tì (6 điểm)
Trò chơi oẳn tù tì là một trò chơi dân gian phổ biến, thường chơi khi hai người đối diện nhau. Mỗi người sẽ đưa ra một trong ba hình dạng của bàn tay như sau:
- Búa - thể hiện bằng cách cả bàn tay nắm chặt lại;
- Kéo - thể hiện bằng cách ngón trỏ và ngón giữa tạo thành hình chữ V;
- Bao - thể hiện bằng cách cả bàn tay xòe ra.
Người chơi sẽ đồng loạt đưa ra một trong ba lựa chọn và so sánh với đối thủ. Nếu hai người chọn giống nhau thì hòa, còn nếu khác nhau thì sẽ có người thắng và người thua: Búa thắng Kéo (vì búa đập kéo), Kéo thắng Bao (vì kéo cắt bao), Bao thắng Búa (vì bao bọc búa).
Hai bạn An và Bình sẽ chơi  lần. Tuy nhiên, trước đó An đã tìm thấy một ghi chú cho biết Bình sẽ lựa chọn gì trong các lần chơi. Bạn hãy xác định số lần chơi tối đa mà An có thể thắng, nếu anh ta không được phép đưa ra cùng một lựa chọn trong hai lần liên tiếp.
Dữ liệu: Vào từ tệp rsp.inp. Dòng đầu tiên chứa một số nguyên   là số lần chơi. Dòng thứ hai chứa hai chứa một xâu  độ dài , trong đó kí tự (viết hoa) thứ  là ‘R’ hoặc ‘S’ hoặc ‘P’ biểu thị trong lần chơi thứ , Bình ra Búa hoặc Kéo hoặc Bao tương ứng.
Kết quả: Ghi ra tệp rsp.out một số nguyên là số lần chơi tối đa mà An có thể thắng, nếu anh ta không được phép đưa ra cùng một lựa chọn trong hai lần liên tiếp.
Ví dụ:
| rsp.inp | rsp.out |
| --- | --- |
| 5 RPRRS | 4 |
Trong ví dụ trên, An có thể đưa ra PSPSR và anh ta thắng ở lần chơi thứ nhất, thứ hai, thứ ba, thứ năm và thua ở lần chơi thứ tư.
Ràng buộc:
- Có 30% số test ứng với 30% số điểm thỏa mãn: Xâu  không chứa hai kí tự liên tiếp giống nhau;
- 30% số test khác ứng với 30% số điểm thỏa mãn: ;
- 40% số test còn lại ứng với 40% số điểm: Không có thêm ràng buộc nào.
Bài 2. Ước chung đặc biệt (6 điểm)
Cho  số nguyên dương . Hãy tìm một số nguyên dương  là ước của  và  cũng là ước của , sao cho tổng các chữ số của  lớn nhất. Trong trường hợp có nhiều số  thoả mãn thì đưa ra số lớn nhất trong các số đó.
Dữ liệu: Vào từ tệp div.inp gồm  số nguyên  .
Kết quả: Ghi ra tệp div.out số nguyên dương  cần tìm.
| div.inp | div.out |
| --- | --- |
| 36 24 | 6 |
| 720 960 | 48 |
Ràng buộc:
- Có 40% số test ứng với 40% số điểm thỏa mãn: ;
- 30% số test khác ứng với 30% số điểm thỏa mãn: ;
- 30% số test còn lại ứng với 30% số điểm: Không có thêm ràng buộc nào.
Bài 3. Khung tranh (5 điểm)
An có  thanh gỗ có chiều dài  và  thanh gỗ có chiều dài . Các thanh gỗ có thể được nối với nhau bằng cách xếp chúng thẳng hàng hoặc vuông góc.
An muốn lắp ráp một khung hình chữ nhật từ các thanh gỗ này, để sau đó anh có thể đặt một tờ giấy vào khung này và vẽ một phong cảnh thật đẹp tặng cho mẹ mình nhân dịp Ngày Quốc tế Phụ nữ.
Hơn nữa An nghĩ rằng diện tích khung hình chữ nhật càng lớn thì món quà sẽ càng có ý nghĩa. Vì vậy, điều quan trọng là anh ta phải xác định diện tích tối đa của khung hình chữ nhật có thể được ghép từ các thanh gỗ có sẵn.
Dữ liệu: Vào từ tệp fra.inp. Dòng đầu tiên chứa số nguyên   là số thanh gỗ có chiều dài . Dòng thứ hai chứa số nguyên   là số thanh gỗ có chiều dài .
Kết quả: Ghi ra tệp fra.out một số nguyên là diện tích tối đa của khung hình chữ nhật có thể được tạo thành từ các thanh gỗ có sẵn. Nếu không thể tạo thành bất kỳ khung hình chữ nhật nào từ các thanh gỗ có sẵn thì in ra số .
Ví dụ:
| fra.inp | fra.out |
| --- | --- |
| 5 0 | 1 |
| 4 3 | 6 |
| 3 0 | 0 |
Trong ví dụ đầu tiên có  thanh gỗ chiều dài . Từ chúng, An có thể tạo một hình vuông có cạnh , diện tích của nó là  và sẽ còn lại  thanh gỗ.
Trong ví dụ thứ hai có  thanh gỗ chiều dài  và  thanh gỗ chiều dài . Từ chúng, An có thể tạo thành một hình chữ nhật có kích thước .
Trong ví dụ thứ ba có  thanh gỗ chiều dài bằng . Từ chúng, An không thể tạo thành hình chữ nhật.
Ràng buộc:
- Có 10% số test ứng với 10% số điểm thỏa mãn:  hoặc ;
- 20% số test khác ứng với 20% số điểm thỏa mãn: ;
- 20% số test khác ứng với 20% số điểm thỏa mãn: ;
- 20% số test khác ứng với 20% số điểm thỏa mãn: ;
- 30% số test còn lại ứng với 30% số điểm: Không có thêm ràng buộc nào.
Bài 4. Dãy số bitonic (3 điểm)
Dãy số  được gọi là dãy bitonic nếu  với . Chú ý rằng nếu  thì  và dãy  là dãy giảm, còn nếu  thì  và dãy  là dãy tăng, còn nếu  thì các phần tử từ  đến  tăng dần và các phần tử từ  đến  giảm dần.
Ví dụ các dãy sau là dãy bitonic:
- ;
- ;
- ;
- .
và các dãy sau không là dãy bitonic:
- ;
- .
Cho dãy số . Hãy đếm số cặp  sao cho  và dãy  là dãy bitonic.
Dữ liệu: Vào từ tệp bit.inp. Dòng đầu tiên chứa số nguyên  . Dòng thứ hai chứa  số nguyên  .
Kết quả: Ghi ra tệp bit.out một số nguyên là số cặp  sao cho  và dãy  là dãy bitonic.
Ví dụ:
| bit.inp | bit.out |
| --- | --- |
| 5 1 1 2 3 1 | 11 |
| 3 1 1 1 | 3 |
Trong ví dụ đầu tiên, các cặp sau là thỏa mãn:
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy ;
- ứng với dãy .
Ràng buộc:
- Có 40% số test ứng với 40% số điểm thỏa mãn: ;
- 30% số test khác ứng với 30% số điểm thỏa mãn: ;
- 30% số test còn lại ứng với 30% số điểm: Không có thêm ràng buộc nào.
-------------------------- HẾT --------------------------
- Thí sinh không được sử dụng tài liệu;
- Giám thị không giải thích gì thêm.
Họ và tên thí sinh: 	Số báo danh:
Chữ kí của Giám thị 1:	Chữ kí của Giám thị 2:
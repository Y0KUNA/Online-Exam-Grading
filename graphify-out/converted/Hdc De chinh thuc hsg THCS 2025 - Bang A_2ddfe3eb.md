<!-- converted from Hdc De chinh thuc hsg THCS 2025 - Bang A.docx -->

| SỞ GIÁO DỤC VÀ ĐÀO TẠO TỈNH QUẢNG NINH ĐỀ THI CHÍNH THỨC | HƯỚNG DẪN CHẤM THI CHỌN HỌC SINH GIỎI CẤP TỈNH TRUNG HỌC CƠ SỞ NĂM 2025 Môn thi: TIN HỌC - Bảng A Ngày thi: 06/3/2025 (Hướng dẫn này có 06 trang) |
| --- | --- |
I. HƯỚNG DẪN CHUNG
- Giám khảo nghiên cứu đề, hướng dẫn chấm, test, code;
- Chép bài của thí sinh vào máy chấm. Kiểm tra bài thí sinh trên giấy in và trên máy đảm bảo trùng khớp;
- Thực hiện chấm bài trên máy chấm (bài thi của thí sinh được chấm trên máy tính bằng phần mềm chấm thi Themis, bản quyền của Cục Quản lý chất lượng);
- Kiểm tra kết quả chấm bài (kiểm tra lại các bài có kết quả như không tồn tại bài, lỗi biên dịch, các bài bị 0 điểm, …);
- Tổng hợp kết quả chấm bài của thí sinh. Điểm bài thi được xuất từ phần mềm chấm thi, không quy tròn điểm của từng câu, điểm của bài thi;
- Sau khi chấm bài xong, giám khảo lưu lại toàn bộ dữ liệu của chấm thi bằng phần mềm chấm thi Themis (Kỳ thi  Ghi kỳ thi), ghi ra đĩa CD và nộp cho hội đồng chấm thi để lưu.
II. ĐÁP ÁN, BIỂU ĐIỂM
Bài 1. Oẳn tù tì (6 điểm)
Phân bổ điểm
- Có 30% số test ứng với 30% số điểm thỏa mãn: Xâu  không chứa hai kí tự liên tiếp giống nhau;
- 30% số test khác ứng với 30% số điểm thỏa mãn: ;
- 40% số test còn lại ứng với 40% số điểm: Không có thêm ràng buộc nào.
Cấu hình bài thi

Hướng dẫn giải
Subtask 1 (30%): Xâu  không chứa hai kí tự liên tiếp giống nhau
Nếu ta chưa để ý đến điều kiện An không được phép đưa ra hai lựa chọn liên tiếp giống nhau thì trong mỗi lần chơi, An luôn có thể đưa ra lựa chọn để dành phần thắng.
Do xâu  không chứa hai kí tự liên tiếp giống nhau, tức là Bình không đưa ra hai lựa chọn liên tiếp nào giống nhau, nên hai lựa chọn thắng liên tiếp của An cũng không giống nhau. Vì vậy số lần chơi tối đa mà An có thể thắng là .
Độ phức tạp thuật toán là .
Subtask 2 (30%):
Ta duyệt mọi cách chơi của An. Với mỗi cách chơi, ta tính số lần thắng và cập nhật số lần thắng nhiều nhất.
Độ phức tạp thuật toán là .
Subtask 3 (40%): Không có thêm ràng buộc nào
Hãy xem xét một đoạn liên tục các lựa chọn giống nhau của Bình. Giả sử đoạn có độ dài . An không thể đưa ra hai lựa chọn liên tiếp giống nhau, vì vậy trong đoạn này chắc chắn An không thể thắng hai lần liên tiếp. Cách tốt nhất là An thắng lần thứ nhất, thứ ba, thứ năm, …, tức là các lần chơi lẻ và số lần thắng tối đa của An sẽ là .
Tổng quát, ta sẽ chia xâu  thành các đoạn kí tự giống nhau. Giả sử có  đoạn và mỗi đoạn có độ dài . Áp dụng điều trên cho mọi đoạn, ta có số lần thắng tối đa của An sẽ .
Độ phức tạp thuật toán là .
Bài 2. Khung tranh (6 điểm)
Phân bổ điểm
- Có 10% số test ứng với 10% số điểm thỏa mãn:  hoặc ;
- 20% số test khác ứng với 20% số điểm thỏa mãn: ;
- 20% số test khác ứng với 20% số điểm thỏa mãn: ;
- 20% số test khác ứng với 20% số điểm thỏa mãn: ;
- 30% số test còn lại ứng với 30% số điểm: Không có thêm ràng buộc nào.
Cấu hình bài thi

Hướng dẫn giải
Subtask 1 (10%):  hoặc
Gọi  là độ dài hai cạnh của hình chữ nhật.
Trường hợp  (không có các thanh độ dài ): ta phân bổ đều các thanh độ dài  cho  cạnh của khung, tức là . Nếu số que độ dài  còn lại lớn hơn hoặc bằng , tức là , thì tăng độ dài cạnh  lên .
Trường hợp  (không có các thanh độ dài ): ta phân bổ đều các thanh độ dài  cho  cạnh của khung, tức là . Nếu số que độ dài  còn lại lớn hơn hoặc bằng , tức là , thì tăng độ dài cạnh  lên .
Diện tích khung hình chữ nhật lớn nhất sẽ bằng .
Độ phức tạp thuật toán là .
Subtask 2 (20%):  và Subtask 3 (20%):
Nhận thấy rằng giá trị lớn nhất của một cạnh hình chữ nhật là .
Ta duyệt mọi khả năng kích thước  của hình chữ nhật . Với mỗi hình chữ nhật kích thước , ta kiểm tra xem có thể tạo được từ các thanh có sẵn hay không. Điều kiện là chu vi của hình chữ nhật  phải nhỏ hơn hoặc bằng tổng chiều dài của tất cả các thanh . Hơn nữa mỗi cạnh hình chữ nhật có độ dài lẻ phải chứa ít nhất một thanh có độ dài , tức là số cạnh độ dài lẻ của hình chữ nhật (số các số lẻ trong các số ) phải nhỏ hơn hoặc bằng .
long long ans = 0;
int mx = (n + 2LL * m) / 2;
for (int a = 1; a <= mx; a++)
for (int b = a; b <= mx - a; b++)
if (2 * (a % 2 + b % 2) <= n)
ans = max(ans, 1LL * a * b);
cout << ans << "\n";
Độ phức tạp thuật toán là  với .
Subtask 4 (20%):
Trong subtask này, ta chỉ duyệt độ dài  của một cạnh hình chữ nhật . Khi đó ta sẽ có hai cạnh có độ dài là . Hãy kiểm tra điều kiện  không nhỏ hơn , nghĩa là nếu  lẻ thì sẽ có ít nhất hai thanh có độ dài là .
Bây giờ chúng ta xác định giá trị thích hợp lớn nhất của  với một giá trị  cho trước. Nhận thấy rằng . Đầu tiên ta giả sử . Nếu , tức là  nhỏ hơn số các số lẻ trong các giá trị , thì chúng ta sẽ không có đủ các thanh độ dài  để xếp thành các cạnh độ dài lẻ trong các cạnh . Nhưng trước đó chúng ta đã xếp được các thanh có độ dài lẻ trong các thanh  và , vì vậy điều này xảy ra với  là số lẻ. Tức là không đủ thanh độ dài  để xếp cạnh độ dài lẻ  và , vì vậy cần giảm giá trị của  đi . Theo cách này, chúng ta xác định giá trị lớn nhất của cạnh thứ hai  ứng với cạnh  đã chọn trước đó. Trong quá trình duyệt, lưu giá trị lớn nhất của diện tích hình chữ nhật .
long long ans = 0;
int mx = (n + 2LL * m) / 2;
for (int a = 1; a <= mx; a++) {
if (n < 2 * (a % 2))
continue;
int b = (mx - a);
if (n < 2 * (a % 2 + b % 2))
b--;
ans = max(ans, 1LL * a * b);
}
cout << ans << "\n";
Độ phức tạp thuật toán là .
Subtask 5 (30%): Không có thêm ràng buộc nào
Chú ý rằng trong tất cả các hình chữ nhật có cùng chu vi, diện tích lớn nhất sẽ là diện tích của hình vuông hoặc hình chữ nhật có các cạnh chênh lệch nhau . Thật vậy, giả sử hình chữ nhật có các cạnh là  và , trong đó . Xét một hình chữ nhật có các cạnh  và  có cùng chu vi. Diện tích của nó sẽ bằng , tức là lớn hơn diện tích  của hình chữ nhật ban đầu.
Do đó để tối ưu, ta chọn  của chu vi lớn nhất có thể làm giá trị của một trong các cạnh. Để thực hiện điều này, ta lấy giá trị  làm giá trị của cạnh  nhỏ nhất và chọn giá trị phù hợp lớn nhất cho , như trong thuật toán trước. Nhưng nếu  là số lẻ, thì để tạo thành các cạnh có độ dài , chúng ta sẽ cần ít nhất  thanh độ dài  và chúng ta có thể không có đủ số thanh có độ dài  để đạt được giá trị lớn nhất có thể của . Do đó, cần xét cả giá trị chẵn và lẻ của , nghĩa là cần lấy không chỉ  mà còn lấy giá trị , vì một trong hai số đó sẽ là số chẵn. Với mỗi giá trị  này, ta chọn một giá trị  thích hợp và tìm giá trị lớn nhất của .
long long ans = 0;
int mx = (n + 2LL * m) / 2, side = (n + 2LL * m) / 4;
for (int a = side - 1; a <= side; a++) {
if (n < 2 * (a % 2))
continue;
int b = mx - a;
if (n < 2 * (a % 2 + b % 2))
b--;
ans = max(ans, 1LL * a * b);
}
cout << ans << "\n";
}
Độ phức tạp thuật toán là .
Bài 3. Dãy số bitonic (5 điểm)
Phân bổ điểm
- Có 40% số test ứng với 40% số điểm thỏa mãn: ;
- 30% số test khác ứng với 30% số điểm thỏa mãn: ;
- 30% số test còn lại ứng với 30% số điểm: Không có thêm ràng buộc nào.
Cấu hình bài thi

Hướng dẫn giải
Subtask 1 (40%):
Chúng ta hãy xem xét tất cả những cặp  sao cho  và kiểm tra dãy  có là dãy bitonic hay không.
Độ phức tạp thuật toán .
Subtask 2 (30%):
Lưu ý rằng với mọi  sao cho dãy các phần tử từ chỉ số  đến  là bitonic, thì dãy các phần tử từ chỉ số  đến  cũng là bitonic. Điều này có nghĩa là chúng ta có thể cố định chỉ số bên trái  và tìm chỉ số bên phải  lớn nhất sao cho dãy các phần tử từ chỉ số  đến  là bitonic. Khi đó số lượng dãy bitonic có phần tử bắt đầu ở chỉ số  là . Duyệt mọi chỉ số , rồi tính tổng các dãy bitonic ta sẽ tìm được câu trả lời của bài toán.
Độ phức tạp thuật toán là .
Subtask 3 (30%): Không có thêm ràng buộc nào
Gọi  là số phần tử mảng  tăng liên tiếp bắt đầu từ phần tử chỉ số . Ta có công thức tính  như sau:
;
Với mọi  chạy lần lượt từ  về :

Tương tự, gọi  là số phần tử mảng  giảm liên tiếp bắt đầu từ phần tử chỉ số . Ta có công thức tính  như sau:
;
Với mọi  chạy lần lượt từ  về :

Nhận thấy rằng độ dài dãy bitonic dài nhất bắt đầu từ chỉ số  là  và nó cũng là số dãy bitonic có phần tử đầu ở chỉ số . Vì vậy số dãy bitonic cần tìm là:

Độ phức tạp thuật toán là .
Bài 4. Sửa đường (3 điểm)
Phân bổ điểm
- Có 10% số test ứng với 10% số điểm thỏa mãn: ;
- 15% số test khác ứng với 15% số điểm thỏa mãn:  với mọi ;
- 20% số test khác ứng với 20% số điểm thỏa mãn: ;
- 25% số test khác ứng với 25% số điểm thỏa mãn:  và ;
- 30% số test còn lại ứng với 30% số điểm: Không có thêm ràng buộc nào.
Cấu hình bài thi


Hướng dẫn giải
Subtask 1 (10%):
Chú ý rằng công ty  luôn sửa chữa một đoạn đường từ hố  đến  với chi phí . Mặt khác, do , tức là sửa chữa ít nhất một cái hố, nên câu trả lời sẽ là .
Subtask 2 (15%):  với mọi
Do , tức là mỗi công ty chỉ sửa chữa đúng  cái hố, nên ta sẽ sắp xếp các công ty theo chi phí sửa chữa  tăng dần. Chú ý rằng, nếu có nhiều công ty cùng sửa chữa một cái hố thì ta chỉ giữ lại một công ty có chi phí sửa chữa nhỏ nhất trong số các công ty đó. Gọi  là số công ty cần giữ lại.
Rõ ràng nếu  thì ta sẽ chọn  công ty có chi phí sửa chữa rẻ nhất, tức là  công ty đầu tiên sau khi sắp xếp và loại bỏ. Vậy câu trả lời sẽ là . Ngược lại, nếu  thì không thể sửa ít nhất  cái hố được và cần ghi ra câu trả lời là .
Độ phức tạp thuật toán .
Subtask 3 (20%):
Ta duyệt mọi tập con của  công ty. Mỗi tập con sẽ tương ứng với một cách chọn các công ty để sửa chữa. Với mỗi cách chọn các công ty cần sửa chữa, ta kiểm tra xem có sửa chữa được ít nhất  cái hố hay không. Trong quá trình duyệt, lưu lại cách chọn thỏa mãn với tổng chi phí nhỏ nhất.
Độ phức tạp thuật toán .
Subtask 4 (25%):  và
Gọi  là chi phí nhỏ nhất để sửa các hố từ  đến . Ban đầu ta gán . Sau đó với mỗi công ty , ta sẽ cập nhật  với mọi .
Tiếp theo, gọi  là chi phí nhỏ nhất để sửa chữa ít nhất  hố  trong các hố từ  đến  . Ban đầu ta khởi tạo  và ,  với mọi . Bây giờ ta sẽ lập công thức truy hồi tính  với  và . Xét hai trường hợp sau:
Trường hợp 1. : Hiển nhiên .
Trường hợp 2. : Nếu hố  không sửa chữa thì chi phí sửa chữa sẽ là . Còn nếu hố  được sửa chữa thì chi phí sửa chữa sẽ là  với mọi . Vì vậy:

Cuối cùng, nếu  thì không thể sửa ít nhất  cái hố và ghi ra số . Ngược lại, chi phí để sửa ít nhất  cái hố là .
Độ phức tạp thuật toán .
Subtask 5 (30%): Không có thêm ràng buộc nào
Ta sẽ cải tiến thuật toán trong subtask 4. Để ý trong công thức tính , ta cần có chi phí tối thiểu  để sửa chữa từ hố  đến hố . Thực tế ta chỉ cần xem xét các công ty mà đoạn sửa chữa phủ các hố này và có hố trái nhất tại , vì các công ty có đoạn sửa chữa phủ đoạn này và có hố trái nhất nhỏ hơn đã được xem xét ở các bước trước. Bây giờ ta sẽ gọi  là chi phí nhỏ nhất để sửa các hố từ  đến  với các công ty có hố sửa chữa trái nhất là . Vì vậy với mỗi công ty , ta sẽ cập nhật  với mọi .
Độ phức tạp thuật toán .
-------------------------- HẾT --------------------------

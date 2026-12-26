# Smart Router SCR01 · Community

**Biến màn hình Samsung Galaxy 5G Mobile Wi-Fi SCR01 thành bảng điều khiển tiếng Việt.** Xem tốc độ, tìm vị trí bắt sóng tốt, quản lý Wi-Fi, kết nối mạng riêng và nhận SMS ngay trên router. Toolbox trên Windows hướng dẫn cài đặt qua cáp USB.

[Chọn bản tải](#download) · [Cài từng bước](#install) · [Quyền root](#root) · [Nhận SMS](#sms) · [Cách dùng](#use) · [Khắc phục lỗi](#help) · [Mời cà phê](#coffee)

## Có gì mới ở 1.5.0

- **Nhận SMS và mã OTP trên SCR01** với SIM Viettel, trên máy đã root. Toolbox 0.6 cài sẵn các module cần thiết. [Xem cách làm](#sms).
- Bấm HOME vào thẳng Smart Router. Đặt màn hình chính ngay trên máy đã root, không cần PC.
- Chọn được băng tần 5 GHz, kênh 36 hoặc 149. Đổi điểm phát chỉ cần xác nhận một lần, lỗi thì cấu hình cũ tự trở lại.
- Giữ pin quanh 70, 80 hoặc 90% khi cắm sạc cả ngày.
- TTL máy khách, mặc định tắt. Tự nối lại Tailscale hoặc NetBird. Biểu đồ và số data tính đúng hơn.

Bản này cập nhật đè lên Community 1.3.1, giữ nguyên dữ liệu.

## 🎄 Noel và 🧧 Tết trên SCR01

<p align="center">
  <img src="images/noel-dark-wide.png" width="49%" alt="Noel ở chế độ ngang với ông già Noel và biểu đồ tốc độ trên nền xanh đêm">
  <img src="images/tet-dark-wide.png" width="49%" alt="Tết ở chế độ ngang với hoa đào, cờ đỏ sao vàng và lịch âm">
</p>

Vào **Ứng dụng → Giao diện** để chọn chủ đề. Khi đặt máy nằm ngang trên bàn, bạn vẫn xem được tốc độ mạng, trạng thái điểm phát và số thiết bị đang kết nối.

### Giao diện dọc của Noel và Tết ở chế độ sáng và tối

<p align="center">
  <img src="images/noel-light.png" width="24%" alt="Noel dọc, chế độ sáng">
  <img src="images/noel-dark.png" width="24%" alt="Noel dọc, chế độ tối">
  <img src="images/tet-light.png" width="24%" alt="Tết dọc, chế độ sáng">
  <img src="images/tet-dark.png" width="24%" alt="Tết dọc, chế độ tối">
</p>

## Bạn có thể làm gì?

| Tính năng | Cách dùng thực tế |
|---|---|
| **Tổng quan** | Xem biểu đồ tải lên và tải xuống, pin, nhiệt độ, sóng, ngày dương và âm lịch. Đổi chiều để đặt máy ngang trên bàn. |
| **Tìm sóng** | So sánh sóng ở các vị trí khác nhau trong nhà. Xem thêm độ trễ, jitter và tỷ lệ mất gói. |
| **Wi-Fi** | Xem thiết bị kết nối, bật tắt điểm phát, đổi tên, mật khẩu, băng tần và chia sẻ Wi-Fi bằng QR trên firmware hỗ trợ. |
| **Dữ liệu SIM** | Đặt hạn mức, theo dõi chu kỳ và xem lịch sử sử dụng. |
| **Nhận SMS** | Nhận tin và mã OTP của SIM trong ứng dụng Tin nhắn. Cần root và module SMS. Đã xác nhận với SIM Viettel. |
| **Pin khi cắm sạc** | Giữ pin quanh mức đã chọn để máy cắm điện cả ngày đỡ hại pin. Cần root. |
| **VPN** | Kết nối NetBird hoặc Tailscale. Tùy chọn chia sẻ các tuyến IPv4 nội bộ cho máy dùng Wi-Fi của SCR01. |
| **Đo tốc độ** | Đo trực tiếp với Cloudflare, chọn mẫu đo, mở Ookla bên ngoài hoặc quét QR để đo trên điện thoại. |
| **Cá nhân hóa** | Chọn chủ đề, màn hình khóa, độ sáng, cấu hình theo nhu cầu và sao lưu tùy chọn. |
| **Toolbox cho Windows** | Chuẩn bị ADB, kiểm tra USB, cài APK, chọn VPN, đặt màn hình chính, quay lại Samsung và cài module SMS. |

**Có thể bắt đầu khi chưa root.** Các chức năng cần quyền hệ thống như quản lý điểm phát, đọc mật khẩu Wi-Fi, tạo QR Wi-Fi, chia sẻ tuyến VPN, giữ pin và nhận SMS cần root. Khả năng đọc dữ liệu còn tùy firmware.

### Giao diện trên SCR01

<p align="center">
<img src="images/app-home.jpg" width="31%" alt="Tổng quan với dải trạng thái Root, Điểm phát, VPN và SIM">
<img src="images/app-network.jpg" width="31%" alt="Tab Mạng của SCR01">
<img src="images/app-apps.jpg" width="31%" alt="Tab Ứng dụng với công cụ router">
</p>
<p align="center">
<img src="images/app-02.jpg" width="31%" alt="Đo tốc độ trên router">
<img src="images/app-03.jpg" width="31%" alt="So sánh vị trí bắt sóng">
</p>
<p align="center">
<img src="images/app-06.jpg" width="31%" alt="Hạn mức SIM">
<img src="images/app-07.jpg" width="31%" alt="Cấu hình màn hình">
<img src="images/app-08.jpg" width="31%" alt="Sao lưu tùy chọn">
</p>

Ba ảnh đầu chụp từ bản 1.5.0. Các ảnh còn lại từ bản cũ hơn, bố cục có thể khác.

### Toolbox Windows 0.6

![Trang bắt đầu của Toolbox](images/toolbox.png)

<a id="download"></a>
## 1. Tải đúng tệp

**Nếu dùng Windows, chỉ cần tải Toolbox.** File EXE đã chứa đúng APK bên dưới. Không cần tải mã nguồn, cài Android Studio hay nhập lệnh.

| Bạn muốn | Tệp cần tải |
|---|---|
| Cài bằng Windows 10/11 x64 | [Tải SCR01 Toolbox 0.6 · EXE](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.5.0/SCR01-Toolbox-0.6-x64.exe) |
| Đã có cách cài APK trên SCR01 | [Tải Smart Router 1.5.0 · APK](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.5.0/SmartRouter-SCR01-1.5.0.apk) |
| Tự cài module SMS, không dùng Toolbox | [CS Domain 1.0.0](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.5.0/scr01_cs_domain-1.0.0.zip) · [Viettel SMS 1.0.2](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.5.0/scr01_viettel_sms-1.0.2.zip) · [SMS Receive 0.2.2 của 27Aaron](https://github.com/27Aaron/SCR01-SMS-Receive/releases/tag/v0.2.2) |
| Đối chiếu file đã tải | [Tải SHA256SUMS.txt](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.5.0/SHA256SUMS.txt) |

Nếu liên kết trực tiếp không hoạt động, mở [Releases](https://github.com/storevani/SmartRouterScr01-Community/releases), chọn phiên bản và mở **Assets**. Hai mục **Source code** dành cho người phát triển.

### Kiểm tra trước khi cài

- Thiết bị mục tiêu là **Samsung SCR01, Android 11**. Toolbox kiểm tra đúng một thiết bị qua USB. Không dùng cho router khác.
- Dùng cáp có truyền dữ liệu và máy tính tin cậy. Giữ pin đủ dùng, tránh rút cáp trong lúc cài. Nên có kết nối Internet khác nếu định thay cấu hình Wi-Fi của SCR01.
- Bản EXE chưa ký Authenticode. Không tắt bảo vệ Windows. Nếu cần xác minh, mở PowerShell trong thư mục tải xuống, chạy `Get-FileHash .\SCR01-Toolbox-0.6-x64.exe` và đối chiếu với SHA256SUMS.txt. Dừng nếu khác.
- Bản Community dùng khóa ký Android riêng. **Nếu đang dùng bản nội bộ hoặc bản từ người khác, không tự gỡ khi gặp lỗi khác chữ ký.** Giữ dữ liệu, kiểm tra bản sao lưu và nguồn cập nhật trước. Bản cộng đồng cập nhật qua Releases, không dùng máy chủ OTA thử nghiệm.

<a id="install"></a>
## 2. Cài bằng Toolbox trên Windows

### Bước 1 và 2 · Chuẩn bị

1. Tạo một thư mục riêng có quyền ghi, ví dụ `Documents\SCR01`. Đặt EXE vào đó và mở bằng tài khoản Windows thường. Cần .NET Framework 4.8.
2. Bấm **Bắt đầu thiết lập**. Tại **Chuẩn bị ADB**, đọc điều khoản Android SDK trước khi đồng ý.
3. Bấm **Đồng ý điều khoản và chuẩn bị ADB**. Lần đầu cần Internet để tải Platform Tools từ Google. Chờ dòng **ADB đã sẵn sàng**.
4. Giữ thư mục `SCR01-data` cạnh EXE để dùng lại ADB và các tệp tải về. Toolbox không tự cài driver.

### Bước 3 · Kết nối USB

1. Mở khóa SCR01. Vào **☰ → About (概要) → Status (ステータス)**.
2. Nếu chưa thấy **USB Debugging**, trên firmware hỗ trợ có thể chạm 10 lần vào dòng **IMEI** để hiện mục này theo [hướng dẫn cộng đồng SCR01](https://note.com/asr2003/n/nfea847d711f8). Không chia sẻ ảnh chứa IMEI.
3. Bật **USB Debugging**, cắm cáp trực tiếp vào PC. Rút các thiết bị Android khác và đóng máy ảo.
4. Trong Toolbox bấm **Kiểm tra kết nối**. Khi SCR01 hỏi, chỉ đồng ý gỡ lỗi USB nếu đúng máy tính bạn đang dùng. Bấm kiểm tra lại.
5. Khi thấy **Samsung SCR01 · Android 11 · USB đã cấp quyền**, tiếp tục. Nếu chưa thấy, xem [cách xử lý](#help).

<a id="root"></a>
### Bước 4 · Kiểm tra root và cấp quyền cho ứng dụng
Root thiết bị bằng https://github.com/hackintoanetwork/SCRoot trước.
Toolbox **không root thiết bị**. Nếu máy chưa root, bấm **Bỏ qua** và tiếp tục cài giao diện. Phần dưới dành cho máy đã có quyền root và trình quản lý KernelSU Next.

1. Bấm **Tự kiểm tra và chuyển bước**. Sau khi nhận đúng thiết bị, Toolbox thử kiểm tra mỗi 5 giây trong tối đa 5 phút. Khi SCR01 vừa khởi động lại, có thể phải chờ vài phút.
2. Đọc yêu cầu quyền trên thiết bị. Khi ADB đã có quyền root, Toolbox chuyển sang bước VPN. Bạn cũng có thể dừng theo dõi. Quyền của ADB và quyền của ứng dụng là hai quyền riêng.
3. **Sau khi cài ở bước 6**, mở **Ứng dụng → KernelSU Next → Superuser** trên SCR01. Tên mục có thể khác theo phiên bản.
4. Tìm **Smart Router Scr01** và đối chiếu tên gói `com.storevani.smartrouter.scr01`. Chỉ cho phép nếu bạn tin cậy bản cài và cần các tính năng đặc quyền. Quyền này cho phép thay đổi hệ thống.
5. Mở **Smart Router → Ứng dụng → Sức khỏe** để kiểm tra. Khi muốn thu hồi, tắt chia sẻ VPN trước, sau đó tắt công tắc của đúng ứng dụng trong KernelSU Next.

### Bước 5 · VPN tùy chọn

Không có nhu cầu truy cập mạng riêng? Bấm **Bỏ qua**. Bạn vẫn có thể quay lại sau.

- **NetBird** phù hợp khi bạn đã có tài khoản NetBird hoặc máy chủ quản lý riêng.
- **Tailscale** phù hợp khi bạn đã có mạng Tailscale và các thiết bị khác trong mạng đó.

Chọn một ứng dụng và xác nhận. Toolbox tải APK từ nguồn phát hành, kiểm tra SHA-256 rồi cài qua USB. Nếu đã cài, Toolbox giữ bản hiện có. Chờ báo hoàn tất. Bạn tự đăng nhập trên SCR01, không gửi khóa hoặc tài khoản cho tác giả.

### Bước 6 · Cài Smart Router

1. Nếu đang cập nhật, tắt chia sẻ VPN và sao lưu các tùy chọn cần giữ.
2. Chọn **Cài đặt và mở ứng dụng** rồi xác nhận. Chờ ứng dụng hiện trên SCR01.
3. Thử chuyển bốn tab, xem đúng ngôn ngữ và kiểm tra các chức năng cần dùng. Nếu đã root, thực hiện phần cấp quyền ở trên.
4. Nếu ứng dụng đã có sẵn, dùng **Chỉ mở bản đã cài**.

### Bước 7 và 8 · Màn hình chính và hoàn tất

- Nếu muốn giữ Samsung làm giao diện mặc định, bỏ qua bước 7.
- Máy đã root có thể đặt ngay trong **Ứng dụng → Màn hình chính** của Smart Router, không cần PC.
- Để mở Smart Router khi bấm Home bằng Toolbox, chọn **Đặt Smart Router làm HOME**. Xác nhận, bấm Home trên SCR01 để kiểm tra rồi mới rút USB.
- Để quay lại, kết nối USB, vào bước 7 và bấm **Khôi phục HOME Samsung**. Ứng dụng Smart Router vẫn còn trên thiết bị.
- Xem hướng dẫn ở bước 8. Tắt USB Debugging khi không dùng. Để sử dụng Toolbox lần sau, bật lại gỡ lỗi và kiểm tra kết nối.

### Cài trực tiếp bằng APK

Nếu trên SCR01 có trình quản lý tệp và trình cài đặt Android, chuyển APK đã tải sang máy, mở tệp trên SCR01 và xác nhận cài. Chỉ cho phép cài từ nguồn bạn tin cậy và thu hồi quyền cài từ nguồn đó sau khi xong. Nếu firmware không có tiện ích mở APK, dùng Toolbox.

**Cài tệp APK khác trên PC** · Sau bước 3, chọn **Cài đặt APK** ở cuối menu, kéo thả một tệp APK độc lập hoặc bấm **Chọn tệp APK**. Kiểm tra tên, dung lượng và mã gói. Đánh dấu **Mở ứng dụng sau khi cài** nếu muốn, sau đó bấm **Cài đặt APK** và xác nhận. Không hỗ trợ XAPK, APKS hoặc bộ cài chia nhỏ. Chữ ký hợp lệ không bảo đảm nguồn tải đáng tin cậy.

![Cài một APK độc lập trong Toolbox](images/install.png)

<a id="sms"></a>
## 3. Nhận SMS và mã OTP

SCR01 bản gốc không nhận SMS. Có hai lý do: Samsung tắt tính năng tin nhắn, và modem luôn khởi động ở chế độ chỉ dữ liệu nên không đăng ký miền CS, đường mà nhà mạng dùng để gửi tin. Bộ module dưới đây xử lý cả hai.

| Module | Việc làm | Nguồn |
|---|---|---|
| **SMS Receive** 0.2.2 | Bật tính năng SMS, cài Fossify Messages nếu chưa có, thêm APN IMS | [27Aaron](https://github.com/27Aaron/SCR01-SMS-Receive), giấy phép MIT |
| **CS Domain** 1.0.0 | Mở miền CS mỗi lần khởi động để tin đến được máy | [Kho này](modules/scr01_cs_domain) |
| **Viettel SMS** 1.0.2 | Cho phép gửi tin bằng SIM Viettel. Tự bỏ qua SIM khác | [Kho này](modules/scr01_viettel_sms) |

### Điều kiện

- Samsung SCR01, firmware đúng **SCR01KDU1AVK2**. Hai module của kho này từ chối firmware khác.
- Đã root bằng [SCRoot](https://github.com/hackintoanetwork/SCRoot) và có KernelSU Next.
- SIM có gói SMS. **Mới xác nhận nhận tin với SIM Viettel.** Nhà mạng khác chưa có kết quả.
- Đã gỡ các module SMS khác như SCR01_SMS_Enable. Không chạy hai bộ cùng lúc.

### Cài bằng Toolbox

1. Hoàn tất bước 2, 3 và 4 để Toolbox nhận máy và quyền root.
2. Mở **Nhận SMS** ở cuối menu bên trái, bấm **Cài module SMS** và xác nhận. Toolbox chỉ cài module còn thiếu và kiểm tra SHA-256 trước khi cài.
3. Bấm **Khởi động lại SCR01**. Chờ khoảng 3 đến 5 phút. Lần đầu cần Internet để tải Fossify Messages.
4. Kết nối lại, bấm **Kiểm tra trạng thái**. Khi thấy **miền CS đã mở**, gửi một tin từ điện thoại khác để thử.

![Trang Nhận SMS trong Toolbox](images/toolbox-sms.png)

### Cài bằng KernelSU Next hoặc ADB

Tải ba tệp zip ở [bảng tải](#download), chép vào SCR01 và cài trong **KernelSU Next → Modules** theo thứ tự SMS Receive, Viettel SMS, CS Domain. Hoặc dùng ADB:

```sh
adb push scr01_cs_domain-1.0.0.zip /data/local/tmp/
adb shell "su -c '/data/adb/ksud module install /data/local/tmp/scr01_cs_domain-1.0.0.zip'"
```

Làm tương tự với hai tệp còn lại rồi khởi động lại một lần.

### Khi dùng hằng ngày

- Sau mỗi lần khởi động, chờ khoảng 3 phút rồi mới yêu cầu mã OTP. Dữ liệu di động có thể ngắt vài giây trong lúc này.
- Trước khi đổi SIM sang nhà mạng khác, chạy `rollback.sh` của SMS Receive theo [hướng dẫn của tác giả](https://github.com/27Aaron/SCR01-SMS-Receive#rollback--uninstall), rồi khởi động lại sau khi đổi.
- Muốn bỏ, gỡ từng module trong **KernelSU Next → Modules** rồi khởi động lại. Modem tự trở về chế độ gốc. Các module không ghi phân vùng hệ thống hay firmware.

### Không nhận được tin

| Kiểm tra | Cách làm |
|---|---|
| Miền CS đã mở chưa | Bấm **Kiểm tra trạng thái** trong Toolbox, hoặc `adb shell "su -c 'cat /data/adb/scr01_cs_domain/run.log'"`. Dòng cuối cần là **Miền CS đã mở**. |
| SMS Receive đã chạy chưa | `adb shell "su -c 'tail -3 /data/adb/scr01_sms_receive_state/run.log'"`. Cần có dòng **Active**. |
| SIM có nhận được tin không | Lắp SIM vào điện thoại khác và gửi thử. |
| Vẫn chưa được | Gửi lỗi kèm nhà mạng, firmware và hai nhật ký trên. Che số điện thoại và nội dung tin. |

Không reset máy để sửa lỗi SMS. Bạn có thể mất cấu hình và root mà không giải quyết được nguyên nhân.

<a id="use"></a>
## 4. Sử dụng hằng ngày

### Tổng quan và màn hình

- Nhìn biểu đồ để biết SIM đang truyền bao nhiêu dữ liệu tại thời điểm đó. Muốn đo tốc độ tối đa ước tính, dùng tab **Đo tốc độ**.
- Chạm giờ để mở lịch tháng. Ngày âm dùng giờ Việt Nam. Bấm **Ngang** khi để máy trên bàn hoặc **Dọc** khi cầm tay.
- Vào **Ứng dụng → Giao diện** hoặc **Màn hình khóa** để đổi kiểu hiển thị. Mục **Profile** giúp đổi nhanh giữa các bộ tùy chọn. Kiểm tra **Pin và màn hình** trước khi giữ màn hình sáng lâu.

### Phát Wi-Fi, kết nối điện thoại và đổi mật khẩu

1. Vào **Mạng → Điểm phát**. Kiểm tra trạng thái và bật điểm phát nếu đang tắt. Nếu chức năng bị giới hạn, dùng giao diện Samsung.
2. Muốn đổi tên, mật khẩu hoặc băng tần, tắt chia sẻ VPN trước. Chọn **Đổi tên, mật khẩu và băng tần**. Muốn dùng 5 GHz, chọn kênh 36 hoặc 149. Ghi nhớ thông tin mới và xác nhận. Máy khách có thể mất kết nối tạm thời.
3. Mở **Mạng → Mã QR**. Dùng camera của điện thoại quét mã và chọn kết nối Wi-Fi. Mã chứa thông tin truy cập nên chỉ hiển thị cho người tin cậy. Không gửi ảnh QR lên GitHub.
4. Vào **Mạng → Thiết bị** để kiểm tra máy đang kết nối. Trước khi bật chia sẻ VPN, bảo đảm không có máy lạ.

### Dùng VPN trên router

1. Mở tab **Ứng dụng**, tìm NetBird hoặc Tailscale. Đăng nhập bằng tài khoản của bạn, đọc và chấp nhận yêu cầu tạo VPN của Android nếu đồng ý.
2. Kết nối trong ứng dụng VPN trước. Quay lại **Mạng** của Smart Router, chờ trạng thái cập nhật.
3. Chỉ sử dụng một VPN tại một thời điểm. Để chuyển từ NetBird sang Tailscale, tắt chia sẻ, tắt **Duy trì NetBird** hoặc **Duy trì Tailscale** nếu đang bật, ngắt NetBird rồi mới kết nối Tailscale.
4. Nếu chỉ cần kết nối từ router, dừng ở đây. Một đường hầm đang bật chưa chứng minh điện thoại nối Wi-Fi có thể truy cập mạng riêng.

### Chia sẻ mạng riêng qua Wi-Fi

> **Tất cả máy đang nối Wi-Fi và máy vào sau đều có thể dùng quyền truy cập của router đối với các tuyến được chia sẻ.** Không bật ở điểm phát công cộng. Nếu chỉ muốn chia sẻ cho một người, hãy bảo đảm chỉ người đó có quyền vào điểm phát.

1. Kiểm tra SIM có Internet, điểm phát đang bật, Smart Router có quyền root và đúng VPN đã kết nối.
2. Trên điện thoại thử nghiệm, kết nối vào Wi-Fi của SCR01. Tạm tắt dữ liệu di động và VPN riêng trên điện thoại để tránh nhầm đường đi.
3. Tại **Mạng → Chia sẻ VPN qua Wi-Fi**, chọn đúng NetBird hoặc Tailscale. Đọc cảnh báo rồi bấm **Bật chia sẻ**.
4. Từ điện thoại, mở một dịch vụ nội bộ bạn được phép truy cập bằng địa chỉ IPv4. Sau đó mở một trang Internet thông thường. Nếu chỉ IP hoạt động còn tên miền không hoạt động, kiểm tra DNS.
5. Để kết thúc, tắt **Chia sẻ VPN qua Wi-Fi** trước khi ngắt VPN. Nếu hiện **Kiểm tra đã gỡ**, bấm để xác minh. Thử lại từ điện thoại và khôi phục dữ liệu di động nếu đã tắt.

Tính năng này dành cho các tuyến IPv4 nội bộ phù hợp. Internet thông thường vẫn đi qua SIM. Không chia sẻ DNS riêng hay IPv6. Không phải chế độ đưa mọi lưu lượng qua VPN. Chính sách của mạng riêng và tuyến mà VPN cung cấp vẫn quyết định khả năng truy cập. Kiểm tra lại sau khi đổi mạng hoặc khởi động lại.

### Đo tốc độ và tìm vị trí đặt router

| Mẫu đo | Mỗi chiều | Dữ liệu tối đa | Khi nào nên dùng |
|---|---:|---:|---|
| Tiết kiệm | 5 giây | 55 MiB | Kiểm tra nhanh, bốn luồng |
| Chuẩn | 8 giây | 280 MiB | So sánh hai vị trí đặt router, sáu luồng |
| Mạng nhanh | 12 giây | 1.050 MiB | Thử đường truyền rất nhanh, tám luồng |

Mạng chậm dùng ít dữ liệu hơn mức tối đa.

- **Đo trên router** · Chọn mẫu đo và bấm **Đo trên SCR01**. Phép đo gửi dữ liệu tới Cloudflare, máy chủ thấy IP kết nối. Lưu lượng thực tế còn có chi phí giao thức. Dừng đo nếu không cần tiếp tục.
- **Đo trên điện thoại** · Kết nối điện thoại với Wi-Fi SCR01 rồi chọn **Đo qua Wi-Fi · Quét QR**. Đây là QR mở trang đo của Cloudflare, khác với QR kết nối Wi-Fi. Trang ngoài có thể dùng thêm dữ liệu. Cũng có thể mở Ookla bên ngoài.
- **Tìm sóng** · Vào **Ứng dụng → Tìm sóng**. Đặt máy cố định ở mỗi vị trí ít nhất 30 giây. So sánh vài mẫu liên tiếp thay vì chỉ nhìn điểm cao nhất. Khi màn hình hoạt động, ứng dụng cập nhật khoảng 10 giây một lần và giữ tối đa 30 mẫu gần nhất.
- **Sức khỏe mạng** · Đo độ trễ và mất gói. Mạng có thể chặn ICMP nên thiếu phản hồi chưa đủ để kết luận mất Internet. Xem **Nhật ký** để đối chiếu thời điểm kết nối thay đổi.

### Giữ pin và TTL máy khách

- **Giới hạn sạc** · Vào **Ứng dụng → Pin và màn hình**, chọn 70, 80 hoặc 90%. Máy sạc lại khi giảm 5% và luôn sạc nếu pin dưới 20%. Mặc định tắt.
- **TTL máy khách** · Vào **Mạng → TTL máy khách**, chọn từ 32 đến 255. Áp dụng cho IPv4 và IPv6. Mặc định tắt. Một số gói cước cấm hoặc giới hạn chia sẻ mạng, hãy xem điều khoản trước khi bật.

### Dữ liệu SIM và sao lưu

- Mở **Dữ liệu SIM** và đặt hạn mức, chu kỳ theo gói cước thực tế. Nếu bắt đầu dùng giữa kỳ, đối chiếu dung lượng với ứng dụng của nhà mạng. Số đếm trên router chỉ mang tính tham khảo.
- Trước khi cập nhật, mở **Ứng dụng → Sao lưu**. Tạo bản sao và kiểm tra những mục được liệt kê. Nếu muốn giữ ngoài máy, dùng **Xuất tệp**. Khi phục hồi, chọn **Nhập tệp** và đọc nội dung xem trước. Bản sao tùy chọn không thay thế việc sao lưu tài khoản VPN hoặc toàn bộ hệ thống.

<a id="help"></a>
## 5. Khi gặp lỗi

| Triệu chứng | Thao tác nên thử |
|---|---|
| Không thấy SCR01 | Thử cáp truyền dữ liệu, cổng khác, tránh hub. Kiểm tra [driver Samsung cho Windows](https://developer.samsung.com/android-usb-driver). |
| Unauthorized | Mở khóa SCR01, đọc và chấp nhận hộp thoại USB của PC tin cậy, kiểm tra lại bước 3. |
| Offline hoặc cài VPN lâu | Chờ tác vụ kết thúc hoặc báo lỗi. Kiểm tra lại ứng dụng trên máy trước khi thử lại. Nếu USB mất kết nối, đổi cáp. |
| Không xác nhận được root | Chờ máy khởi động xong, kiểm tra đúng quyền của Smart Router trong KernelSU Next. Không có root vẫn có thể dùng các tính năng cơ bản. |
| Không nhận được SMS | Xem [bảng kiểm tra SMS](#sms). |
| Android báo khác chữ ký | Không gỡ ứng dụng đang dùng. Tìm bản cập nhật cùng nguồn hoặc liên hệ tác giả trước khi chuyển phiên bản. |
| Không vào được dịch vụ nội bộ | Kiểm tra đúng VPN, đúng tuyến, quyền của router, chia sẻ đang bật và thử bằng IP trước. Không tự mở rộng quyền mạng để xử lý lỗi. |
| Muốn về Samsung | Dùng bước 7 trong Toolbox. Khi đang ở giao diện Samsung mà Home không trở lại Smart Router, thử **Đa nhiệm → Home**. |

Khi [báo lỗi](https://github.com/storevani/SmartRouterScr01-Community/issues), ghi phiên bản ứng dụng, firmware, thao tác và lỗi đã thấy. Che IMEI, serial, IP, MAC, SSID, QR Wi-Fi, nội dung SMS và thông tin đăng nhập. **Không gửi khóa VPN hoặc bản sao cấu hình riêng.**

<a id="coffee"></a>
## ☕ Mời mình một ly cà phê

Nếu Smart Router giúp chiếc SCR01 của bạn dễ dùng hơn, bạn có thể mời mình một ly cà phê. Việc ủng hộ hoàn toàn tự nguyện.

| Quét bằng ứng dụng ngân hàng | Thông tin người nhận |
|---|---|
| ![VietQR MB Bank của Nguyễn Mạnh Cường](images/coffee.png) | **MB Bank** <br> **NGUYEN MANH CUONG** <br> Số tài khoản **999939666** <br><br> [Facebook Nguyễn Mạnh Cường](https://www.facebook.com/huntercomeback123) |

Hãy đối chiếu tên người nhận trong ứng dụng ngân hàng trước khi xác nhận. Cảm ơn bạn đã dùng thử, góp ý và giúp mình tiếp tục chăm chút cho Smart Router SCR01!

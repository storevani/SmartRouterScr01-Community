# Smart Router SCR01

![Bốn màn hình chính của Smart Router trên SCR01](images/banner.jpg)

**Chiếc Samsung SCR01 của bạn có màn hình, sao chỉ để nó phát Wi-Fi?**

Smart Router biến màn hình đó thành bảng điều khiển tiếng Việt: nhìn là biết mạng nhanh hay chậm, sóng mạnh hay yếu, ai đang dùng Wi-Fi, SIM còn bao nhiêu data. Máy đã root còn gửi và nhận được tin nhắn, kể cả mã OTP.

Ứng dụng miễn phí, cài bằng máy tính Windows qua cáp USB. Không cần biết lập trình, không cần gõ lệnh.

### [⬇ Tải Toolbox cho Windows](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.6.0/SCR01-Toolbox-0.7-x64.exe)

Đã biết cách cài APK? [Tải riêng ứng dụng](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.6.0/SmartRouter-SCR01-1.6.0.apk).

[Làm được gì](#features) · [Cài đặt](#install) · [Root](#root) · [Tin nhắn SMS](#sms) · [Cách dùng](#use) · [Cập nhật](#update) · [Gặp lỗi](#help) · [Mời cà phê](#coffee)

<a id="features"></a>
## Làm được gì?

| | Không cần root | Cần root |
|---|---|---|
| **Mạng** | Xem tốc độ theo thời gian thực, đo tốc độ, đo độ trễ | Bật tắt Wi-Fi, đổi tên, mật khẩu, băng tần, tạo mã QR kết nối |
| **Sóng** | Chấm điểm sóng để tìm chỗ đặt máy tốt nhất | |
| **SIM** | Theo dõi data đã dùng, đặt hạn mức | Gửi và nhận SMS, mã OTP |
| **VPN** | Dùng NetBird hoặc Tailscale trên máy | Chia sẻ mạng riêng cho các máy nối Wi-Fi |
| **Pin** | Xem pin, nhiệt độ, chỉnh độ sáng | Giữ pin ở 70, 80 hoặc 90% khi cắm sạc cả ngày |
| **Giao diện** | Noel, Tết, Cổ điển, mỗi kiểu có sáng và tối. Lịch âm dương | |

### Đặt dọc hay ngang đều đẹp

<p align="center">
<img src="images/tet-wide.jpg" width="49%" alt="Giao diện Tết khi đặt máy nằm ngang">
<img src="images/noel-wide.jpg" width="49%" alt="Giao diện Noel khi đặt máy nằm ngang">
</p>
<p align="center">
<img src="images/noel-dark.jpg" width="24%" alt="Giao diện Noel, nền tối">
<img src="images/noel-light.jpg" width="24%" alt="Giao diện Noel, nền sáng">
<img src="images/tet-light.jpg" width="24%" alt="Giao diện Tết, nền sáng">
<img src="images/classic.jpg" width="24%" alt="Giao diện Cổ điển, nền tối">
</p>

### Vài công cụ hay dùng

<p align="center">
<img src="images/signal.jpg" width="31%" alt="Tìm vị trí bắt sóng tốt">
<img src="images/battery.jpg" width="31%" alt="Giới hạn sạc và độ sáng">
<img src="images/theme.jpg" width="31%" alt="Chọn giao diện">
</p>

<a id="install"></a>
## Cài đặt

**Bạn cần:** một chiếc **Samsung SCR01** (Android 11), máy tính Windows 10 hoặc 11, cáp USB truyền được dữ liệu và Internet. Ứng dụng chỉ dành cho SCR01, đừng cài lên máy khác.

![Trang đầu của Toolbox](images/toolbox.png)

1. **Mở Toolbox.** Tạo một thư mục, ví dụ `Documents\SCR01`, bỏ tệp vừa tải vào rồi mở lên. Bấm **Bắt đầu thiết lập**.
2. **Chuẩn bị ADB.** Đây là công cụ của Google để máy tính nói chuyện với SCR01. Đọc điều khoản, đồng ý và chờ tải xong.
3. **Bật gỡ lỗi USB trên SCR01.** Vào **☰ → About (概要) → Status (ステータス)**, bật **USB Debugging**. Nếu chưa thấy mục này, chạm 10 lần vào dòng **IMEI** ([cách làm có hình](https://note.com/asr2003/n/nfea847d711f8)). Cắm cáp, bấm **Kiểm tra kết nối** trong Toolbox rồi chọn đồng ý trên màn hình SCR01.
4. **Root và VPN.** Chưa cần thì bấm **Bỏ qua**, lúc nào muốn quay lại cũng được.
5. **Cài Smart Router.** Bấm **Cài đặt và mở ứng dụng**, chờ ứng dụng hiện lên màn hình SCR01.
6. **Đặt làm màn hình chính, nếu thích.** Từ đó bấm Home là vào thẳng Smart Router. Đổi ý thì bấm **Khôi phục HOME Samsung**, giao diện gốc vẫn còn nguyên.

Xong! Bạn có thể tắt USB Debugging và rút cáp.

> **Windows hiện cảnh báo "ứng dụng không nhận diện"?** Toolbox chưa mua chứng chỉ của Microsoft nên có thể gặp thông báo này. Chỉ dùng tệp tải từ trang này. Muốn chắc chắn, chạy `Get-FileHash` với tệp vừa tải và so với [SHA256SUMS.txt](https://github.com/storevani/SmartRouterScr01-Community/releases/latest/download/SHA256SUMS.txt).

**Cài ứng dụng khác lên SCR01** cũng được: vào **Cài đặt APK** trong Toolbox, kéo thả tệp `.apk` vào là xong.

<a id="root"></a>
## Root

Root là quyền cao nhất trên máy. Smart Router cần quyền này để điều khiển Wi-Fi, SMS và pin. Không root, bạn vẫn dùng được các tính năng ở cột "Không cần root".

1. Root máy bằng [SCRoot](https://github.com/hackintoanetwork/SCRoot) theo hướng dẫn của tác giả. Toolbox không tự root máy. Root có rủi ro và có thể ảnh hưởng bảo hành, hãy cân nhắc trước.
2. Trên SCR01, mở **KernelSU Next → Superuser**, tìm **Smart Router Scr01** và bật quyền.
3. Quay lại Smart Router. Ô **Root** ở Tổng quan hiện **Sẵn sàng** là được.

Mỗi lần bật máy, giao diện Samsung hiện khoảng 20 giây trước khi về Smart Router. Đó là lúc máy nhận quyền root, bạn đừng bấm gì nhé.

<a id="sms"></a>
## Gửi và nhận SMS, mã OTP

Bình thường SCR01 không dùng được tin nhắn vì tính năng này bị tắt sẵn. Module **SCR01 SMS** mở lại nó. Đã thử gửi và nhận tốt với **Viettel** và **MobiFone**. Nhà mạng khác chưa thử, bạn dùng được thì báo mình biết nhé.

**Cần có:** máy đã root, phần mềm hệ thống **SCR01KDU1AVK2**, SIM nhắn tin được.

![Trang SMS trong Toolbox](images/toolbox-sms.png)

1. Trong Toolbox, làm xong bước kết nối USB rồi mở **SMS** ở cột trái.
2. Bấm **Cài module SMS**, sau đó **Khởi động lại SCR01**.
3. Chờ khoảng 3 đến 5 phút. Lần đầu máy cần Internet để tải ứng dụng nhắn tin Fossify Messages.
4. Bấm **Kiểm tra trạng thái**. Thấy **Sẵn sàng gửi và nhận tin** thì nhờ ai đó nhắn thử.

Đọc và gửi tin tại **Ứng dụng → Tin nhắn**. Đổi SIM không cần cài lại. Sau mỗi lần bật máy hoặc đổi SIM, chờ khoảng 3 phút rồi hãy yêu cầu mã OTP.

Không dùng Toolbox? Tải [tệp module](https://github.com/storevani/SmartRouterScr01-Community/releases/download/v1.6.0/scr01_sms-1.0.1.zip), chép vào máy và cài trong **KernelSU Next → Modules**. Nếu trước đó có module SMS khác, gỡ ra trước. Muốn bỏ thì gỡ module rồi khởi động lại, máy trở về như cũ.

<a id="use"></a>
## Cách dùng

### Tổng quan

Biểu đồ cho biết SIM đang tải lên, tải xuống bao nhiêu ngay lúc đó. Chạm đồng hồ để xem lịch âm dương. Nút xoay ở góc phải đổi giữa dọc và ngang. Khi sóng yếu, dòng **Nên đổi chỗ** hiện ra, chạm vào để tìm chỗ tốt hơn.

### Tìm chỗ bắt sóng tốt

Vào **Ứng dụng → Tìm sóng**. Đặt máy yên khoảng 30 giây ở mỗi chỗ rồi so điểm. Gần cửa sổ thường tốt hơn trong góc phòng. Điểm cao là sóng khỏe, còn tốc độ thật thì đo ở tab **Đo tốc độ**.

### Wi-Fi

- **Bật tắt:** dùng công tắc **Điểm phát** ở Tổng quan. Máy phát ở băng tần 5 GHz.
- **Đổi tên, mật khẩu, băng tần:** vào **Mạng → Điểm phát**. Các máy đang dùng sẽ mất kết nối một lúc.
- **Cho khách vào Wi-Fi:** bấm **Mã QR** để khách quét. Mã có chứa mật khẩu nên đừng chụp rồi đăng lên mạng.
- **Xem ai đang dùng:** vào **Mạng → Thiết bị**.
- **Thiết bị cũ không thấy Wi-Fi?** Có thể máy đó không bắt được 5 GHz, hãy đổi sang 2,4 GHz.

### Đo tốc độ

| Kiểu đo | Tốn tối đa | Dùng khi |
|---|---:|---|
| Tiết kiệm | 55 MB | Xem nhanh |
| Chuẩn | 280 MB | So sánh chỗ này với chỗ khác |
| Mạng nhanh | 1 GB | Sóng 5G thật khỏe, gói data thoải mái |

Phép đo dùng data của SIM. **Trễ khi tải** cao nghĩa là gọi video hoặc chơi game sẽ giật khi có người tải nặng.

### Data của SIM

Gõ **Dữ liệu SIM** vào ô tìm kiếm ở tab **Ứng dụng**, mở ra rồi nhập hạn mức và ngày bắt đầu chu kỳ theo gói cước. Số trên máy để tham khảo, số chính xác xem ở ứng dụng nhà mạng.

### Cắm sạc cả ngày

Vào **Ứng dụng → Pin và màn hình**, chọn mức **Giới hạn sạc** 80%. Pin không bị giữ ở 100% nên bền hơn.

### VPN và mạng riêng

Cài NetBird hoặc Tailscale trong Toolbox, đăng nhập và bật VPN ngay trên SCR01. Muốn điện thoại, máy tính nối Wi-Fi cũng vào được mạng riêng, mở **Mạng → Chia sẻ VPN qua Wi-Fi** và bấm bật.

Khi bật chia sẻ, **mọi máy** đang nối Wi-Fi đều vào được mạng riêng của bạn, nên chỉ bật khi tin tưởng tất cả. Internet vẫn đi qua SIM như thường. Tắt chia sẻ trước khi đổi VPN hoặc cập nhật ứng dụng.

### Màn hình khóa, giao diện, sao lưu

- **Giao diện:** chọn Noel, Tết hoặc Cổ điển. Tắt **Hiệu ứng chuyển động** nếu thích ảnh tĩnh.
- **Màn hình khóa:** hiện đồng hồ lớn và lịch âm khi khóa máy.
- **Cấu hình nhanh:** đổi độ sáng và mức tiết kiệm pin chỉ bằng một lần chọn.
- **Sao lưu:** lưu các tùy chọn ra tệp để dùng lại sau này.
- **TTL máy khách:** dành cho người đã biết mình cần gì, mặc định tắt. Một số gói cước hạn chế chia sẻ mạng, hãy xem điều khoản.

<a id="update"></a>
## Cập nhật

**Ngay trên SCR01:** vào **Ứng dụng → Cập nhật**. Có bản mới thì bấm **Tải bản cập nhật**, rồi **Cài đặt**. Lần đầu Android hỏi quyền cài ứng dụng, bạn bật cho Smart Router là được. Mất mạng giữa chừng vẫn tải tiếp được.

<p align="center"><img src="images/update.jpg" width="31%" alt="Mục Cập nhật trên SCR01 báo có bản mới"></p>

**Bằng máy tính:** mở **Cập nhật** trong Toolbox. Toolbox tự kiểm tra bản mới của chính nó và của Smart Router.

![Trang Cập nhật trong Toolbox](images/toolbox-update.png)

Dữ liệu và tùy chọn được giữ nguyên. Ứng dụng chỉ nhận bản do đúng tác giả ký, tệp bị sửa sẽ bị từ chối. Nếu trong **Ứng dụng** chưa có mục Cập nhật, bạn cập nhật bằng Toolbox một lần, từ đó về sau làm ngay trên máy.

<a id="help"></a>
## Gặp lỗi?

| Hiện tượng | Thử cách này |
|---|---|
| Toolbox không thấy SCR01 | Đổi cáp, đổi cổng USB, cắm thẳng vào máy tính. Cài [driver USB của Samsung](https://developer.samsung.com/android-usb-driver). |
| Báo chưa cấp quyền USB | Mở khóa màn hình SCR01, chọn đồng ý gỡ lỗi USB rồi kiểm tra lại. |
| Ô Root chưa sẵn sàng | Chờ vài phút sau khi bật máy, xem lại quyền trong KernelSU Next. Vẫn chưa được thì khởi động lại. |
| Không nhận được tin nhắn | Chờ 3 phút sau khi bật máy, rồi bấm **Kiểm tra trạng thái** trong Toolbox. Lắp SIM sang điện thoại khác để thử. |
| Không cài được vì khác chữ ký | Máy đang có bản từ nguồn khác. Đừng vội gỡ kẻo mất dữ liệu, hãy sao lưu và nhắn mình. |
| Đo tốc độ báo giới hạn | Máy chủ đo tạm chặn vì nhiều lượt. Chờ vài phút hoặc đo bằng Ookla. |
| Muốn về giao diện Samsung | Toolbox, bước **Màn hình chính**, bấm **Khôi phục HOME Samsung**. |

Vẫn chưa xong? [Báo lỗi tại đây](https://github.com/storevani/SmartRouterScr01-Community/issues), kể bạn đã làm gì và máy báo gì. Nhớ che IMEI, số điện thoại, mật khẩu, mã QR Wi-Fi và nội dung tin nhắn trong ảnh.

<a id="coffee"></a>
## ☕ Mời mình ly cà phê

Smart Router miễn phí. Nếu thấy hữu ích, bạn có thể mời mình một ly cà phê. Không bắt buộc, chia sẻ cho bạn bè cũng là ủng hộ rồi!

| Quét bằng ứng dụng ngân hàng | Người nhận |
|---|---|
| ![VietQR MB Bank của Nguyễn Mạnh Cường](images/coffee.png) | **MB Bank** <br> **NGUYEN MANH CUONG** <br> Số tài khoản **999939666** |

**Tác giả:** Nguyễn Mạnh Cường · [luomdeal.com](https://luomdeal.com/) · [Facebook](https://www.facebook.com/huntercomeback123)

**Cảm ơn:** [27Aaron](https://github.com/27Aaron/SCR01-SMS-Receive) với SMS Receive, nền tảng của module SMS (giấy phép MIT) · [hackintoanetwork](https://github.com/hackintoanetwork/SCRoot) với SCRoot · [Fossify](https://github.com/FossifyOrg/Messages) với ứng dụng nhắn tin.

<details>
<summary>Dành cho người muốn tự dựng</summary>

Cần JDK 17 và Android SDK 35. Mở thư mục này bằng Android Studio hoặc chạy `gradle :app:assembleRelease`. Bản tự dựng có chữ ký khác nên không cài đè lên bản phát hành được, và không nhận cập nhật của bản phát hành. Mã Toolbox nằm trong `windows`, mã module SMS trong `modules/scr01_sms`.

</details>

# Smart Router SCR01

[English](README.md) · **Tiếng Việt**

![Tổng quan, Màn hình khóa, Đo tốc độ và Ứng dụng của Smart Router trên SCR01](docs/readme/vi/banner.jpg)

**Chiếc Samsung SCR01 của bạn có màn hình, sao chỉ để nó phát Wi-Fi?**

Smart Router biến màn hình đó thành bảng điều khiển dễ hiểu, có tiếng Việt và tiếng Anh: nhìn là biết mạng nhanh hay chậm, sóng mạnh hay yếu, ai đang dùng Wi-Fi, SIM còn bao nhiêu data. Màn hình khóa cũng hữu ích hơn, có lịch, thời tiết, Wi-Fi và data. Máy đã root còn gửi và nhận được tin nhắn, kể cả mã OTP.

Ứng dụng miễn phí, cài bằng máy tính Windows qua cáp USB. Không cần biết lập trình, không cần gõ lệnh.

### [⬇ Tải Toolbox cho Windows](https://github.com/storevani/SmartRouterScr01-Community/releases/latest)

Chọn tệp tên `SCR01-Toolbox`. Đã biết cách cài APK thì chọn `SmartRouter-SCR01`.

**[👥 Tham gia nhóm Facebook](https://www.facebook.com/share/g/1MNCpGcy7r/)** để nhận bản cập nhật mới và được các thành viên hỗ trợ.

[Làm được gì](#features) · [Cài đặt](#install) · [Root](#root) · [Tin nhắn SMS](#sms) · [Cách dùng](#use) · [Cập nhật](#update) · [Gặp lỗi](#help) · [Mời cà phê](#coffee)

<a id="features"></a>
## Làm được gì?

| | Không cần root | Cần root |
|---|---|---|
| **Mạng** | Xem tốc độ theo thời gian thực, đo tốc độ, đo độ trễ | Bật tắt Wi-Fi, đổi tên, mật khẩu, băng tần, tạo mã QR kết nối |
| **USB** | | Chia sẻ mạng của SIM cho máy tính qua cáp USB |
| **Sóng** | Chấm điểm sóng để tìm chỗ đặt máy tốt nhất | |
| **SIM** | Theo dõi data đã dùng, đặt hạn mức | Gửi và nhận SMS, mã OTP |
| **VPN** | Dùng NetBird hoặc Tailscale trên máy | Chia sẻ mạng riêng cho các máy nối Wi-Fi |
| **Pin** | Xem pin, nhiệt độ, chỉnh độ sáng | Giữ pin ở 70, 80 hoặc 90% khi cắm sạc cả ngày |
| **Màn hình khóa** | Ba mẫu, ảnh của bạn, đồng hồ, lịch âm dương, thời tiết, data | Số máy đang nối Wi-Fi, hiện ngay khi khóa từ mọi ứng dụng |
| **Giao diện** | Năm mới 2027, Tết, Noel, Cổ điển. Tiếng Việt và tiếng Anh. Lịch âm dương | |

### Năm mới 2027, có sáng và tối

<p align="center">
<img src="docs/readme/vi/home.jpg" width="31%" alt="Giao diện Năm mới 2027, nền sáng">
<img src="docs/readme/vi/home-dark.jpg" width="31%" alt="Giao diện Năm mới 2027, nền tối">
<img src="docs/readme/vi/theme.jpg" width="31%" alt="Chọn giao diện">
</p>

### Màn hình khóa có ích hơn

Nhấc máy lên là thấy giờ, lịch, thời tiết, số máy đang nối Wi-Fi và data hôm nay, không cần mở khóa. Có ba mẫu, dùng ảnh của bạn làm nền cũng được. [Xem cách bật](#lock)

![Ba mẫu màn hình khóa: Thẻ kính, Ảnh lớn, Bảng tin](docs/readme/vi/lock.jpg)

### Đặt dọc hay ngang đều đẹp

<p align="center"><img src="docs/readme/vi/home-wide.jpg" width="75%" alt="Giao diện Năm mới 2027 khi đặt máy nằm ngang"></p>

### Vài công cụ hay dùng

<p align="center">
<img src="docs/readme/vi/signal.jpg" width="31%" alt="Tìm vị trí bắt sóng tốt">
<img src="docs/readme/vi/battery.jpg" width="31%" alt="Giới hạn sạc và độ sáng">
<img src="docs/readme/vi/usb.jpg" width="31%" alt="Chia sẻ mạng cho máy tính qua cáp USB">
</p>

<a id="install"></a>
## Cài đặt

**Bạn cần:** một chiếc **Samsung SCR01** (Android 11), máy tính Windows 10 hoặc 11, cáp USB truyền được dữ liệu và Internet. Ứng dụng chỉ dành cho SCR01, đừng cài lên máy khác.

![Trang đầu của Toolbox](docs/readme/vi/toolbox.png)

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

Root là quyền cao nhất trên máy. Smart Router cần quyền này để điều khiển Wi-Fi, SMS, chia sẻ USB và pin. Không root, bạn vẫn dùng được các tính năng ở cột "Không cần root".

Máy được root bằng [SCRoot](https://github.com/hackintoanetwork/SCRoot), công cụ của một tác giả khác. Toolbox không tự root máy. Hãy làm theo đúng hướng dẫn của tác giả, phần dưới đây là những điều nên biết từ quá trình mình dùng.

### Trước khi root

- **Hiểu rủi ro.** SCRoot khai thác lỗi của hệ thống. Máy có thể treo, tự khởi động lại, mất dữ liệu và có thể ảnh hưởng bảo hành. Root cũng làm lớp bảo vệ của Android yếu đi. Nếu máy là của công ty hoặc nhà mạng cho thuê, đừng làm.
- **Kiểm tra phiên bản phần mềm.** Mình chỉ thử trên **SCR01KDU1AVK2**. Máy bạn khác bản này thì chỉ làm khi tác giả SCRoot ghi là có hỗ trợ.
- **Chỉ tải từ trang của tác giả**, mục Releases. Đừng dùng tệp được gửi lại qua tin nhắn hay bản đang thử chưa phát hành.
- **Sạc pin trên 50%**, sao lưu những gì cần giữ, và để giao diện Samsung làm màn hình chính trong lúc root.

### Cấp quyền cho Smart Router

1. Root xong, trên SCR01 mở **KernelSU Next → Superuser**, tìm **Smart Router Scr01** và bật quyền.
2. Quay lại Smart Router. Ô **Root** ở Tổng quan hiện **Sẵn sàng** là được.
3. Chỉ cấp quyền root cho ứng dụng bạn biết rõ.

### Sau khi root, mỗi lần bật máy

- **Đừng bấm gì khoảng 20 đến 30 giây.** Giao diện Samsung hiện lên trước để máy nhận quyền root, sau đó mới về Smart Router. Bấm sớm có thể làm root lỗi. Có lúc phải chờ đến 3 phút thì quyền mới sẵn sàng.
- **Root là tạm thời**, tắt máy là mất. SCRoot tự làm lại khi bật máy nếu bạn để tùy chọn tự động. Thỉnh thoảng lần tự làm lại bị lỗi, khởi động lại thường là được.
- **Máy treo hoặc màn hình loạn màu** trong vài phút đầu: giữ nút nguồn để tắt, rồi bật lại.
- **Đừng gỡ hoặc tắt giao diện gốc của Samsung.** SCRoot cần nó khi khởi động.
- **Đừng cập nhật phần mềm hệ thống** khi chưa biết SCRoot còn hỗ trợ bản mới hay không.

<a id="sms"></a>
## Gửi và nhận SMS, mã OTP

Bình thường SCR01 không dùng được tin nhắn vì tính năng này bị tắt sẵn. Module **SCR01 SMS** mở lại nó, đã tối ưu để dùng được với hầu hết nhà mạng trên thế giới.

| Nhà mạng | Kết quả |
|---|---|
| Viettel | Gửi và nhận tốt |
| MobiFone | Gửi và nhận tốt |
| VinaPhone | Gửi và nhận tốt |
| Rakuten Mobile (Nhật Bản) | Gửi và nhận tốt |

Nhà mạng của bạn chưa dùng được? [Nhắn mình](https://www.facebook.com/huntercomeback123) hoặc [báo lỗi tại đây](https://github.com/storevani/SmartRouterScr01-Community/issues), kèm tên nhà mạng và quốc gia, mình sẽ tìm cách sửa.

**Cần có:** máy đã root, phần mềm hệ thống **SCR01KDU1AVK2**, SIM nhắn tin được.

![Trang SMS trong Toolbox](docs/readme/vi/toolbox-sms.png)

1. Trong Toolbox, làm xong bước kết nối USB rồi mở **SMS** ở cột trái.
2. Bấm **Cài module SMS**, sau đó **Khởi động lại SCR01**.
3. Chờ khoảng 3 đến 5 phút. Lần đầu máy cần Internet để tải ứng dụng nhắn tin Fossify Messages.
4. Bấm **Kiểm tra trạng thái**. Thấy **Sẵn sàng gửi và nhận tin** thì nhờ ai đó nhắn thử.

Đọc và gửi tin tại **Ứng dụng → Tin nhắn**. Đổi SIM không cần cài lại. Sau mỗi lần bật máy hoặc đổi SIM, chờ khoảng 3 phút rồi hãy yêu cầu mã OTP.

Không dùng Toolbox? Tải tệp `scr01_sms` ở [trang tải về](https://github.com/storevani/SmartRouterScr01-Community/releases/latest), chép vào máy và cài trong **KernelSU Next → Modules**. Nếu trước đó có module SMS khác, gỡ ra trước. Muốn bỏ thì gỡ module rồi khởi động lại, máy trở về như cũ.

<a id="use"></a>
## Cách dùng

### Ngôn ngữ

Lần đầu mở, ứng dụng hỏi bạn dùng tiếng nào. Muốn đổi sau này, bấm **VI / EN** ở đầu tab **Ứng dụng**. Toolbox cũng có nút này ở góc dưới bên trái.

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

### Chia sẻ mạng qua USB

1. Cắm SCR01 vào máy tính bằng cáp truyền được dữ liệu.
2. Vào **Mạng → Chia sẻ qua USB** và bật **Chia sẻ mạng cho máy tính**.
3. Chờ vài giây. Máy tính sẽ dùng mạng của SIM qua cáp.
4. Dùng xong thì tắt đi rồi hãy rút cáp.

Trên máy đã root, hãy dùng nút này thay cho nút USB của Samsung, vì nút của Samsung có thể làm treo cổng USB.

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

<a id="lock"></a>
### Màn hình khóa

<p align="center"><img src="docs/readme/vi/lockset.jpg" width="31%" alt="Cài đặt màn hình khóa"></p>

Vào **Ứng dụng → Màn hình khóa**, bật **Màn hình khóa Smart Router** rồi chọn mẫu bạn thích.

- **Ảnh nền:** bấm **Chọn ảnh** để dùng ảnh trong máy, hoặc **Theo giao diện** để dùng tranh có sẵn. Chép ảnh từ máy tính sang thư mục **Download** của SCR01 nếu máy chưa có ảnh nào.
- **Thời tiết:** bấm **Chọn thành phố**, gõ tên và chọn trong danh sách. Ứng dụng không dùng GPS.
- **Thông tin muốn hiện:** bật tắt riêng Wi-Fi và sóng, data, lịch âm, số tin nhắn mới. Mục tin nhắn chỉ đếm số tin, không hiện nội dung, và cần bật Smart Router trong **Truy cập thông báo**.

**Hiện khi khóa từ mọi ứng dụng**

Bình thường, màn khóa này chỉ hiện nếu bạn đang mở Smart Router lúc tắt màn hình. Muốn nó hiện cả khi đang dùng ứng dụng khác:

1. Trong **Ứng dụng → Màn hình khóa**, kéo xuống và bật **Hiện khi khóa từ mọi ứng dụng**.
2. Bấm **Mở phần cấp quyền**. Android mở trang **Display over other apps** (hiển thị trên ứng dụng khác).
3. Chạm **Smart Router Scr01** và bật **Allow display over other apps**.
4. Quay lại Smart Router, rồi khóa máy từ một ứng dụng khác để thử. Vuốt lên là về đúng ứng dụng đang dùng dở.

Chỉ cần cấp quyền một lần. Khi bật, thanh thông báo có thêm một dòng nhỏ của Smart Router, đó là bình thường. Đổi ý thì tắt công tắc ở bước 1. Mã PIN hoặc hình vẽ của máy, nếu có, vẫn do Android hỏi như cũ.

Sau khi bật máy, màn khóa này cần vài phút mới chạy, lâu nhất khoảng 5 phút. Trong lúc đó bạn sẽ thấy màn khóa Samsung.

Màn khóa này không hiện thông báo của ứng dụng khác. Cần xem thông báo thì vuốt lên mở khóa trước.

### Giao diện, sao lưu

- **Giao diện:** chọn Năm mới 2027, Tết, Noel hoặc Cổ điển. Tắt **Hiệu ứng chuyển động** nếu thích ảnh tĩnh.
- **Cấu hình nhanh:** đổi độ sáng và mức tiết kiệm pin chỉ bằng một lần chọn.
- **Sao lưu:** lưu các tùy chọn ra tệp để dùng lại sau này.
- **TTL máy khách:** dành cho người đã biết mình cần gì, mặc định tắt. Một số gói cước hạn chế chia sẻ mạng, hãy xem điều khoản.

<a id="update"></a>
## Cập nhật

**Ngay trên SCR01:** vào **Ứng dụng → Cập nhật**. Có bản mới thì bấm **Tải bản cập nhật**, rồi **Cài đặt**. Lần đầu Android hỏi quyền cài ứng dụng, bạn bật cho Smart Router là được. Mất mạng giữa chừng vẫn tải tiếp được.

**Bằng máy tính:** mở **Cập nhật** trong Toolbox. Toolbox tự kiểm tra bản mới của chính nó và của Smart Router.

![Trang Cập nhật trong Toolbox](docs/readme/vi/toolbox-update.png)

Dữ liệu và tùy chọn được giữ nguyên. Ứng dụng chỉ nhận bản do đúng tác giả ký, tệp bị sửa sẽ bị từ chối. Nếu trong **Ứng dụng** chưa có mục Cập nhật, bạn cập nhật bằng Toolbox một lần, từ đó về sau làm ngay trên máy.

<a id="help"></a>
## Gặp lỗi?

### Cài đặt và cắm cáp

| Hiện tượng | Thử cách này |
|---|---|
| Windows cảnh báo khi mở Toolbox | Chỉ dùng tệp tải từ trang này, có thể đối chiếu mã SHA-256 như ở mục Cài đặt. |
| Toolbox không thấy SCR01 | Đổi cáp (nhiều cáp chỉ sạc), đổi cổng USB, cắm thẳng vào máy tính. Cài [driver USB của Samsung](https://developer.samsung.com/android-usb-driver). |
| Báo chưa cấp quyền USB | Mở khóa màn hình SCR01, chọn đồng ý gỡ lỗi USB rồi kiểm tra lại. |
| Không cài được vì khác chữ ký | Máy đang có bản từ nguồn khác. Đừng vội gỡ kẻo mất dữ liệu, hãy sao lưu và nhắn mình. |

### Root

| Hiện tượng | Thử cách này |
|---|---|
| Báo **Automatic root failed** | Khởi động lại, chờ máy ổn định, đừng bấm gì trong lúc Samsung hiện lên. |
| Ô Root chưa sẵn sàng | Chờ khoảng 3 phút. Xem Smart Router còn được bật trong **KernelSU Next → Superuser** không. Vẫn chưa được thì khởi động lại. |
| Smart Router không tự hiện sau khi bật máy | Chờ 1 đến 2 phút rồi bấm Home. Kiểm tra Smart Router có đang là màn hình chính không (Toolbox, bước 7). |
| Nối SCR01 vào Wi-Fi khác thì tự tắt sau vài giây | Lỗi đã biết của SCRoot 1.1.1. Điểm phát vẫn dùng bình thường. Chờ tác giả phát hành bản mới. |
| Bật chia sẻ USB của Samsung thì mất kết nối, nút bị mờ | Lỗi thường gặp trên máy đã root. Dùng **Mạng → Chia sẻ qua USB** của Smart Router. Đã kẹt thì bấm **Khôi phục cổng USB**, chưa được thì khởi động lại. |
| Bật tắt gỡ lỗi USB hoặc đổi chế độ USB rồi máy tính không thấy máy | Khởi động lại SCR01. |

### Sóng, Wi-Fi và tin nhắn

| Hiện tượng | Thử cách này |
|---|---|
| Vừa bật máy, Samsung hỏi chọn 2,4 hay 5 GHz | Chọn 5 GHz. Bảng này có thể hiện khi lần dùng trước máy không có root. |
| Điểm phát không bật được | Tắt rồi bật lại. Nơi bạn ở không cho dùng 5 GHz thì chọn 2,4 GHz. |
| Thiết bị cũ không thấy Wi-Fi | Chuyển điểm phát sang 2,4 GHz. |
| Mạng chậm, sóng yếu | Dùng **Tìm sóng** để đổi chỗ đặt máy, rồi đo lại tốc độ. |
| Không nhận được tin nhắn | Chờ 3 phút sau khi bật máy hoặc đổi SIM, rồi bấm **Kiểm tra trạng thái** trong Toolbox. Lắp SIM sang điện thoại khác để thử. |
| Gửi tin báo dịch vụ không khả dụng | Cũng kiểm tra trạng thái module như trên, khởi động lại. Vẫn lỗi thì gửi mình tên nhà mạng và quốc gia. |

### Khác

| Hiện tượng | Thử cách này |
|---|---|
| Khóa từ ứng dụng khác vẫn ra màn khóa Samsung | Bật **Hiện khi khóa từ mọi ứng dụng** và cấp quyền như mục [Màn hình khóa](#lock). Vừa bật máy thì chờ khoảng 5 phút. |
| Màn khóa không có thời tiết | Chọn thành phố trong **Ứng dụng → Màn hình khóa** và kiểm tra Internet. |
| Không có Bluetooth | Phần mềm của máy đã tắt Bluetooth, Smart Router không bật được. |
| Đo tốc độ báo giới hạn | Máy chủ đo tạm chặn vì nhiều lượt. Chờ vài phút hoặc đo bằng Ookla. |
| Muốn về giao diện Samsung | Toolbox, bước **Màn hình chính**, bấm **Khôi phục HOME Samsung**. |

Vẫn chưa xong? Hỏi trong [nhóm Facebook](https://www.facebook.com/share/g/1MNCpGcy7r/), hoặc [báo lỗi tại đây](https://github.com/storevani/SmartRouterScr01-Community/issues), kể bạn đã làm gì và máy báo gì. Nhớ che IMEI, số điện thoại, mật khẩu, mã QR Wi-Fi và nội dung tin nhắn trong ảnh.

<a id="coffee"></a>
## ☕ Mời mình ly cà phê

Smart Router miễn phí. Nếu thấy hữu ích, bạn có thể mời mình một ly cà phê. Không bắt buộc, chia sẻ cho bạn bè cũng là ủng hộ rồi!

| Quét bằng ứng dụng ngân hàng | Người nhận |
|---|---|
| ![VietQR MB Bank của Nguyễn Mạnh Cường](docs/readme/vi/coffee.png) | **MB Bank** <br> **NGUYEN MANH CUONG** <br> Số tài khoản **999939666** |

Cách khác: **[♥ GitHub Sponsors](https://github.com/sponsors/cuongtb94)** · **[☕ Ko-fi](https://ko-fi.com/cuongtb94)**

**Tác giả:** Nguyễn Mạnh Cường · [luomdeal.com](https://luomdeal.com/) · [Facebook](https://www.facebook.com/huntercomeback123)

**Thời tiết:** dữ liệu từ [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0).

**Cảm ơn:** [27Aaron](https://github.com/27Aaron/SCR01-SMS-Receive) với SMS Receive, nền tảng của module SMS ([giấy phép MIT](licenses/SCR01-SMS-Receive.txt)) · [hackintoanetwork](https://github.com/hackintoanetwork/SCRoot) với SCRoot · [Fossify](https://github.com/FossifyOrg/Messages) với ứng dụng nhắn tin.

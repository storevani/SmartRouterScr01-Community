using System;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;

partial class Wizard {
    const string Facebook="https://www.facebook.com/huntercomeback123";

    void CoffeePage() {
        Heading("Mời mình một ly cà phê","Bạn có thể ủng hộ Smart Router qua MB Bank nếu muốn.");
        var bitmap=new BitmapImage();
        using(var stream=typeof(Wizard).Assembly.GetManifestResourceStream("Coffee.png")) {
            bitmap.BeginInit();
            bitmap.CacheOption=BitmapCacheOption.OnLoad;
            bitmap.StreamSource=stream;
            bitmap.EndInit();
        }
        var qr=new Image {Source=bitmap,Width=256,Height=256,SnapsToDevicePixels=true};
        RenderOptions.SetBitmapScalingMode(qr,BitmapScalingMode.NearestNeighbor);
        var card=Card(qr,"#FFFFFF",5);
        card.ClipToBounds=true;
        card.Margin=new Thickness(0,6,18,6);
        var info=new StackPanel {Width=292,VerticalAlignment=VerticalAlignment.Center};
        info.Children.Add(Text("MB Bank",22,Lime,true));
        info.Children.Add(Text("NGUYEN MANH CUONG",18,White,true));
        info.Children.Add(Text("Số tài khoản",14,Muted));
        info.Children.Add(Text(BuildInfo.Account,30,White,true));
        info.Children.Add(Btn("Sao chép số tài khoản",()=>{
            try {
                Clipboard.SetText(BuildInfo.Account);
                status.Text="Đã sao chép số tài khoản MB Bank.";
            } catch(System.Runtime.InteropServices.ExternalException) {
                status.Text="Chưa sao chép được. Hãy thử lại hoặc nhập số tài khoản trên màn hình.";
            }
        },true));
        var payment=new WrapPanel {Margin=new Thickness(0,8,0,4)};
        payment.Children.Add(card);
        payment.Children.Add(info);
        body.Children.Add(payment);
        Note("Cảm ơn bạn đã đồng hành!","Mỗi ly cà phê giúp mình có thêm động lực chăm chút cho Smart Router.");
        Link("Gặp Nguyễn Mạnh Cường trên Facebook",Facebook);
        status.Text="Quét VietQR bằng ứng dụng ngân hàng. Kiểm tra tên người nhận và số tài khoản trước khi chuyển.";
    }
}

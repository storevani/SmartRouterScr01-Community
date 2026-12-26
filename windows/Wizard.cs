using System;
using System.IO;
using System.Net;
using System.Diagnostics;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;

partial class Wizard : Window {
    static readonly string[] steps={"Bắt đầu","Chuẩn bị ADB","Kết nối USB","Quyền root","VPN tùy chọn","Smart Router","Màn hình chính","Cách sử dụng"};
    const string Lime="#B9F578",White="#F0F5FC",Muted="#B2BFD1",PanelColor="#1C293B",Purple="#C6B6FF";
    readonly Device device;
    readonly Grid layout=new Grid();
    readonly StackPanel body=new StackPanel(),rail=new StackPanel();
    readonly TextBlock status=Text("",14,Muted);
    readonly string[] results=new string[12];
    readonly bool[] ok=new bool[12];
    int page;
    bool busy;
    System.Threading.CancellationTokenSource watch;
    bool guide;
    void StopWatch() {
        if(watch==null)return;
        watch.Cancel();
        watch=null;
        results[3]="Đã dừng theo dõi. Bạn có thể kiểm tra lại khi sẵn sàng.";
    }
    async void WatchRoot() {
        if(watch!=null || busy || page!=3)return;
        ok[3]=false;
        var source=new System.Threading.CancellationTokenSource();
        watch=source;
        var token=source.Token;
        var timer=Stopwatch.StartNew();
        ShowPage(3);
        status.Text="Đang xác nhận kết nối USB…";
        status.Foreground=BrushOf(Purple);
        try {
            string original=await Task.Run(()=>device.RootDevice(),token);
            while(timer.Elapsed.TotalMinutes<5) {
                token.ThrowIfCancellationRequested();
                status.Text="Đang kiểm tra quyền. Nếu SCR01 hỏi, hãy xem yêu cầu trên màn hình máy.";
                Device.Access? access=null;
                try {access=await Task.Run(()=>device.Probe(original,token),token);}
                catch(InvalidOperationException error) {
                    if(error is Device.ChangedDevice)throw;
                    token.ThrowIfCancellationRequested();
                    status.Text=error.Message+" Kiểm tra lại sau 5 giây.";
                }
                if(access==null) {
                    await Task.Delay(5000,token);
                    continue;
                }
                token.ThrowIfCancellationRequested();
                if(access==Device.Access.Ready) {
                    ok[3]=true;
                    results[3]="ADB có quyền root. Smart Router cần được cấp quyền riêng trên máy.";
                    watch=null;
                    ShowPage(4);
                    status.Text=results[3]+" Bạn có thể bỏ qua VPN.";
                    status.Foreground=BrushOf(Lime);
                    return;
                }
                if(access==Device.Access.Unconfirmed)
                    throw new InvalidOperationException("Chưa xác nhận được quyền. Xem yêu cầu trên SCR01 rồi bấm kiểm tra lại hoặc bỏ qua.");
                status.Text="Chờ máy khởi động và nhận quyền… "+(int)timer.Elapsed.TotalSeconds+" giây. Kiểm tra lại sau 5 giây.";
                await Task.Delay(5000,token);
            }
            results[3]="Đã chờ 5 phút. Kiểm tra kết nối USB rồi thử lại hoặc bỏ qua.";
        } catch(OperationCanceledException) {
        } catch(InvalidOperationException ex) {if(!token.IsCancellationRequested)results[3]=ex.Message;}
        catch(Exception) {if(!token.IsCancellationRequested)results[3]="Không kiểm tra được ADB. Quay lại bước 2 để chuẩn bị công cụ.";}
        finally {
            if(watch==source) {watch=null; ShowPage(3);}
            source.Dispose();
        }
    }
    static Brush BrushOf(string color) {return new SolidColorBrush((Color)ColorConverter.ConvertFromString(color));}
    static TextBlock Text(string value,int size,string color,bool bold=false) {
        return new TextBlock {Text=value,FontSize=size,Foreground=BrushOf(color),TextWrapping=TextWrapping.Wrap,
            FontWeight=bold?FontWeights.SemiBold:FontWeights.Normal,Margin=new Thickness(0,4,0,5)};
    }
    static Border Card(UIElement child,string color,int padding) {
        return new Border {Child=child,Background=BrushOf(color),CornerRadius=new CornerRadius(14),Padding=new Thickness(padding),Margin=new Thickness(0,6,0,6)};
    }
    static Button Btn(string label,Action click,bool primary=false) {
        var b=new Button {Content=label,FontSize=15,FontWeight=FontWeights.SemiBold,Cursor=System.Windows.Input.Cursors.Hand,
            Background=BrushOf(primary?Lime:"#273750"),Foreground=BrushOf(primary?"#142312":White),
            Padding=new Thickness(18,11,18,11),Margin=new Thickness(0,4,8,4)};
        var outer=new FrameworkElementFactory(typeof(Border));
        outer.SetValue(Border.CornerRadiusProperty,new CornerRadius(10));
        outer.SetValue(Border.BackgroundProperty,new TemplateBindingExtension(Button.BackgroundProperty));
        outer.SetValue(Border.PaddingProperty,new TemplateBindingExtension(Button.PaddingProperty));
        outer.AppendChild(new FrameworkElementFactory(typeof(ContentPresenter)));
        b.Template=new ControlTemplate(typeof(Button)){VisualTree=outer};
        b.MouseEnter+=(s,e)=>b.Opacity=.76;
        b.MouseLeave+=(s,e)=>b.Opacity=1;
        b.Click+=(s,e)=>click();
        return b;
    }
    Wizard() {
        device=new Device(x=>Dispatcher.Invoke(()=>status.Text=x));
        Title="Smart Router   /   SCR01 Toolbox     •     "+BuildInfo.Tool+" Community";
        Width=Math.Min(1010,SystemParameters.WorkArea.Width);Height=Math.Min(720,SystemParameters.WorkArea.Height);
        MinWidth=735; MinHeight=505; WindowStartupLocation=WindowStartupLocation.CenterScreen;
        FontFamily=new FontFamily("Segoe UI");Background=BrushOf("#0C1422");
        layout.Background=Background;
        layout.ColumnDefinitions.Add(new ColumnDefinition{Width=new GridLength(255)});
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        rail.Margin=new Thickness(20,22,16,18);
        layout.Children.Add(new ScrollViewer {Content=rail,Background=BrushOf("#131E30"),VerticalScrollBarVisibility=ScrollBarVisibility.Auto});
        var right=new DockPanel{Margin=new Thickness(32,20,32,20)};
        Grid.SetColumn(right,1);layout.Children.Add(right);
        var footer=Card(status,"#182538",12);
        DockPanel.SetDock(footer,Dock.Bottom); right.Children.Add(footer);
        right.Children.Add(new ScrollViewer{Content=body,VerticalScrollBarVisibility=ScrollBarVisibility.Auto});
        Content=layout;
        Closing+=(s,e)=>{if(busy)e.Cancel=true;else StopWatch();};
        ShowPage(0);
    }
    void Heading(string title,string subtitle) {
        body.Children.Add(Text(title,30,White,true));
        body.Children.Add(Text(subtitle,16,Muted));
    }
    void Note(string title,string line) {
        var group=new StackPanel();
        group.Children.Add(Text(title,16,White,true));group.Children.Add(Text(line,15,Muted));
        body.Children.Add(Card(group,PanelColor,15));
    }
    Button Web(string title,string address) {
        return Btn(title+"  ↗",()=>{try{Process.Start(new ProcessStartInfo(address){UseShellExecute=true});}catch{status.Text="Không mở được trình duyệt.";} });
    }
    void Link(string title,string address) {body.Children.Add(Web(title,address));}
    void Work(string title,Func<string> action,string prompt=null,bool primary=true) {
        body.Children.Add(Btn(title,()=>Run(action,prompt),primary));
    }
    async void Run(Func<string> action,string prompt) {
        if(busy || (prompt!=null && MessageBox.Show(this,prompt,"Xác nhận trên SCR01",MessageBoxButton.YesNo,MessageBoxImage.Question,MessageBoxResult.No)!=MessageBoxResult.Yes))return;
        busy=true; layout.IsEnabled=false; status.Text="Đang kiểm tra…";status.Foreground=BrushOf(Purple);
        try {results[page]=await Task.Run(action);ok[page]=true;}
        catch(Exception e) {
            ok[page]=false;
            results[page]=e is InvalidOperationException?e.Message:e is WebException?"Không tải được tệp. Kiểm tra Internet hoặc nguồn phát hành.":
                "Không thể hoàn tất. Giải nén vào thư mục có quyền ghi và kiểm tra tệp đang được sử dụng.";
        } finally {busy=false; layout.IsEnabled=true;ShowPage(page);}
    }
    void ShowPage(int n) {
        if(n!=3)StopWatch();
        page=n;rail.Children.Clear();body.Children.Clear();
        rail.Children.Add(Text("◈  Smart Router",23,Lime,true));
        rail.Children.Add(Text("SCR01    /    TOOLBOX",13,Muted,true));
        rail.Children.Add(new Border{Height=10});
        for(int i=0;i<steps.Length;i++) {
            int index=i;
            var item=Btn((ok[i]?"✓   ":(i+1).ToString("00")+"   ")+steps[i],()=>ShowPage(index),n==i);
            item.Margin=new Thickness(0,2,0,2);item.Padding=new Thickness(16,8,16,8);
            if(n!=i) item.Background=BrushOf("#19263A");
            item.IsEnabled=watch==null || i!=3;
            rail.Children.Add(item);
        }
        rail.Children.Add(new Border {Height=1,Background=BrushOf("#354661"),Margin=new Thickness(0,8,0,8)});
        int first=rail.Children.Count;
        rail.Children.Add(Btn("↓    Cài đặt APK",()=>ShowPage(8),n==8));
        rail.Children.Add(Btn("✉    SMS",()=>ShowPage(10),n==10));
        rail.Children.Add(Btn(device.Latest!=null && device.Latest.NewToolbox?"⟳    Cập nhật  ·  mới":"⟳    Cập nhật",()=>ShowPage(11),n==11));
        rail.Children.Add(Btn("☕   Mời cà phê",()=>ShowPage(9),n==9));
        for(int i=first;i<rail.Children.Count;i++) {
            var tool=(Button)rail.Children[i];tool.Margin=new Thickness(0,2,0,2);tool.Padding=new Thickness(16,8,16,8);
        }
        rail.Children.Add(Text("COMMUNITY  ·  "+BuildInfo.Tool,12,Purple,true));
        body.Children.Add(Text(n==11?"CÔNG CỤ    /    GITHUB":n==10?"CÔNG CỤ    /    ROOT":n==9?"ỦNG HỘ    /    VIETQR":n==8?"CÔNG CỤ    /    USB":"BƯỚC  "+(n+1)+"  /  8     •     "+steps[n].ToUpperInvariant(),13,Purple,true));
        status.Text=results[n]??"Chọn một thao tác ở trên. Bạn có thể quay lại từng bước ở cột trái.";
        status.Foreground=BrushOf(results[n]==null?Muted:ok[n]?Lime:"#FFBF84");
        switch(n) {
        case 11:
            UpdatePage();
            return;
        case 10:
            SmsPage();
            return;
        case 9:
            CoffeePage();
            return;
        case 8:
            ApkPage();
            return;
        case 0:
            Heading("Thiết lập Samsung SCR01","Cài giao diện tiếng Việt trên router của bạn. Không cần nhập lệnh.");
            Note("01    Chuẩn bị máy tính","Dùng Windows 10 hoặc 11, cáp USB truyền dữ liệu và Internet để tải ADB. Chỉ kết nối một SCR01 chạy Android 11.");
            Note("02    Chọn tính năng","Toolbox tự lấy Smart Router mới nhất khi có Internet, không có thì dùng bản đi kèm. Bạn có thể bỏ qua root, VPN và thay đổi màn hình chính.");
            Note("03    Giữ lại giao diện Samsung","Vào bước 7 để khôi phục màn hình chính Samsung khi kết nối USB vẫn hoạt động.");
            var author=new WrapPanel();
            author.Children.Add(Web("Tác giả   ·   Nguyễn Mạnh Cường",Facebook));
            author.Children.Add(Web("luomdeal.com","https://luomdeal.com/"));
            body.Children.Add(author);
            break;
        case 1:
            Heading("Chuẩn bị ADB","ADB giúp máy tính giao tiếp với SCR01 qua cáp USB.");
            Note("Google Platform Tools 37.0.3","Toolbox tải khoảng 8 MB từ Google, kiểm tra SHA-256 và giải nén cạnh file EXE. Không sửa PATH hoặc cài driver tự động.");
            Link("Xem điều khoản Android SDK","https://developer.android.com/studio/terms");
            Work("Đồng ý điều khoản và chuẩn bị ADB",device.Prepare);
            break;
        case 2:
            Heading("Kết nối bằng cáp USB","Giữ màn hình SCR01 mở khóa trong quá trình kết nối.");
            Note("1    Bật gỡ lỗi USB","Mở ☰ → About (概要) → Status (ステータス). Nếu USB Debugging bị ẩn, thử chạm 10 lần vào dòng IMEI, sau đó bật USB Debugging. Không chia sẻ ảnh trang này.");
            Note("2    Xác nhận máy tính","Cắm cáp dữ liệu. Bấm Kiểm tra bên dưới và chọn Cho phép trên SCR01 nếu nhận ra máy tính của mình. Nếu cần, bấm Kiểm tra lần nữa.");
            Work("Kiểm tra kết nối",device.Inspect);
            Link("Driver USB chính thức của Samsung","https://developer.samsung.com/android-usb-driver");
            break;
        case 3:
            Heading("Kiểm tra quyền root","Tùy chọn cho mã QR và chia sẻ VPN. Toolbox chỉ xác minh quyền hiện có.");
            Note("1    Kết nối đúng SCR01","Hoàn tất bước USB. Khi máy đã sẵn sàng, giữ cáp kết nối và mở khóa màn hình.");
            Note("2    Bắt đầu theo dõi","Toolbox sẽ kiểm tra mỗi 5 giây trong tối đa 5 phút. Khi xác nhận root, công cụ tự sang bước VPN. Không tự cài VPN.");
            if(watch==null) {
                body.Children.Add(Btn("Tự kiểm tra và chuyển bước",WatchRoot,true));
                body.Children.Add(Btn(guide?"Thu gọn hướng dẫn":"Xem hướng dẫn chi tiết",()=>{guide=!guide;ShowPage(3);}));
            } else body.Children.Add(Btn("Dừng theo dõi",()=>{StopWatch();ShowPage(3);}));
            if(guide || watch!=null) {
                Note("Nếu SCR01 vừa khởi động lại","Chờ màn hình chính xuất hiện. Đôi khi cần khoảng 3 phút để quyền sẵn sàng. Nếu có thông báo USB, chỉ chấp nhận máy tính bạn tin cậy.");
                Note("Khi được hỏi quyền","Kiểm tra đúng yêu cầu ADB trên SCR01. Nếu từ chối hoặc hết thời gian, Toolbox dừng hỏi. Bấm kiểm tra lại khi muốn tiếp tục.");
                Note("Sau khi cài ứng dụng","Mở Smart Router → Ứng dụng → Sức khỏe để kiểm tra quyền riêng của ứng dụng. Nếu không cần quyền root, chọn Bỏ qua.");
            }
            break;
        case 4:
            Heading("Chọn VPN nếu cần","Chỉ chọn một VPN. Bỏ qua bước này nếu bạn chỉ phát Wi-Fi thông thường.");
            Note("NetBird   /   0.6.5","Dùng tài khoản riêng để kết nối mạng nội bộ. Tải khoảng 232 MiB từ GitHub. Chia sẻ VPN qua Wi-Fi là tùy chọn riêng.");
            Work("Cài NetBird",()=>device.Install(1),"Tải và cài NetBird trên SCR01? Toolbox không đăng nhập hoặc bật VPN.");
            Note("Tailscale   /   1.106.7","Kết nối router với mạng riêng Tailscale. Tải từ pkgs.tailscale.com. Chỉ bật một VPN tại một thời điểm.");
            Work("Cài Tailscale",()=>device.Install(2),"Tải và cài Tailscale trên SCR01? Toolbox không đăng nhập hoặc bật VPN.",false);
            break;
        case 5:
            Heading("Cài Smart Router","Giao diện tiếng Việt cho SCR01   ·   Android 11");
            Note("Trước khi cập nhật","Tắt chia sẻ VPN trong tab Mạng. Giữ USB kết nối đến khi ứng dụng mở. Android sẽ từ chối bản khác chữ ký. Không gỡ bản cũ để xử lý lỗi.");
            Note("Bản cộng đồng","Dùng chữ ký riêng của bản cộng đồng. Nếu máy đang có bản nội bộ, hãy giữ lại bản cũ. Không gỡ ứng dụng để xử lý lỗi chữ ký.");
            Work("Cài đặt và mở ứng dụng",()=>device.Install(0),"Cài hoặc cập nhật Smart Router trên SCR01? Phiên ứng dụng đang chạy sẽ đóng.");
            Work("Chỉ mở bản đã cài",device.Open,null,false);
            break;
        case 6:
            Heading("Chọn màn hình chính","Thử giao diện trên SCR01 trước. Bạn có thể giữ Samsung làm mặc định.");
            Note("Smart Router","Sau khi chọn, bấm Home trên SCR01 để kiểm tra. Không tắt USB trước khi xác nhận màn hình mới hoạt động.");
            Work("Đặt Smart Router làm HOME",()=>device.Launcher(true),"Chuyển màn hình chính mặc định sang Smart Router?");
            Note("Samsung gốc","Nếu muốn quay lại, kết nối USB và chọn khôi phục. Thao tác giữ nguyên ứng dụng và dữ liệu.");
            Work("Khôi phục HOME Samsung",()=>device.Launcher(false),"Khôi phục Samsung làm màn hình chính?",false);
            break;
        case 7:
            Heading("Sử dụng trên SCR01","Kiểm tra trực tiếp trên máy sau khi cài. Các bước được bỏ qua không tự thực hiện.");
            Note("Cấp quyền Superuser cho Smart Router","Chỉ thực hiện trên máy đã có KernelSU Next và khi bạn tin cậy bản cài. Quyền này cho phép ứng dụng thay đổi hệ thống.\n\n1. Trên SCR01, mở Ứng dụng → KernelSU Next.\n2. Vào Superuser (Siêu người dùng), tìm Smart Router Scr01.\n3. Đối chiếu mã gói com.storevani.smartrouter.scr01 rồi bật quyền Superuser cho đúng ứng dụng và xác nhận nếu được hỏi.\n4. Trở lại Smart Router → Ứng dụng → Sức khỏe để kiểm tra. Muốn thu hồi, tắt công tắc đó trong KernelSU Next.");
            Note("Tổng quan và Wi-Fi","Bấm Ngang / Dọc để xoay. Chạm đồng hồ để mở lịch. Vào Ứng dụng → Mã QR để chia sẻ Wi-Fi với người tin cậy.");
            Note("VPN và mạng nội bộ","Mở NetBird hoặc Tailscale trong Ứng dụng, đăng nhập và xác nhận VPN. Chỉ bật Chia sẻ định tuyến VPN khi tin cậy tất cả khách Wi-Fi.");
            Note("Nhận SMS và mã OTP","Máy đã root có thể gửi và nhận tin sau khi cài module trong mục SMS ở cuối menu bên trái. Không bắt buộc.");
            Note("Kết thúc","Nếu không cần ADB nữa, tắt USB Debugging. Để đổi lại HOME, bật lại gỡ lỗi và mở bước 7.");
            break;
        }
        var nav=new WrapPanel{Margin=new Thickness(0,14,0,0)};
        if(n>0) nav.Children.Add(Btn("‹   Quay lại",()=>ShowPage(n-1)));
        if(n==7) nav.Children.Add(Btn("Đóng Toolbox",Close,true));
        else nav.Children.Add(Btn(n==0?"Bắt đầu thiết lập   →":!ok[n]&&(n==3||n==4||n==6)?"Bỏ qua   →":"Tiếp tục   →",()=>ShowPage(n+1),n==0||ok[n]));
        body.Children.Add(nav);
        var parent=body.Parent as ScrollViewer;
        if(parent!=null) parent.ScrollToTop();
    }

    [STAThread]
    public static int Main(string[] args) {
        ServicePointManager.SecurityProtocol=SecurityProtocolType.Tls12;
        if(args.Length==1 && args[0]=="--test") {
            var test=new Wizard();
            int result=Tests.Run(test.device);
            if(result!=0)return result;
            test.ShowPage(3);
            System.Threading.SynchronizationContext.SetSynchronizationContext(
                new System.Windows.Threading.DispatcherSynchronizationContext(test.Dispatcher));
            test.WatchRoot();
            var frame=new System.Windows.Threading.DispatcherFrame();
            var tick=new System.Windows.Threading.DispatcherTimer();
            var elapsed=Stopwatch.StartNew();
            tick.Interval=TimeSpan.FromMilliseconds(20);
            tick.Tick+=(s,e)=>{if(test.watch==null || elapsed.Elapsed.TotalSeconds>5)frame.Continue=false;};
            tick.Start();
            System.Windows.Threading.Dispatcher.PushFrame(frame);
            tick.Stop();
            return test.page==4 && test.ok[3] && test.watch==null ? 0 : 14;
        }
        if(args.Length==1 && args[0]=="--check-adb-cache") {
            if(!File.Exists(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"SCR01-data","platform-tools.zip")))return 4;
            try { new Device(delegate(string message){}).Prepare(); return 0; }
            catch {return 5;}
        }
        var window=new Wizard();
        if(args.Length==1 && args[0]=="--preview") {
            for(int i=0;i<13;i++) {
                if(i==9) {
                    var sample=Path.Combine(Path.GetTempPath(),Guid.NewGuid().ToString("N"));
                    Directory.CreateDirectory(sample);
                    string path=Path.Combine(sample,"Smart Router "+BuildInfo.Name+".apk");
                    try {Device.Extract(path);window.selected=new LocalApk(path);}
                    finally {if(File.Exists(path))File.Delete(path);Directory.Delete(sample);}
                }
                window.ShowPage(i==12?11:i==11?10:i==10?9:Math.Min(i,8));
                var grid=window.layout;
                grid.Measure(new Size(990,670));grid.Arrange(new Rect(0,0,990,670));grid.UpdateLayout();
                var bmp=new RenderTargetBitmap(990,670,96,96,PixelFormats.Pbgra32);
                bmp.Render(grid);
                var png=new PngBitmapEncoder();png.Frames.Add(BitmapFrame.Create(bmp));
                using(var f=File.Create("page-"+i+".png"))png.Save(f);
            }
            return 0;
        }
        window.Loaded+=(s,e)=>window.QuietCheck();
        new Application().Run(window);
        return 0;
    }
}

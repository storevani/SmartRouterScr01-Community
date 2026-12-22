using System;
using System.IO;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using Microsoft.Win32;

partial class Wizard {
    LocalApk selected;
    bool autoOpen;
    void ClearApk() {
        selected=null; autoOpen=false; results[8]=null; ok[8]=false;
    }
    async void SelectApk(string[] paths) {
        if(busy || page!=8)return;
        ClearApk();
        busy=true; layout.IsEnabled=false;
        status.Text="Đang đọc thông tin ứng dụng…";
        try {
            if(paths==null || paths.Length!=1)
                throw new InvalidOperationException("Mỗi lần chỉ chọn một tệp APK.");
            selected=await Task.Run(()=>new LocalApk(paths[0]));
        } catch(InvalidOperationException e) {results[8]=e.Message;}
        catch(UnauthorizedAccessException) {results[8]="Không có quyền đọc tệp. Hãy chọn tệp khác.";}
        catch(Exception) {results[8]="Không đọc được APK. Kiểm tra tệp đã tải xong và có AndroidManifest hợp lệ.";}
        finally {busy=false; layout.IsEnabled=true;ShowPage(8);}
    }
    void ApkPage() {
        Heading("Cài đặt APK","Cần hoàn tất bước 2 và 3. Cài trực tiếp qua USB, không cần quyền root.");
        var panel=new StackPanel {HorizontalAlignment=HorizontalAlignment.Center};
        panel.Children.Add(Text("↓   Kéo thả một tệp .apk vào đây",19,Lime,true));
        var pick=Btn(selected==null?"Chọn tệp APK":"Chọn tệp khác",()=>{
            var picker=new OpenFileDialog {Filter="Ứng dụng Android (*.apk)|*.apk",Multiselect=false,CheckFileExists=true};
            if(picker.ShowDialog(this)==true)SelectApk(picker.FileNames);
        });
        pick.HorizontalAlignment=HorizontalAlignment.Center;
        panel.Children.Add(pick);
        var drop=Card(panel,"#1A3340",22);
        drop.AllowDrop=true;
        drop.PreviewDragOver+=(s,e)=>{
            e.Effects=e.Data.GetDataPresent(DataFormats.FileDrop)?DragDropEffects.Copy:DragDropEffects.None;
            drop.Background=BrushOf("#2B4843");e.Handled=true;
        };
        drop.DragLeave+=(s,e)=>drop.Background=BrushOf("#1A3340");
        drop.PreviewDrop+=(s,e)=>{
            e.Handled=true;
            SelectApk(e.Data.GetData(DataFormats.FileDrop) as string[]);
        };
        body.Children.Add(drop);
        if(selected==null) {
            Note("Chọn APK độc lập","Dùng bản cho Android 11, ARM64 hoặc universal. Không hỗ trợ XAPK, APKS hay bộ cài chia nhỏ.");
            Note("Kiểm tra nguồn tải","Chỉ cài ứng dụng từ nguồn bạn tin cậy. Chọn tệp chưa cài gì lên máy.");
            return;
        }
        var apk=selected;
        Note(apk.Name+"    ·    "+apk.Size,apk.Package);
        body.Children.Add(Text("Android sẽ kiểm tra chữ ký khi cài. Nếu đã có ứng dụng cùng gói, thao tác này sẽ yêu cầu cập nhật.",14,Muted));
        var toggle=new CheckBox{Content="Mở ứng dụng sau khi cài",Foreground=BrushOf(White),FontSize=15,
            Margin=new Thickness(0,14,0,14),IsChecked=autoOpen};
        toggle.Checked+=(s,e)=>autoOpen=true;
        toggle.Unchecked+=(s,e)=>autoOpen=false;
        body.Children.Add(toggle);
        var buttons=new WrapPanel();
        buttons.Children.Add(Btn("Hủy",()=>{ClearApk();ShowPage(8);}));
        buttons.Children.Add(Btn("Cài đặt APK",()=>{
            bool open=autoOpen;
            Run(()=>device.InstallLocal(apk,open),
                "Cài hoặc cập nhật trên SCR01?\n\n"+apk.Name+"\n"+apk.Package+"  ·  "+apk.Size+
                (open?"\nSẽ mở ứng dụng sau khi cài.":"")+"\n\nChỉ chọn Yes nếu bạn tin cậy nguồn tệp.");
        },true));
        body.Children.Add(buttons);
    }
}

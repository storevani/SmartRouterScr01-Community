using System;
using System.IO;
using System.Linq;
using System.Diagnostics;
using System.Text.RegularExpressions;

partial class Device {
    const string App="com.storevani.smartrouter.scr01";
    const string Stock="com.samsung.android.mhshome/.MainActivity";
    const string Home=App+"/.RouterHome";
    const string Query="shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME";
    internal Func<string,string> Fixture;
    string Run(string args) {
        if(Fixture!=null) return Fixture(args);
        var info=new ProcessStartInfo(Bin("adb.exe"),args) {
            UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,
            RedirectStandardError=true,WorkingDirectory=Bin("")};
        using(var p=Process.Start(info)) {
            var output=p.StandardOutput.ReadToEndAsync();
            var errors=p.StandardError.ReadToEndAsync();
            if(!p.WaitForExit(args.Contains(" install ")?240000:25000)) {
                try {p.Kill();} catch(InvalidOperationException) {}
                throw new InvalidOperationException("Quá thời gian. Kiểm tra màn hình SCR01 và trạng thái cài trước khi thử lại.");
            }
            string data=output.Result.Trim(),all=data+" "+errors.Result;
            Check(!all.Contains("UPDATE_INCOMPATIBLE"),"Khác chữ ký. Giữ nguyên bản cũ và dùng bản cập nhật cùng nguồn.");
            Check(!all.Contains("VERSION_DOWNGRADE"),"Máy đã có phiên bản mới hơn. Không hạ cấp.");
            Check(!all.Contains("INSUFFICIENT_STORAGE"),"SCR01 không đủ dung lượng trống.");
            Check(!all.Contains("NO_MATCHING_ABIS"),"APK không tương thích CPU. Chọn bản ARM64 hoặc universal.");
            Check(!all.Contains("OLDER_SDK"),"APK yêu cầu phiên bản Android mới hơn Android 11.");
            Check(!all.Contains("MISSING_SPLIT"),"Thiếu thành phần. Hãy dùng APK độc lập.");
            Check(!all.Contains("INVALID_APK") && !all.Contains("INSTALL_PARSE_FAILED"),"Android từ chối APK. Kiểm tra tệp và chữ ký.");
            Check(p.ExitCode==0,"ADB chưa hoàn tất. Kiểm tra cáp, quyền trên SCR01 và thử lại.");
            return data;
        }
    }
    internal static string Select(string output) {
        var rows=output.Split(new[]{'\r','\n'},StringSplitOptions.RemoveEmptyEntries)
            .Where(x=>!x.StartsWith("List of devices") && x.Trim()!="").ToArray();
        Check(rows.Length!=0,"Chưa thấy máy. Thử cáp dữ liệu, cổng USB khác hoặc driver Samsung.");
        Check(rows.Length==1,"Rút thiết bị Android khác và đóng máy ảo. Chỉ để một SCR01.");
        string row=rows[0];
        Check(!row.Contains("unauthorized"),"Mở khóa và chấp nhận yêu cầu gỡ lỗi USB trên SCR01 rồi kiểm tra lại.");
        Check(!row.Contains("offline"),"Thiết bị ngoại tuyến. Kiểm tra kết nối USB rồi thử lại.");
        var match=Regex.Match(row,@"^(?:\S+|\(no serial number\))\s+device\s+(?:(?:usb|product|device):\S+\s+)*model:(SCR01|SM-H412J)\s+(?:(?:usb|product|device):\S+\s+)*transport_id:([1-9]\d*)\s*$");
        Check(match.Success,"Không nhận diện được Samsung SCR01. Đã dừng để tránh chọn nhầm máy.");
        return "-t "+match.Groups[2].Value+" ";
    }
    string Connect() {
        Check(Fixture!=null || Ready(),"Hãy chuẩn bị ADB ở bước 2 trước.");
        var t=Select(Run("devices -l"));
        Check(Run("-d get-state")=="device","Cần kết nối trực tiếp bằng USB.");
        Check(Run(t+"shell getprop ro.product.manufacturer").ToLowerInvariant()=="samsung" &&
            Regex.IsMatch(Run(t+"shell getprop ro.product.model"),"^(SCR01|SM-H412J)$") &&
            Run(t+"shell getprop ro.build.version.sdk")=="30","Bản cộng đồng chỉ hỗ trợ Samsung SCR01 chạy Android 11.");
        return t;
    }
    internal string Inspect() {
        Connect();
        return "Đã nhận đúng Samsung SCR01  ·  Android 11  ·  USB đã cấp quyền.";
    }
    internal string RootDevice() {
        string id=Run(Connect()+"get-serialno");
        Check(id.Length>0 && id!="unknown","Chưa xác nhận được máy USB. Hãy kiểm tra lại ở bước 3.");
        return id;
    }
    internal enum Access { Waiting, Ready, Unconfirmed }
    internal sealed class ChangedDevice : InvalidOperationException {
        public ChangedDevice() : base("Đã đổi máy. Hãy kiểm tra lại thiết bị ở bước 3.") {}
    }
    internal Access Probe(string original, System.Threading.CancellationToken cancel) {
        cancel.ThrowIfCancellationRequested();
        string t=Connect();
        if(Run(t+"get-serialno")!=original)throw new ChangedDevice();
        if(Run(t+"shell getprop sys.boot_completed")!="1" ||
           Run(t+"shell \"command -v su >/dev/null 2>&1 && echo FOUND || echo WAIT\"")!="FOUND")
            return Access.Waiting;
        cancel.ThrowIfCancellationRequested();
        string result=Run(t+"shell \"timeout 12 su -c 'id -u' 2>/dev/null || echo NONE\"");
        return result=="0" ? Access.Ready : Access.Unconfirmed;
    }
    internal string Install(int choice) {
        var t=Connect();
        string pkg=choice==0?App:choice==1?"io.netbird.client":"com.tailscale.ipn";
        bool installed=Run(t+"shell pm list packages "+pkg).Split('\n').Any(x=>x.Trim()=="package:"+pkg);
        if(choice!=0 && installed) return "Máy đã có VPN này. Mở trong Ứng dụng trên SCR01 để đăng nhập.";
        if(installed) {
            var rules=Run(t+"shell ip -4 rule show");
            Check(rules.Contains("lookup") && !Regex.IsMatch(rules,@"(?m)^\s*17542:"),"Không xác nhận được chia sẻ VPN đã tắt. Kiểm tra mục Mạng trước khi cập nhật.");
        }
        string path=null,temp=null;
        try {
            if(choice==0) {
                path=NewerApk();
                if(path==null) {
                    Directory.CreateDirectory(dir);
                    path=temp=Path.Combine(dir,Guid.NewGuid().ToString("N")+".apk");
                    Extract(path);
                }
            } else path=Vpn(choice);
            Check(t==Connect(),"Kết nối đã thay đổi. Hãy kiểm tra lại từ bước USB.");
            report("Đang cài đặt. Giữ nguyên kết nối USB…");
            Check(Run(t+"install "+(choice==0?"-r ":"")+"--no-streaming \""+path+"\"").Contains("Success"),"Android chưa xác nhận cài thành công.");
            Check(Run(t+"shell pm path "+pkg).Contains("package:"),"Chưa tìm thấy ứng dụng sau khi cài.");
            return choice==0?Launch(t):"Đã cài VPN. Sau bước Smart Router, vào Ứng dụng để mở và đăng nhập.";
        } finally {if(temp!=null && File.Exists(temp)) File.Delete(temp);}
    }
    string Launch(string t) {
        Check(Run(t+"shell am start -W -n "+App+"/.MainActivity").Contains("Status: ok"),"Không mở được Smart Router. Kiểm tra bước cài đặt.");
        return "Đã mở Smart Router. Hãy xem thử trên SCR01 trước khi chọn HOME.";
    }
    internal string Open() {return Launch(Connect());}
    bool IsHome(string t,string expected,string filter) {
        return Run(t+Query+filter).Split('\n').Last().Trim()==expected;
    }
    void Restore(string t) {
        Check(Run(t+"shell am start -W -n "+Stock).Contains("Status: ok"),"Chưa mở được giao diện Samsung.");
        Check(Run(t+"shell am broadcast --user 0 -a "+App+".RESTORE_HOME -n "+App+"/.HomeReceiver").Contains("result=1") &&
            IsHome(t,Stock,""),"Chưa xác nhận khôi phục. Chọn Samsung trong cài đặt màn hình chính.");
    }
    internal string Launcher(bool enable) {
        string t=Connect();
        Check(IsHome(t,Stock," -p com.samsung.android.mhshome"),"Không tìm thấy HOME Samsung. Đã dừng.");
        if(!enable) {
            Check(IsHome(t,Home,"") || IsHome(t,Stock,""),"Có HOME khác. Hãy chọn Samsung trong cài đặt Android.");
            Restore(t);
            return "Đã xác nhận HOME Samsung. Smart Router vẫn được giữ trên máy.";
        }
        if(IsHome(t,Home,"")) return "Smart Router đã là màn hình chính.";
        Check(IsHome(t,Stock,""),"Hãy chọn Samsung làm HOME trước.");
        Launch(t);
        try {
            Check(Run(t+"shell am broadcast --user 0 -a "+App+".OFFER_HOME -n "+App+"/.HomeReceiver").Contains("result=1")
                && IsHome(t,Home," -p "+App),"Không có tùy chọn HOME.");
            Run(t+"shell cmd package set-home-activity --user 0 "+Home);
            Check(IsHome(t,Home,"") && Run(t+"shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME").Contains("Status: ok")
                && Run(t+"shell dumpsys activity activities | grep -m1 mResumedActivity").Contains(App+"/"),"Chưa xác nhận HOME.");
            return "Đã đặt Smart Router làm màn hình chính.";
        } catch {
            Restore(t);
            throw new InvalidOperationException("Chưa đặt được HOME. Đã khôi phục Samsung.");
        }
    }
}

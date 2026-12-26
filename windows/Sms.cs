using System;
using System.IO;
using System.Linq;
using System.Text.RegularExpressions;
using System.Windows.Controls;

// Cài module KernelSU để SCR01 gửi và nhận SMS. Chỉ dùng quyền root có sẵn trên máy.
partial class Device {
    const string SmsFirmware="SCR01KDU1AVK2";
    const string Ksud="/data/adb/ksud";
    const string SmsId="scr01_sms";
    // Bộ ba module trước đây. Module mới làm thay cả ba và không chạy chung được.
    static readonly string[] SmsOld={"scr01_sms_receive","scr01_viettel_sms","scr01_cs_domain"};
    internal sealed class SmsModule {
        internal string Id,Version;
        internal bool Installed,Off,Removing,Pending;
    }
    string Su(string t,string command) {return Run(t+"shell \"su -c '"+command+"'\"");}
    string SmsDevice() {
        string t=Connect();
        Check(Run(t+"shell getprop ro.build.version.incremental")==SmsFirmware,
            "Module SMS chỉ dành cho firmware "+SmsFirmware+". Máy này dùng firmware khác nên không cài.");
        Check(Run(t+"shell getprop sys.boot_completed")=="1" &&
            Run(t+"shell \"command -v su >/dev/null 2>&1 && echo FOUND || echo WAIT\"")=="FOUND",
            "Chưa có quyền root. Nếu máy vừa khởi động lại, chờ khoảng 3 phút rồi thử lại.");
        Check(Run(t+"shell \"timeout 12 su -c 'id -u' 2>/dev/null || echo NONE\"")=="0",
            "Máy chưa cho phép ADB dùng root. Xem yêu cầu trên SCR01 hoặc hoàn tất bước 4.");
        Check(Su(t,"[ -x "+Ksud+" ] && echo YES || echo NO")=="YES","Không tìm thấy KernelSU Next. Cần root bằng SCRoot trước.");
        return t;
    }
    internal static void ReadModule(SmsModule m,string output) {
        var rows=output.Split(new[]{'\r','\n'},StringSplitOptions.RemoveEmptyEntries).Select(x=>x.Trim()).ToArray();
        string version=rows.FirstOrDefault(x=>x.StartsWith("version="));
        m.Installed=rows.Contains("id="+m.Id) && version!=null;
        m.Version=version==null?"":version.Substring(8);
        m.Removing=rows.Contains("remove");
        m.Off=rows.Contains("disable") || m.Removing;
        m.Pending=rows.Contains("update");
    }
    SmsModule ReadModule(string t,string id) {
        string path="/data/adb/modules/"+id;
        var m=new SmsModule{Id=id};
        ReadModule(m,Su(t,"cat "+path+"/module.prop 2>/dev/null; echo; ls "+path+" 2>/dev/null; true"));
        return m;
    }
    static bool Current(SmsModule m) {
        Version have;
        return m.Installed && !m.Off && Version.TryParse(m.Version,out have) && have>=new Version(BuildInfo.SmsVersion);
    }
    internal string InstallSms() {
        string t=SmsDevice();
        var others=Su(t,"ls /data/adb/modules").Split(new[]{'\r','\n'},StringSplitOptions.RemoveEmptyEntries).Select(x=>x.Trim())
            .Where(x=>x.IndexOf("sms",StringComparison.OrdinalIgnoreCase)>=0 && x!=SmsId && !SmsOld.Contains(x)).ToArray();
        Check(others.Length==0,"Máy đang có module SMS khác: "+string.Join(", ",others)+". Gỡ module đó trong KernelSU Next, khởi động lại rồi thử lại.");
        if(Current(ReadModule(t,SmsId))) return "Module SMS đã là bản mới nhất. Bấm Kiểm tra trạng thái để xem máy đã sẵn sàng chưa.";
        Directory.CreateDirectory(dir);
        string local=Path.Combine(dir,Guid.NewGuid().ToString("N")+".zip"),remote="/data/local/tmp/scr01-toolbox-sms.zip";
        try {
            Extract("scr01_sms.zip",local,BuildInfo.SmsHash);
            Check(t==Connect(),"Kết nối đã thay đổi. Hãy kiểm tra lại từ bước USB.");
            report("Đang cài module SMS. Giữ nguyên kết nối USB…");
            Run(t+"push \""+local+"\" "+remote);
            Check(Run(t+"shell sha256sum "+remote).StartsWith(BuildInfo.SmsHash.ToLowerInvariant()),"Tệp chép sang máy không khớp. Đã dừng.");
            // Chỉ đánh dấu gỡ bộ cũ khi module mới đã nằm sẵn trên máy. KernelSU gỡ thật ở lần khởi động sau.
            foreach(string id in SmsOld) {
                var m=ReadModule(t,id);
                if(!m.Installed || m.Removing) continue;
                Su(t,Ksud+" module uninstall "+id+" 2>&1");
                Check(ReadModule(t,id).Removing,"KernelSU chưa gỡ được module cũ "+id+". Gỡ trong KernelSU Next rồi thử lại.");
            }
            Check(Su(t,Ksud+" module install "+remote+" 2>&1").Contains("Module installed successfully"),
                "KernelSU chưa xác nhận cài module SMS. Mở KernelSU Next để kiểm tra.");
        } finally {
            if(File.Exists(local)) File.Delete(local);
            try {Run(t+"shell rm -f "+remote);} catch(InvalidOperationException) {}
        }
        return "Đã cài module SMS. Khởi động lại SCR01 để module chạy.";
    }
    internal string RebootSms() {
        string t=SmsDevice();
        Run(t+"reboot");
        return "SCR01 đang khởi động lại. Chờ khoảng 3 đến 5 phút rồi bấm Kiểm tra trạng thái.";
    }
    internal static string SmsState(SmsModule m,string domain,string sim) {
        if(!m.Installed) return "Chưa cài module SMS. Bấm Cài module SMS.";
        if(m.Off) return "Module SMS đang tắt hoặc chờ gỡ. Bật lại trong KernelSU Next.";
        if(m.Pending) return "Module đã cài nhưng chưa chạy. Khởi động lại SCR01.";
        if(sim!="LOADED") return "Chưa đọc được SIM. Kiểm tra SIM rồi thử lại.";
        if(domain!="HOME" && domain!="ROAMING")
            return "Chưa sẵn sàng nhận tin. Nếu vừa khởi động hoặc đổi SIM, chờ khoảng 3 phút rồi kiểm tra lại.";
        return null;
    }
    internal string SmsStatus() {
        string t=SmsDevice();
        var module=ReadModule(t,SmsId);
        string domain=Regex.Match(Run(t+"shell \"dumpsys telephony.registry | grep -m1 mServiceState=\""),
            "domain=CS transportType=WWAN registrationState=([A-Z_]+)").Groups[1].Value;
        string problem=SmsState(module,domain,Run(t+"shell getprop gsm.sim.state").Split(',')[0]);
        Check(problem==null,problem);
        return "Sẵn sàng gửi và nhận tin. Hãy gửi thử một tin từ điện thoại khác.";
    }
}

partial class Wizard {
    void SmsPage() {
        Heading("Gửi và nhận SMS trên SCR01","Dành cho máy đã root bằng SCRoot, firmware SCR01KDU1AVK2. Cần hoàn tất bước 2 và 3.");
        Note("Module SCR01 SMS","Mở lại tính năng tin nhắn mà máy đang tắt và giữ đường nhận tin với nhà mạng. Đổi SIM không cần cài lại. Dựa trên SMS Receive của 27Aaron. Bộ module SMS cũ của Toolbox được thay tự động.");
        Note("Trước khi cài","SCR01 cần có Internet. Ở lần đầu, module tải ứng dụng Fossify Messages nếu máy chưa có ứng dụng tin nhắn. Sau mỗi lần bật máy, chờ khoảng 3 phút mới nhận được tin.");
        Note("Đã thử với","SIM Viettel và MobiFone, gửi và nhận đều được. Module không ghi vào phân vùng hệ thống hay firmware.");
        var buttons=new WrapPanel();
        body.Children.Add(buttons);
        buttons.Children.Add(Btn("Cài module SMS",()=>Run(device.InstallSms,"Cài module SMS lên SCR01 bằng quyền root? Module chỉ chạy sau khi bạn khởi động lại máy."),true));
        buttons.Children.Add(Btn("Khởi động lại SCR01",()=>Run(device.RebootSms,"Khởi động lại SCR01 ngay? Wi-Fi và Internet sẽ mất trong vài phút.")));
        buttons.Children.Add(Btn("Kiểm tra trạng thái",()=>Run(device.SmsStatus,null)));
        Link("SMS Receive của 27Aaron","https://github.com/27Aaron/SCR01-SMS-Receive");
    }
}

using System;
using System.IO;
using System.Linq;
using System.Text.RegularExpressions;
using System.Windows.Controls;

// Cài ba module KernelSU để SCR01 nhận SMS. Chỉ dùng quyền root có sẵn trên máy.
partial class Device {
    const string SmsFirmware="SCR01KDU1AVK2";
    const string Ksud="/data/adb/ksud";
    const string ReceiveUrl="https://github.com/27Aaron/SCR01-SMS-Receive/releases/download/v0.2.2/SCR01-SMS-Receive-v0.2.2.zip";
    const string ReceiveHash="FA51BC0C007B4740FE9A669050653CAED9076F59E1F159B0E37DFFC6D3059A6D";
    internal sealed class SmsModule {
        internal string Id,Label,Hash,Resource;
        internal bool Installed,Off,Pending;
        internal string Version,Bundled;
    }
    static SmsModule[] SmsModules() {
        return new[]{
            new SmsModule{Id="scr01_sms_receive",Label="SMS Receive",Hash=ReceiveHash},
            new SmsModule{Id="scr01_viettel_sms",Label="Viettel SMS",Hash=BuildInfo.ViettelHash,Resource="scr01_viettel_sms.zip",Bundled=BuildInfo.ViettelVersion},
            new SmsModule{Id="scr01_cs_domain",Label="CS Domain",Hash=BuildInfo.DomainHash,Resource="scr01_cs_domain.zip",Bundled=BuildInfo.DomainVersion}};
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
        m.Off=rows.Contains("disable") || rows.Contains("remove");
        m.Pending=rows.Contains("update");
    }
    SmsModule[] ReadModules(string t) {
        var modules=SmsModules();
        foreach(var m in modules) {
            string path="/data/adb/modules/"+m.Id;
            ReadModule(m,Su(t,"cat "+path+"/module.prop 2>/dev/null; echo; ls "+path+" 2>/dev/null; true"));
        }
        return modules;
    }
    // scr01_sms_receive có nhiều bản phân nhánh nên giữ nguyên bản đang dùng. Không hạ cấp hai module còn lại.
    static bool Current(SmsModule m) {
        if(!m.Installed || m.Off) return false;
        Version have;
        return m.Bundled==null || (Version.TryParse(m.Version,out have) && have>=new Version(m.Bundled));
    }
    internal string InstallSms() {
        string t=SmsDevice();
        var others=Su(t,"ls /data/adb/modules").Split(new[]{'\r','\n'},StringSplitOptions.RemoveEmptyEntries).Select(x=>x.Trim())
            .Where(x=>x.IndexOf("sms",StringComparison.OrdinalIgnoreCase)>=0 && SmsModules().All(m=>m.Id!=x)).ToArray();
        Check(others.Length==0,"Máy đang có module SMS khác: "+string.Join(", ",others)+". Gỡ module đó trong KernelSU Next, khởi động lại rồi thử lại.");
        var todo=ReadModules(t).Where(m=>!Current(m)).ToList();
        if(todo.Count==0) return "Đã có đủ ba module SMS. Bấm Kiểm tra trạng thái để xem máy đã sẵn sàng nhận tin chưa.";
        // Tải trước khi thay đổi máy, để lỗi mạng không làm việc cài dở dang.
        string receive=todo.Any(m=>m.Resource==null)?Download(ReceiveUrl,"SCR01-SMS-Receive-v0.2.2.zip",ReceiveHash):null;
        foreach(var m in todo) {
            string local=receive;
            if(m.Resource!=null) {
                Directory.CreateDirectory(dir);
                local=Path.Combine(dir,Guid.NewGuid().ToString("N")+".zip");
                Extract(m.Resource,local,m.Hash);
            }
            string remote="/data/local/tmp/scr01-toolbox-"+m.Id+".zip";
            try {
                Check(t==Connect(),"Kết nối đã thay đổi. Hãy kiểm tra lại từ bước USB.");
                report("Đang cài "+m.Label+". Giữ nguyên kết nối USB…");
                Run(t+"push \""+local+"\" "+remote);
                Check(Run(t+"shell sha256sum "+remote).StartsWith(m.Hash.ToLowerInvariant()),"Tệp chép sang máy không khớp. Đã dừng.");
                Check(Su(t,Ksud+" module install "+remote+" 2>&1").Contains("Module installed successfully"),
                    "KernelSU chưa xác nhận cài "+m.Label+". Mở KernelSU Next để kiểm tra.");
            } finally {
                if(m.Resource!=null && File.Exists(local)) File.Delete(local);
                try {Run(t+"shell rm -f "+remote);} catch(InvalidOperationException) {}
            }
        }
        return "Đã cài "+string.Join(", ",todo.Select(m=>m.Label))+". Khởi động lại SCR01 để module chạy.";
    }
    internal string RebootSms() {
        string t=SmsDevice();
        Run(t+"reboot");
        return "SCR01 đang khởi động lại. Chờ khoảng 3 đến 5 phút rồi bấm Kiểm tra trạng thái.";
    }
    internal static string SmsState(SmsModule[] modules,string domain,string sim) {
        var missing=modules.Where(m=>!m.Installed).Select(m=>m.Label).ToArray();
        if(missing.Length>0) return "Chưa cài: "+string.Join(", ",missing)+". Bấm Cài module SMS.";
        var off=modules.Where(m=>m.Off).Select(m=>m.Label).ToArray();
        if(off.Length>0) return "Đang tắt hoặc chờ gỡ: "+string.Join(", ",off)+". Bật lại trong KernelSU Next.";
        if(modules.Any(m=>m.Pending)) return "Module đã cài nhưng chưa chạy. Khởi động lại SCR01.";
        if(sim!="LOADED") return "Chưa đọc được SIM. Kiểm tra SIM rồi thử lại.";
        if(domain!="HOME" && domain!="ROAMING")
            return "Miền CS chưa mở. Nếu vừa khởi động, chờ thêm vài phút. Nhật ký: /data/adb/scr01_cs_domain/run.log";
        return null;
    }
    internal string SmsStatus() {
        string t=SmsDevice();
        var modules=ReadModules(t);
        string domain=Regex.Match(Run(t+"shell \"dumpsys telephony.registry | grep -m1 mServiceState=\""),
            "domain=CS transportType=WWAN registrationState=([A-Z_]+)").Groups[1].Value;
        string problem=SmsState(modules,domain,Run(t+"shell getprop gsm.sim.state").Split(',')[0]);
        Check(problem==null,problem);
        return "Ba module đang chạy, miền CS đã mở. Gửi một tin từ điện thoại khác để thử.";
    }
}

partial class Wizard {
    void SmsPage() {
        Heading("Nhận SMS trên SCR01","Dành cho máy đã root bằng SCRoot, firmware SCR01KDU1AVK2. Cần hoàn tất bước 2 và 3.");
        Note("Toolbox sẽ cài ba module KernelSU","SMS Receive 0.2.2 của 27Aaron mở tính năng SMS, tải từ GitHub của tác giả. Viettel SMS "+BuildInfo.ViettelVersion+" giúp gửi tin bằng SIM Viettel. CS Domain "+BuildInfo.DomainVersion+" mở đường nhận tin mỗi lần khởi động. Module đã có thì giữ nguyên.");
        Note("Trước khi cài","SCR01 cần có Internet. Ở lần khởi động đầu, SMS Receive tự tải ứng dụng Fossify Messages nếu máy chưa có. Sau mỗi lần khởi động, chờ khoảng 3 phút mới nhận được tin. Mạng có thể ngắt vài giây.");
        Note("Đã thử với","SIM Viettel. Nhà mạng khác chưa được xác nhận. Không sửa phân vùng hay firmware. Cách gỡ có trong README của dự án.");
        var buttons=new WrapPanel();
        body.Children.Add(buttons);
        buttons.Children.Add(Btn("Cài module SMS",()=>Run(device.InstallSms,"Cài các module SMS còn thiếu lên SCR01 bằng quyền root? Module chỉ chạy sau khi bạn khởi động lại máy."),true));
        buttons.Children.Add(Btn("Khởi động lại SCR01",()=>Run(device.RebootSms,"Khởi động lại SCR01 ngay? Wi-Fi và Internet sẽ mất trong vài phút.")));
        buttons.Children.Add(Btn("Kiểm tra trạng thái",()=>Run(device.SmsStatus,null)));
        Link("Mã nguồn SMS Receive của 27Aaron","https://github.com/27Aaron/SCR01-SMS-Receive");
    }
}

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Reflection;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Controls;

// Bản mới lấy từ GitHub Releases. Thông tin phát hành phải mang chữ ký của khóa đã ký APK Community.
partial class Device {
    internal const string Releases="https://github.com/storevani/SmartRouterScr01-Community/releases";
    internal sealed class Feed {
        internal string Name,Notes,ApkHash,Toolbox,ToolboxHash;
        internal long Code;
        internal string ApkUrl {get {return Releases+"/download/v"+Name+"/SmartRouter-SCR01-"+Name+".apk";}}
        internal string ToolboxFile {get {return "SCR01-Toolbox-"+Toolbox+"-x64.exe";}}
        internal string ToolboxUrl {get {return Releases+"/download/v"+Name+"/"+ToolboxFile;}}
        internal bool NewToolbox {get {return new Version(Toolbox)>new Version(BuildInfo.Tool);}}
        internal bool NewApk {get {return Code>BuildInfo.Code;}}
    }
    internal volatile Feed Latest;
    internal static RSA ReleaseKey() {
        using(var src=Assembly.GetExecutingAssembly().GetManifestResourceStream("Community.cer"))
        using(var copy=new MemoryStream()) {
            src.CopyTo(copy);
            return new X509Certificate2(copy.ToArray()).GetRSAPublicKey();
        }
    }
    internal static Feed ReadFeed(byte[] raw,RSA key) {
        try {
            var json=new JavaScriptSerializer();
            var envelope=json.Deserialize<Dictionary<string,string>>(new UTF8Encoding(false,true).GetString(raw));
            byte[] payload=Convert.FromBase64String(envelope["payload"]);
            Check(key.VerifyData(payload,Convert.FromBase64String(envelope["signature"]),HashAlgorithmName.SHA256,RSASignaturePadding.Pkcs1),"");
            var m=json.Deserialize<Dictionary<string,object>>(new UTF8Encoding(false,true).GetString(payload));
            var feed=new Feed {Name=(string)m["name"],Notes=(string)m["notes"],ApkHash=((string)m["sha256"]).ToUpperInvariant(),
                Toolbox=(string)m["toolbox"],ToolboxHash=((string)m["toolboxSha256"]).ToUpperInvariant(),Code=Convert.ToInt64(m["versionCode"])};
            Check((string)m["app"]=="scr01" && (string)m["channel"]=="community" && feed.Code>0 &&
                Regex.IsMatch(feed.Name,@"\A\d{1,3}(\.\d{1,3}){2}\z") && Regex.IsMatch(feed.Toolbox,@"\A\d{1,3}\.\d{1,3}\z") &&
                Regex.IsMatch(feed.ApkHash+feed.ToolboxHash,@"\A[0-9A-F]{128}\z") &&
                (string)m["url"]==feed.ApkUrl && (string)m["toolboxUrl"]==feed.ToolboxUrl,"");
            return feed;
        } catch(Exception) {
            throw new InvalidOperationException("Thông tin phát hành không đúng chữ ký. Đã dừng, không tải gì thêm.");
        }
    }
    Feed Fetch() {
        var req=(HttpWebRequest)WebRequest.Create(Releases+"/latest/download/update.json");
        req.UserAgent="SCR01-Toolbox/"+BuildInfo.Tool; req.Timeout=15000; req.ReadWriteTimeout=15000;
        using(var res=(HttpWebResponse)req.GetResponse())
        using(var src=res.GetResponseStream())
        using(var data=new MemoryStream()) {
            Check(res.ResponseUri.Scheme=="https","Liên kết không an toàn.");
            var buf=new byte[4096]; int n;
            while((n=src.Read(buf,0,buf.Length))>0) {
                data.Write(buf,0,n);
                Check(data.Length<=16384,"Thông tin phát hành quá lớn.");
            }
            return Latest=ReadFeed(data.ToArray(),ReleaseKey());
        }
    }
    // Dùng khi mất mạng vẫn phải cài được bằng tệp có sẵn trong Toolbox.
    internal Feed TryFetch() {
        if(Fixture!=null) return null;
        try {return Fetch();} catch(WebException) {return null;} catch(IOException) {return null;}
    }
    internal string CheckUpdate() {
        report("Đang hỏi GitHub về bản mới…");
        var feed=Fetch();
        return feed.NewToolbox?"Có Toolbox "+feed.Toolbox+" và Smart Router "+feed.Name+".":
            feed.NewApk?"Toolbox đang là bản mới nhất. Có Smart Router "+feed.Name+" cho SCR01.":
            "Bạn đang có bản mới nhất: Toolbox "+BuildInfo.Tool+", Smart Router "+feed.Name+".";
    }
    internal string ToolboxPath() {return Path.Combine(AppDomain.CurrentDomain.BaseDirectory,Latest.ToolboxFile);}
    internal bool ToolboxReady() {return Latest!=null && Latest.NewToolbox && Valid(ToolboxPath(),Latest.ToolboxHash);}
    internal string DownloadToolbox() {
        string file=Download(Latest.ToolboxUrl,Latest.ToolboxFile,Latest.ToolboxHash);
        File.Copy(file,ToolboxPath(),true);
        Check(ToolboxReady(),"Tệp không khớp SHA-256. Hãy tải lại.");
        File.Delete(file);
        return "Đã tải "+Latest.ToolboxFile+" vào cùng thư mục và kiểm tra xong. Bấm Mở Toolbox mới.";
    }
    // APK mới nhất đã kiểm tra, hoặc null nếu bản có sẵn trong Toolbox là mới nhất hay không có mạng.
    string NewerApk() {
        var feed=TryFetch();
        if(feed==null || !feed.NewApk) return null;
        string file=Download(feed.ApkUrl,"SmartRouter-SCR01-"+feed.Name+".apk",feed.ApkHash);
        Check(new LocalApk(file).Package==App,"Tệp tải về không phải Smart Router.");
        return file;
    }
}

partial class Wizard {
    void UpdatePage() {
        Heading("Cập nhật","Lấy bản mới của Toolbox và Smart Router từ GitHub. Mọi tệp đều được kiểm tra chữ ký trước khi dùng.");
        Work("Kiểm tra bản mới",device.CheckUpdate,null,device.Latest==null);
        var feed=device.Latest;
        if(feed!=null) {
            if(feed.Notes.Length>0) Note("Có gì mới trong "+feed.Name,feed.Notes);
            if(device.ToolboxReady()) body.Children.Add(Btn("Mở Toolbox mới",()=>{
                try {Process.Start(new ProcessStartInfo(device.ToolboxPath()){UseShellExecute=true});Close();}
                catch(Exception) {status.Text="Chưa mở được. Hãy mở "+feed.ToolboxFile+" trong thư mục của Toolbox.";}
            },true));
            else if(feed.NewToolbox) Work("Tải Toolbox "+feed.Toolbox,device.DownloadToolbox);
        }
        Note("Cập nhật Smart Router trên SCR01","Cắm cáp USB và hoàn tất bước 2, 3 rồi bấm nút dưới đây. Dữ liệu trên máy được giữ nguyên. Nếu không có máy tính, vào Ứng dụng → Cập nhật ngay trên SCR01.");
        Work("Cập nhật Smart Router",()=>device.Install(0),"Cài bản Smart Router mới nhất lên SCR01? Ứng dụng đang chạy sẽ đóng rồi mở lại.",false);
        Link("Xem mọi bản phát hành",Device.Releases);
    }
    // Hỏi một lần khi mở Toolbox. Không có mạng thì bỏ qua, không làm phiền.
    async void QuietCheck() {
        try {await Task.Run(()=>device.TryFetch());} catch(Exception) {return;}
        if(!busy && watch==null && page==0 && device.Latest!=null) {
            if(results[0]==null && device.Latest.NewToolbox) {
                results[0]="Có Toolbox "+device.Latest.Toolbox+". Mở mục Cập nhật ở cột trái để tải.";ok[0]=true;
            }
            ShowPage(0);
        }
    }
}

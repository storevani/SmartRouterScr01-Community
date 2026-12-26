using System;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Reflection;
using System.Security.Cryptography;

partial class Device {
    readonly string dir=Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"SCR01-data");
    readonly Action<string> report;
    internal Device(Action<string> progress) {report=progress;}
    const string Google="https://dl.google.com/android/repository/platform-tools_r37.0.3-win.zip";
    static readonly string[] Files={"adb.exe","AdbWinApi.dll","AdbWinUsbApi.dll"};
    static readonly string[] Hashes={
        "BAE5CE98846B19CAA74A34900850CAA8B21D01976932B2AD83BAEB5DE5651AEE",
        "ED20ABFB8B423029A2278D3947C1A1235774AFD1B0E0E08405591E6F1D237A49",
        "AC658211AC7991CE581F4F2EFFF86358ABDCA8EB1BC0F38D7686CBF4215F7C1F"};
    static void Check(bool ok,string message) {
        if(!ok) throw new InvalidOperationException(message);
    }
    static bool Valid(string path,string hash) {
        if(!File.Exists(path)) return false;
        using(var sha=SHA256.Create())
        using(var stream=File.OpenRead(path))
            return BitConverter.ToString(sha.ComputeHash(stream)).Replace("-","")==hash;
    }
    string Download(string url,string name,string hash) {
        Directory.CreateDirectory(dir);
        string path=Path.Combine(dir,name);
        if(Valid(path,hash)) return path;
        string tmp=path+"."+Guid.NewGuid().ToString("N");
        try {
            var req=(HttpWebRequest)WebRequest.Create(url);
            req.UserAgent="SCR01-Toolbox/"+BuildInfo.Tool; req.Timeout=30000; req.ReadWriteTimeout=30000;
            using(var res=(HttpWebResponse)req.GetResponse()) {
                Check(res.ResponseUri.Scheme=="https","Liên kết không an toàn.");
                using(var src=res.GetResponseStream())
                using(var dst=new FileStream(tmp,FileMode.CreateNew)) {
                    byte[] buf=new byte[65536]; int n; long last=-1;
                    while((n=src.Read(buf,0,buf.Length))>0) {
                        dst.Write(buf,0,n);
                        long mb=dst.Length/1048576;
                        Check(mb<400,"Tệp vượt giới hạn tải.");
                        if(last!=mb) {report("Đang tải "+name+"  ·  "+mb+" MiB"); last=mb;}
                    }
                }
            }
            Check(Valid(tmp,hash),"Tệp không khớp SHA-256. Đã dừng trước khi sử dụng.");
            File.Copy(tmp,path,true);
            return path;
        } finally {if(File.Exists(tmp)) File.Delete(tmp);}
    }
    string Bin(string name) {return Path.Combine(dir,"adb-37",name);}
    bool Ready() {
        for(int i=0;i<Files.Length;i++) if(!Valid(Bin(Files[i]),Hashes[i])) return false;
        return true;
    }
    internal string Prepare() {
        if(!Ready()) {
            string archive=Download(Google,"platform-tools.zip","89D108360A3BF2924D3BEA837239EDACCC22FD6FF5BEFD3787C4348A9FE4F09D");
            Directory.CreateDirectory(Bin(""));
            using(var zip=ZipFile.OpenRead(archive))
                foreach(string name in Files) zip.GetEntry("platform-tools/"+name).ExtractToFile(Bin(name),true);
        }
        Check(Ready() && Run("version").Contains("Android Debug Bridge"),"Không xác minh được bộ ADB.");
        return "ADB đã sẵn sàng. Tiếp theo, kết nối SCR01 bằng cáp dữ liệu.";
    }
    internal static void Extract(string path) {
        Extract("Router.apk",path,BuildInfo.Hash);
    }
    static void Extract(string resource,string path,string hash) {
        using(var src=Assembly.GetExecutingAssembly().GetManifestResourceStream(resource))
        using(var dst=new FileStream(path,FileMode.CreateNew)) src.CopyTo(dst);
        Check(Valid(path,hash),"Tệp tích hợp không khớp. Tải lại bộ cài.");
    }
    string Vpn(int choice) {
        if(choice==1)
            return Download("https://github.com/netbirdio/android-client/releases/download/v0.6.5/netbird-v0.6.5.apk",
                "NetBird.apk","4D72832F01531E9E93E6D116FA4F83E3440E85CAFB46FCD9DCA0D6B292A2ED92");
        return Download("https://pkgs.tailscale.com/stable/tailscale-android-universal-1.106.7.apk",
            "Tailscale.apk","DE7E58C3C3FBDA418580A9048A5D4E12EDEBF57990AC2C2AA44DDC78F3109463");
    }
}

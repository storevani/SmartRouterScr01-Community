using System;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;
using System.Security.Cryptography;

internal sealed class LocalApk {
    internal readonly string PathName,Package,Hash;
    internal readonly long Bytes;
    internal string Name { get { return Path.GetFileName(PathName); } }
    internal string Size { get { return (Bytes/1048576d).ToString("N2")+" MiB"; } }

    internal LocalApk(string path) {
        if(!String.Equals(Path.GetExtension(path),".apk",StringComparison.OrdinalIgnoreCase))
            throw new InvalidOperationException("Hãy chọn đúng một tệp .apk độc lập.");
        PathName=Path.GetFullPath(path);
        using(var file=File.Open(PathName,FileMode.Open,FileAccess.Read,FileShare.Read)) {
            Bytes=file.Length;
            if(Bytes<1 || Bytes>2147483647L)throw new InvalidOperationException("Tệp trống hoặc lớn hơn giới hạn 2 GiB.");
            using(var archive=new ZipArchive(file,ZipArchiveMode.Read,true)) {
                var entries=archive.Entries.Where(x=>x.FullName=="AndroidManifest.xml").Take(2).ToArray();
                if(entries.Length!=1 || entries[0].Length>4194304)throw new InvalidDataException();
                using(var reader=new BinaryReader(entries[0].Open())) {
                    var data=reader.ReadBytes((int)entries[0].Length);
                    if(data.Length!=entries[0].Length)throw new InvalidDataException();
                    Package=new Manifest(data).ReadPackage();
                }
            }
            if(!Supported(Package))throw new InvalidOperationException("Gói không được hỗ trợ. Chỉ chọn APK ứng dụng thông thường.");
            file.Position=0;
            using(var sha=SHA256.Create())Hash=BitConverter.ToString(sha.ComputeHash(file)).Replace("-","");
        }
    }
    internal static bool Supported(string pkg) {
        return pkg.Length<=255 && Regex.IsMatch(pkg,@"\A[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+\z")
            && !Regex.IsMatch(pkg,@"scroot|^com\.android\.systemui$|^com\.samsung\.android\.mhshome$",RegexOptions.IgnoreCase|RegexOptions.CultureInvariant);
    }

    // Read only the binary XML string pool and the root element. Never extract ZIP paths.
    sealed class Manifest {
        readonly byte[] data;
        int pool,end;
        internal Manifest(byte[] bytes){data=bytes;}
        int Short(int pos){return BitConverter.ToUInt16(data,pos);}
        int Int(int pos){return BitConverter.ToInt32(data,pos);}
        int Length(ref int p,bool utf8) {
            int a=utf8?data[p]:Short(p);
            p+=utf8?1:2;
            if(utf8 && a>=128)return ((a&127)<<8)+data[p++];
            if(a>=32768)throw new InvalidDataException();
            return a;
        }
        string Str(int i) {
            if(pool==0 || i<0 || i>=Int(pool+8) || i>data.Length/4)throw new InvalidDataException();
            int p=checked(pool+Int(pool+20)+Int(pool+Short(pool+2)+4*i));
            if(p<pool || p>=end)throw new InvalidDataException();
            bool utf8=(Int(pool+16)&256)!=0;
            int chars=Length(ref p,utf8);
            int bytes=utf8?Length(ref p,true):chars*2;
            if(bytes>4096 || p+bytes>end)throw new InvalidDataException();
            return (utf8?Encoding.UTF8:Encoding.Unicode).GetString(data,p,bytes);
        }
        internal string ReadPackage() {
            if(Short(0)!=3 || Short(2)!=8 || Int(4)!=data.Length)throw new InvalidDataException();
            for(int pos=8;pos<data.Length;) {
                int len=Int(pos+4);
                if(len<8 || len>data.Length-pos)throw new InvalidDataException();
                if(Short(pos)==1) {
                    if(len<28 || Short(pos+2)!=28)throw new InvalidDataException();
                    pool=pos;end=pos+len;
                }
                if(Short(pos)==0x102) {
                    int node=pos+Short(pos+2);
                    if(Str(Int(node+4))!="manifest")throw new InvalidDataException();
                    int stride=Short(node+10),count=Short(node+12),first=node+Short(node+8);
                    if(stride<20 || count>256 || first+(long)stride*count>pos+len)throw new InvalidDataException();
                    string package=null;
                    for(int i=0;i<count;i++) {
                        int attr=first+i*stride;
                        if(Int(attr)!=-1)continue;
                        string key=Str(Int(attr+4));
                        if(key=="split")throw new InvalidOperationException("Đây là APK tách phần. Hãy chọn bản APK độc lập.");
                        if(key!="package")continue;
                        if(package!=null || data[attr+15]!=3)throw new InvalidDataException();
                        package=Str(Int(attr+16));
                    }
                    if(package==null)throw new InvalidDataException();
                    return package;
                }
                pos+=len;
            }
            throw new InvalidDataException();
        }
    }
}

partial class Device {
    internal string InstallLocal(LocalApk apk,bool open) {
        string t=Connect();
        Directory.CreateDirectory(dir);
        string tmp=Path.Combine(dir,Guid.NewGuid().ToString("N")+".apk");
        try {
            report("Đang kiểm tra lại tệp APK…");
            File.Copy(apk.PathName,tmp);
            using(var locked=File.Open(tmp,FileMode.Open,FileAccess.Read,FileShare.Read)) {
                Check(Valid(tmp,apk.Hash),"Tệp đã thay đổi. Hãy chọn lại APK.");
                Check(t==Connect(),"Kết nối đã thay đổi. Kiểm tra lại USB.");
                string pkg=apk.Package;
                if(pkg==App && Run(t+"shell pm path "+pkg).Contains("package:")) {
                    var rules=Run(t+"shell ip -4 rule show");
                    Check(rules.Contains("lookup") && !Regex.IsMatch(rules,@"(?m)^\s*17542:"),"Tắt chia sẻ VPN trước khi cập nhật Smart Router.");
                }
                report("Đang cài APK. Giữ nguyên kết nối USB…");
                Check(Run(t+"install -r --no-streaming \""+tmp+"\"").Contains("Success"),"Android chưa xác nhận cài thành công.");
                Check(Run(t+"shell pm path "+pkg).Contains("package:"),"Chưa xác minh được ứng dụng sau khi cài.");
                if(!open)return "Đã cài "+pkg+".";
                try {
                    string result=Run(t+"shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p "+pkg);
                    if(result.Contains("Status: ok"))return "Đã cài và mở "+pkg+".";
                } catch(InvalidOperationException) {}
                return "Đã cài. Không mở được tự động. Hãy tìm ứng dụng trên SCR01.";
            }
        } finally {if(File.Exists(tmp))File.Delete(tmp);}
    }
}

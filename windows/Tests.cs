using System;
using System.IO;

static class Tests {
    internal static int Run(Device d) {
        const string valid="sample device product:test model:SCR01 device:test transport_id:42";
        foreach(var sample in new[]{"","List of devices attached","sample unauthorized","sample offline",
            valid+"\n"+valid,valid.Replace("SCR01","other"),valid.Replace("transport_id","unknown")}) {
            try {Device.Select(sample);return 1;} catch(InvalidOperationException) {}
        }
        if(Device.Select("List of devices attached\n"+valid)!="-t 42 ") return 2;
        bool restored=false;
        string stock="com.samsung.android.mhshome/.MainActivity";
        string home="com.storevani.smartrouter.scr01/.RouterHome";
        d.Fixture=cmd=>{
            if(cmd=="devices -l") return valid;
            if(cmd=="-d get-state") return "device";
            if(!cmd.StartsWith("-t 42 ")) throw new Exception();
            if(cmd.EndsWith(".manufacturer")) return "samsung";
            if(cmd.EndsWith(".model")) return "SCR01";
            if(cmd.EndsWith(".sdk")) return "30";
            if(cmd.Contains("resolve-activity")) return cmd.Contains("-p com.storevani")?home:stock;
            if(cmd.Contains("am start")) return "Status: ok";
            if(cmd.Contains("OFFER_HOME")) return "result=1";
            if(cmd.Contains("RESTORE_HOME")) {restored=true;return "result=1";}
            if(cmd.Contains("set-home-activity")) return "Failure";
            throw new Exception();
        };
        try {d.Launcher(true);return 6;} catch(InvalidOperationException) {}
        if(!restored)return 7;
        var before=d.Fixture;
        string boot="0", available="WAIT", uid="NONE";
        int calls=0;
        d.Fixture=cmd=>{
            if(cmd.EndsWith("get-serialno"))return "fixture";
            if(cmd.EndsWith("sys.boot_completed"))return boot;
            if(cmd.Contains("command -v su"))return available;
            if(cmd.Contains("id -u")) {calls++;return uid;}
            return before(cmd);
        };
        var token=System.Threading.CancellationToken.None;
        string id=d.RootDevice();
        if(d.Probe(id,token)!=Device.Access.Waiting)return 8;
        boot="1";
        if(d.Probe(id,token)!=Device.Access.Waiting || calls!=0)return 9;
        available="FOUND";
        try {d.Probe("other",token);return 10;} catch(Device.ChangedDevice) {}
        try {d.Probe(id,new System.Threading.CancellationToken(true));return 11;} catch(OperationCanceledException) {}
        if(d.Probe(id,token)!=Device.Access.Unconfirmed || calls!=1)return 12;
        uid="0";
        if(d.Probe(id,token)!=Device.Access.Ready || calls!=2)return 13;
        string apk=Path.Combine(Path.GetTempPath(),Guid.NewGuid().ToString("N")+".apk");
        try {
            Device.Extract(apk);
            var local=new LocalApk(apk);
            if(local.Package!="com.storevani.smartrouter.scr01" || local.Hash!=BuildInfo.Hash)return 15;
            var rootFixture=d.Fixture;
            int installs=0,starts=0;
            d.Fixture=cmd=>{
                if(cmd.Contains("pm path "))return installs==0?"":"package:sample";
                if(cmd.Contains("ip -4 rule"))return "lookup local";
                if(cmd.Contains(" install ")) {installs++;return "Success";}
                if(cmd.Contains("am start")) {starts++;return "Status: ok";}
                return before(cmd);
            };
            d.InstallLocal(local,false);
            if(installs!=1 || starts!=0)return 16;
            d.InstallLocal(local,true);
            if(installs!=2 || starts!=1)return 17;
            File.WriteAllText(apk,"invalid");
            try {d.InstallLocal(local,true);return 18;} catch(InvalidOperationException) {}
            if(installs!=2 || starts!=1)return 19;
            try {new LocalApk(apk);return 20;} catch(InvalidDataException) {}
            try {new LocalApk(apk+".zip");return 21;} catch(InvalidOperationException) {}
            if(LocalApk.Supported("x.y;another") || LocalApk.Supported("com.scr01.scroot"))return 22;
            d.Fixture=rootFixture;
        } finally {if(File.Exists(apk))File.Delete(apk);}
        var ready=d.Fixture;
        try {int feed=Feed(); return feed!=0?feed:Sms(d,before);} finally {d.Fixture=ready;}
    }
    static int Feed() {
        using(var key=new System.Security.Cryptography.RSACng(2048))
        using(var other=new System.Security.Cryptography.RSACng(2048)) {
            string hash=new string('a',64),page=Device.Releases+"/download/v9.8.7/";
            string body="{\"app\":\"scr01\",\"channel\":\"community\",\"name\":\"9.8.7\",\"versionCode\":999,\"notes\":\"Mới\",\"size\":1,\"sha256\":\""+hash+
                "\",\"url\":\""+page+"SmartRouter-SCR01-9.8.7.apk\",\"toolbox\":\"99.1\",\"toolboxSha256\":\""+hash+
                "\",\"toolboxUrl\":\""+page+"SCR01-Toolbox-99.1-x64.exe\",\"toolboxSize\":1}";
            Func<string,byte[]> sign=text=>{
                var payload=System.Text.Encoding.UTF8.GetBytes(text);
                var sig=key.SignData(payload,System.Security.Cryptography.HashAlgorithmName.SHA256,System.Security.Cryptography.RSASignaturePadding.Pkcs1);
                return System.Text.Encoding.UTF8.GetBytes("{\"payload\":\""+Convert.ToBase64String(payload)+"\",\"signature\":\""+Convert.ToBase64String(sig)+"\"}");
            };
            var feed=Device.ReadFeed(sign(body),key);
            if(!feed.NewToolbox || !feed.NewApk || feed.Notes!="Mới" || feed.ToolboxFile!="SCR01-Toolbox-99.1-x64.exe")return 40;
            try {Device.ReadFeed(sign(body),other);return 41;} catch(InvalidOperationException) {}
            foreach(string bad in new[]{body.Replace("community","beta"),body.Replace("storevani/","someone/"),body.Replace("99.1","../x"),
                body.Replace(hash,"00"),body.Replace("https:","http:"),"{}",""}) {
                try {Device.ReadFeed(sign(bad),key);return 42;} catch(InvalidOperationException) {}
            }
            using(var real=Device.ReleaseKey()) if(real.KeySize!=3072)return 43;
        }
        return 0;
    }
    static int Sms(Device d,Func<string,string> before) {
        var installed=new System.Collections.Generic.Dictionary<string,string>();
        var removed=new System.Collections.Generic.HashSet<string>();
        string firmware="OTHER",extra="",domain="DENIED",flag="";
        int pushes=0,reboots=0,installs=0;
        bool stuck=false;
        d.Fixture=cmd=>{
            if(cmd.EndsWith(".incremental"))return firmware;
            if(cmd.EndsWith("sys.boot_completed"))return "1";
            if(cmd.EndsWith("gsm.sim.state"))return "LOADED,ABSENT";
            if(cmd.Contains("command -v su"))return "FOUND";
            if(cmd.Contains("id -u"))return "0";
            if(cmd.Contains("[ -x "))return "YES";
            if(cmd.Contains("ls /data/adb/modules'"))return "meta-overlayfs\n"+extra+string.Join("\n",installed.Keys);
            if(cmd.Contains("module.prop")) {
                foreach(var pair in installed)if(cmd.Contains("/"+pair.Key+"/"))
                    return "id="+pair.Key+"\nversion="+pair.Value+"\n\napply.sh\n"+(removed.Contains(pair.Key)?"remove\n":"")+flag;
                return "";
            }
            if(cmd.Contains(" push ")) {pushes++;return "";}
            if(cmd.Contains("sha256sum"))return BuildInfo.SmsHash.ToLowerInvariant()+"  x";
            if(cmd.Contains(" module uninstall ")) {
                if(pushes==0)throw new Exception();
                foreach(string id in installed.Keys)if(!stuck && cmd.Contains(" "+id+" "))removed.Add(id);
                return "";
            }
            if(cmd.Contains(" module install ")) {
                foreach(string id in installed.Keys)if(id!="scr01_sms" && !removed.Contains(id))return "! Hãy gỡ module "+id+" trước";
                installs++;installed["scr01_sms"]=BuildInfo.SmsVersion;
                return "- Module installed successfully!";
            }
            if(cmd.Contains("rm -f"))return "";
            if(cmd.EndsWith(" reboot")) {reboots++;return "";}
            if(cmd.Contains("telephony.registry"))return "domain=CS transportType=WWAN registrationState="+domain+" domain=PS transportType=WWAN registrationState=HOME";
            return before(cmd);
        };
        try {d.InstallSms();return 23;} catch(InvalidOperationException) {}
        try {d.RebootSms();return 24;} catch(InvalidOperationException) {}
        if(pushes!=0 || reboots!=0)return 25;
        firmware="SCR01KDU1AVK2"; extra="SCR01_SMS_Enable\n";
        try {d.InstallSms();return 26;} catch(InvalidOperationException) {}
        if(pushes!=0)return 27;
        extra="";
        installed["scr01_sms_receive"]="0.2.2"; installed["scr01_cs_domain"]="1.0.0";
        try {d.SmsStatus();return 28;} catch(InvalidOperationException) {}
        stuck=true;
        try {d.InstallSms();return 29;} catch(InvalidOperationException) {}
        if(installs!=0)return 30;
        stuck=false; d.InstallSms();
        if(installs!=1 || removed.Count!=2)return 31;
        d.InstallSms();
        if(installs!=1)return 32;
        installed["scr01_sms"]="0.9.0"; d.InstallSms();
        if(installs!=2)return 33;
        installed["scr01_sms"]="99.0.0"; d.InstallSms();
        if(installs!=2)return 34;
        try {d.SmsStatus();return 35;} catch(InvalidOperationException) {}
        domain="HOME"; flag="update";
        try {d.SmsStatus();return 36;} catch(InvalidOperationException) {}
        flag="";
        d.SmsStatus();
        d.RebootSms();
        return reboots==1?0:37;
    }
}

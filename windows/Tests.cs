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
        try {return Sms(d,before);} finally {d.Fixture=ready;}
    }
    static int Sms(Device d,Func<string,string> before) {
        var installed=new System.Collections.Generic.Dictionary<string,string>();
        string firmware="OTHER",extra="",domain="DENIED",flag="";
        int pushes=0,reboots=0;
        d.Fixture=cmd=>{
            if(cmd.EndsWith(".incremental"))return firmware;
            if(cmd.EndsWith("sys.boot_completed"))return "1";
            if(cmd.EndsWith("gsm.sim.state"))return "LOADED,ABSENT";
            if(cmd.Contains("command -v su"))return "FOUND";
            if(cmd.Contains("id -u"))return "0";
            if(cmd.Contains("[ -x "))return "YES";
            if(cmd.Contains("ls /data/adb/modules'"))return "meta-overlayfs\n"+extra+string.Join("\n",installed.Keys);
            if(cmd.Contains("module.prop")) {
                foreach(var pair in installed)if(cmd.Contains("/"+pair.Key+"/"))return "id="+pair.Key+"\nversion="+pair.Value+"\n\napply.sh\n"+flag;
                return "";
            }
            if(cmd.Contains(" push ")) {pushes++;return "";}
            if(cmd.Contains("sha256sum"))return (cmd.Contains("cs_domain")?BuildInfo.DomainHash:BuildInfo.ViettelHash).ToLowerInvariant()+"  x";
            if(cmd.Contains(" module install ")) {
                installed[cmd.Contains("cs_domain")?"scr01_cs_domain":"scr01_viettel_sms"]=cmd.Contains("cs_domain")?BuildInfo.DomainVersion:BuildInfo.ViettelVersion;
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
        installed["scr01_sms_receive"]="0.1.8";
        try {d.InstallSms();return 26;} catch(InvalidOperationException) {}
        if(pushes!=0)return 27;
        extra="";
        try {d.SmsStatus();return 28;} catch(InvalidOperationException) {}
        d.InstallSms();
        if(pushes!=2 || installed.Count!=3 || installed["scr01_sms_receive"]!="0.1.8")return 29;
        d.InstallSms();
        if(pushes!=2)return 30;
        installed["scr01_cs_domain"]="99.0.0"; d.InstallSms();
        if(pushes!=2)return 31;
        installed["scr01_cs_domain"]="0.9.0"; d.InstallSms();
        if(pushes!=3)return 32;
        try {d.SmsStatus();return 33;} catch(InvalidOperationException) {}
        domain="HOME"; flag="update";
        try {d.SmsStatus();return 34;} catch(InvalidOperationException) {}
        flag="";
        d.SmsStatus();
        d.RebootSms();
        return reboots==1?0:35;
    }
}

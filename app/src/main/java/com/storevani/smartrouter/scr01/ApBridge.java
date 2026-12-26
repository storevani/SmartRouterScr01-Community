package com.storevani.smartrouter.scr01;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Looper;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.Executor;

/** Root-only child process for the verified SCR01 platform. No Android component or network endpoint.
 * The shell never receives credentials. Keep the original config in this process through confirmation. */
public final class ApBridge {
    private final Context system;
    private final WifiManager wifi;
    private final Object tether;
    private final Class<?> config = Class.forName("android.net.wifi.SoftApConfiguration");
    private final Class<?> builder = Class.forName("android.net.wifi.SoftApConfiguration$Builder");
    private final Class<?> callback = Class.forName("android.net.TetheringManager$StartTetheringCallback");

    private ApBridge() throws Exception {
        Looper.prepareMainLooper();
        Class<?> thread = Class.forName("android.app.ActivityThread");
        Context ctx = (Context) thread.getMethod("getSystemContext").invoke(thread.getMethod("systemMain").invoke(null));
        system = ctx;
        wifi = ctx.getSystemService(WifiManager.class);
        tether = ctx.getSystemService(Class.forName("android.net.TetheringManager"));
    }

    private static void require(boolean test) {
        if (!test) throw new IllegalStateException();
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private Object read() throws Exception {
        return WifiManager.class.getMethod("getSoftApConfiguration").invoke(wifi);
    }

    private int state() throws Exception {
        return (int) WifiManager.class.getMethod("getWifiApState").invoke(wifi);
    }

    private boolean shared() throws Exception {
        String[] names = (String[]) tether.getClass().getMethod("getTetheredIfaces").invoke(tether);
        return Arrays.asList(names).contains("swlan0");
    }

    private boolean reached(boolean on) throws Exception {
        return state() == (on ? 13 : 11) && shared() == on;
    }

    private void power(boolean on) throws Exception {
        if (reached(on)) return;
        if (on) {
            Object listener = Proxy.newProxyInstance(callback.getClassLoader(), new Class<?>[]{callback},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        case "toString": return "RouterCallback";
                        default: return null;
                    }
                });
            tether.getClass().getMethod("startTethering", int.class, Executor.class, callback)
                .invoke(tether, 0, (Executor) Runnable::run, listener);
        } else {
            tether.getClass().getMethod("stopTethering", int.class).invoke(tether, 0);
        }
        for (int i=0; i<32; i++) {
            SystemClock.sleep(400);
            if (reached(on)) return;
        }
        throw new IllegalStateException();
    }

    private Object get(Object c, String method) throws Exception {
        return config.getMethod(method).invoke(c);
    }

    private String details(Object c) throws Exception {
        return encode((String)get(c,"getSsid")) + "|" + get(c,"getBand") + "|" + get(c,"isHiddenSsid") +
            "|" + get(c,"getMaxNumberOfClients") + "|" + get(c,"getSecurityType") + "|" +
            get(c,"isAutoShutdownEnabled") + "|" + get(c,"getChannel");
    }

    private Object updated(Object old, String[] args) throws Exception {
        require(args.length == 9 && details(old).equals(decode(args[1])));
        String ssid = decode(args[2]);
        String pass = decode(args[3]);
        // 1 and 3 leave the channel to the firmware. 36 and 149 are fixed 5 GHz channels: without a
        // channel this firmware adds 2.4 GHz to every 5 GHz request and then always picks 2.4 GHz.
        int band = Integer.parseInt(args[4]);
        boolean fixed = band == 36 || band == 149;
        int limit = Integer.parseInt(args[6]);
        int security = Integer.parseInt(args[7]);
        int original = (int)get(old,"getSecurityType");
        require(!ssid.trim().isEmpty() && ssid.getBytes(StandardCharsets.UTF_8).length <= 32 &&
            !ssid.matches("(?s).*\\p{Cntrl}.*") && (band == 1 || band == 3 || fixed || band == (int)get(old,"getBand")) && limit >= 0 && limit <= 10);
        require(args[5].equals("true") || args[5].equals("false"));
        require(security >= 1 && security <= 3 && (security == original || !pass.isEmpty()));
        Object b = builder.getConstructor(config).newInstance(old);
        builder.getMethod("setSsid", String.class).invoke(b, ssid);
        if (!pass.isEmpty()) {
            require(pass.matches("[ -~]{8,63}"));
            builder.getMethod("setPassphrase", String.class, int.class).invoke(b,pass,security);
        }
        if (fixed) builder.getMethod("setChannel",int.class,int.class).invoke(b,band,2);
        else if (band != (int)get(old,"getBand")) builder.getMethod("setBand",int.class).invoke(b,band);
        builder.getMethod("setHiddenSsid",boolean.class).invoke(b, Boolean.parseBoolean(args[5]));
        require(args[8].equals("true") || args[8].equals("false"));
        builder.getMethod("setAutoShutdownEnabled",boolean.class).invoke(b,Boolean.parseBoolean(args[8]));
        builder.getMethod("setMaxNumberOfClients",int.class).invoke(b,limit);
        return builder.getMethod("build").invoke(b);
    }

    private void write(Object value) throws Exception {
        require((boolean)WifiManager.class.getMethod("setSoftApConfiguration",config).invoke(wifi,value));
        Object actual = read();
        require(details(actual).equals(details(value)) &&
            java.util.Objects.equals(get(value,"getPassphrase"),get(actual,"getPassphrase")));
    }

    /** At boot the firmware asks "indoors or outdoors" whenever the saved config allows 5 GHz, and saves 2.4 GHz after
     * 30 seconds without an answer. Saving 2.4 GHz while 5 GHz is on air lets the next boot start without asking. */
    private void rest() throws Exception {
        Object saved = read();
        if ((int)get(saved,"getBand") == 1) return;
        Object b = builder.getConstructor(config).newInstance(saved);
        builder.getMethod("setBand",int.class).invoke(b,1);
        write(builder.getMethod("build").invoke(b));
    }

    /** Starts the hotspot, or moves a running one, on a fixed 5 GHz channel. Any failure starts it with 2.4 GHz. */
    private void five(int channel) throws Exception {
        require(channel == 36 || channel == 149);
        Object saved = read();
        Object b = builder.getConstructor(config).newInstance(saved);
        builder.getMethod("setChannel",int.class,int.class).invoke(b,channel,2);
        Object next = builder.getMethod("build").invoke(b);
        boolean done = false;
        try {
            power(false);
            write(next);
            power(true);
            done = true;
        } finally {
            if (!done) {
                if (!reached(false)) try { power(false); } catch (Exception ignored) { }
                rest();
                power(true);
            } else rest();
        }
    }

    private static void reply(String value) {
        System.out.println("SCR|" + value);
        System.out.flush();
    }

    private static boolean confirm(BufferedReader input) throws Exception {
        reply("PENDING");
        long end = SystemClock.elapsedRealtime() + 60000;
        while (SystemClock.elapsedRealtime() < end) {
            if (input.ready()) return "KEEP".equals(input.readLine());
            SystemClock.sleep(200);
        }
        return false;
    }

    private static boolean mobileState() throws Exception {
        Process p = new ProcessBuilder("/system/bin/settings","get","global","mobile_data").start();
        try {
            require(p.waitFor(5,java.util.concurrent.TimeUnit.SECONDS) && p.exitValue()==0);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8))) {
                String value = reader.readLine();
                require("1".equals(value) || "0".equals(value));
                return "1".equals(value);
            }
        } finally { p.destroyForcibly(); }
    }

    private static void setMobile(boolean on) throws Exception {
        Process p = new ProcessBuilder("/system/bin/svc","data",on ? "enable" : "disable").start();
        if (!p.waitFor(10,java.util.concurrent.TimeUnit.SECONDS)) {
            p.destroyForcibly();
            throw new IllegalStateException();
        }
        require(p.exitValue()==0);
        for (int i=0;i<8;i++) {
            if (mobileState()==on) return;
            SystemClock.sleep(500);
        }
        throw new IllegalStateException();
    }

    private String quickHotspotState() throws Exception {
        int ap = state();
        boolean sharing = shared();
        if (ap == 13 && sharing) return "ON";
        if (ap == 11 && !sharing) return "OFF";
        return "UNKNOWN";
    }

    private void quickRead() {
        String hotspot = "UNKNOWN", data = "UNKNOWN";
        try { hotspot = quickHotspotState(); } catch (Exception ignored) { }
        try { data = mobileState() ? "ON" : "OFF"; } catch (Exception ignored) { }
        reply("QUICK_STATE|" + hotspot + "|" + data);
    }

    private void quickChange(String request, int channel) throws Exception {
        boolean on = request.endsWith("_ON");
        if (request.startsWith("QUICK_WIFI_")) {
            String state = quickHotspotState();
            require(!state.equals("UNKNOWN"));
            if (state.equals("ON") != on) {
                if (on && channel != 0) five(channel);
                else power(on);
            }
            require(reached(on));
        } else {
            if (mobileState() != on) setMobile(on);
            require(mobileState() == on);
        }
        reply("QUICK_OK");
    }

    private static void mobile(BufferedReader input, boolean on) throws Exception {
        require(mobileState()!=on);
        boolean keep = false;
        boolean failed = false;
        try {
            setMobile(on);
            keep = confirm(input) && mobileState()==on;
        } catch (Exception e) {
            failed = true;
        } finally {
            if (!keep) {
                try { setMobile(!on); }
                catch (Exception e) { reply("RECOVERY"); return; }
            }
        }
        reply(keep ? "SAVED" : failed ? "REJECTED" : "RESTORED");
    }
    private void run(BufferedReader input) throws Exception {
        String[] args = input.readLine().split("[|]", -1);
        switch (args[0]) {
            case "QUICK_READ":
                require(args.length == 1);
                quickRead();
                return;
            case "QUICK_WIFI_ON":
                require(args.length <= 2);
                quickChange(args[0],args.length == 2 ? Integer.parseInt(args[1]) : 0);
                return;
            case "QUICK_WIFI_OFF":
            case "QUICK_DATA_ON":
            case "QUICK_DATA_OFF":
                require(args.length == 1);
                quickChange(args[0],0);
                return;
            case "BAND_REST":
                require(args.length == 1);
                rest();
                reply("QUICK_OK");
                return;
            case "BAND_FIVE":
                require(args.length == 2 && reached(true));
                five(Integer.parseInt(args[1]));
                reply("QUICK_OK");
                return;
        }
        if (args[0].equals("DATA_ON") || args[0].equals("DATA_OFF")) {
            mobile(input,args[0].equals("DATA_ON"));
            return;
        }
        if (args[0].equals("PREPARE_NETBIRD") || args[0].equals("DISCONNECT_NETBIRD")) {
            boolean connect = args[0].equals("PREPARE_NETBIRD");
            // Caller is the system helper, not NetBird. Check the client's existing consent
            // before selecting it. Never grant VPN permissions or replace an active tunnel.
            String client = "io.netbird.client";
            int uid = system.getPackageManager().getPackageUid(client, 0);
            android.app.AppOpsManager ops = system.getSystemService(android.app.AppOpsManager.class);
            require(ops.unsafeCheckOpNoThrow("android:activate_vpn", uid, client)
                == android.app.AppOpsManager.MODE_ALLOWED);
            Class<?> api = Class.forName("android.net.IConnectivityManager");
            Object binder = Class.forName("android.os.ServiceManager").getMethod("getService", String.class)
                .invoke(null, Context.CONNECTIVITY_SERVICE);
            Object manager = Class.forName("android.net.IConnectivityManager$Stub")
                .getMethod("asInterface", android.os.IBinder.class).invoke(null, binder);
            Object current = api.getMethod("getVpnConfig", int.class).invoke(manager, 0);
            if (connect) {
                require(current == null);
            } else {
                // Android keeps a binding to a live VPN even after stopService.
                // Release only NetBird's session, as in the Android disconnect dialog.
                require(current != null && client.equals(current.getClass().getField("user").get(current)));
            }
            require((boolean)api.getMethod("prepareVpn", String.class, String.class, int.class)
                .invoke(manager, null, connect ? client : "[Legacy VPN]", 0));
            reply("VPN_OK");
            return;
        }
        if (args[0].equals("CLIENTS")) {
            // Samsung delivers one newline-separated record per DHCP client.
            Object sem = system.getSystemService(Class.forName("com.samsung.android.wifi.SemWifiManager"));
            java.util.List<?> rows = (java.util.List<?>) sem.getClass().getMethod("getWifiApStaListDetail").invoke(sem);
            StringBuilder payload = new StringBuilder("CLIENTS|");
            for (Object row : rows) {
                String[] fields = row.toString().split("\n",-1);
                if (fields.length != 4 || fields[2].length() > 128) continue;
                payload.append(fields[0]).append(',').append(fields[1]).append(',')
                    .append(encode(fields[2])).append(';');
            }
            reply(payload.toString());
            return;
        }
        Object old = read();
        boolean on = reached(true);
        if (args[0].equals("READ")) {
            reply("DATA|" + (on ? "on" : reached(false) ? "off" : "busy") + "|" + details(old));
            return;
        }
        if (args[0].equals("SECRET")) {
            String pass = (String)get(old,"getPassphrase");
            require(pass != null && !pass.isEmpty() && !pass.equals("*"));
            reply("SECRET|" + encode(pass));
            return;
        }
        require(on || reached(false));
        boolean check = args[0].equals("CHECK");
        boolean edit = check || args[0].equals("SAVE");
        require(edit || args[0].equals(on ? "OFF" : "ON"));
        require(edit || args.length == 1 || (!on && args.length == 2));
        int channel = !edit && args.length == 2 ? Integer.parseInt(args[1]) : 0;
        Object next = edit ? updated(old,args) : old;
        // Check platform API availability before interrupting an active AP.
        tether.getClass().getMethod("startTethering", int.class, Executor.class, callback);
        tether.getClass().getMethod("stopTethering", int.class);
        WifiManager.class.getMethod("setSoftApConfiguration",config);
        if (check) {
            require(details(next).equals(details(old)));
            reply("CHECKED");
            return;
        }
        boolean keep = false;
        boolean failed = false;
        try {
            if (on) power(false);
            if (edit) write(next);
            boolean target = edit ? on : !on;
            if (channel != 0) five(channel);
            else if (target) power(true);
            require(reached(target));
            keep = confirm(input) && reached(target);
        } catch (Exception e) {
            failed = true;
        } finally {
            if (!keep) {
                try {
                    if (edit) {
                        if (!reached(false)) power(false);
                        write(old);
                    }
                    power(on);
                    require(reached(on));
                } catch (Exception e) {
                    reply("RECOVERY");
                    return;
                }
            }
        }
        // The app remembers the 5 GHz choice and applies it again after a restart.
        if (keep && edit) try { rest(); } catch (Exception ignored) { }
        reply(keep ? "SAVED" : failed ? "REJECTED" : "RESTORED");
    }

    @SuppressWarnings("deprecation")
    public static void main(String[] args) {
        try {
            require(android.os.Process.myUid() == 0 && Build.VERSION.SDK_INT == 30 &&
                Build.FINGERPRINT.equals("KDDI/SCR01_jp_kdi/SCR01:11/RP1A.200720.012/SCR01KDU1AVK2:user/release-keys"));
            new ApBridge().run(new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8)));
        } catch (Throwable t) {
            reply("ERROR");
        }
        System.exit(0);
    }
}

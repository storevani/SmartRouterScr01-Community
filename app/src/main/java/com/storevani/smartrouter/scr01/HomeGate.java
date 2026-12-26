package com.storevani.smartrouter.scr01;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/** Root-only child process. SystemUI on SCR01 opens MHSHome by name on every HOME tap, right before Android
 * opens the selected HOME. This refuses that one start, so the Samsung screen never flashes.
 * Android drops the controller when this process ends, and it ends when the app closes its input. */
public final class HomeGate extends Binder {
    private static final String API = "android.app.IActivityController";
    static final String STOCK = "com.samsung.android.mhshome";
    private final Map<Integer,String> calls = new HashMap<>();

    private HomeGate() throws Exception {
        Class<?> stub = Class.forName(API + "$Stub");
        for (String name : new String[]{"activityStarting","activityResuming","appCrashed",
                "appEarlyNotResponding","appNotResponding","systemNotResponding"}) {
            java.lang.reflect.Field code = stub.getDeclaredField("TRANSACTION_" + name);
            code.setAccessible(true);
            calls.put(code.getInt(null), name);
        }
    }

    /** SystemUI sends only a component. SCRoot, this app and adb all set an action and must keep working. */
    static boolean refuses(String packageName, String className, String action, boolean categories) {
        return STOCK.equals(packageName) && (STOCK + ".MainActivity").equals(className) && action == null && !categories;
    }

    @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        String call = calls.get(code);
        if (call == null) return super.onTransact(code, data, reply, flags);
        data.enforceInterface(API);
        int answer;
        switch (call) {
            case "activityStarting":
                Intent intent = data.readInt() != 0 ? Intent.CREATOR.createFromParcel(data) : null;
                ComponentName target = intent == null ? null : intent.getComponent();
                answer = target != null && refuses(target.getPackageName(), target.getClassName(),
                    intent.getAction(), intent.getCategories() != null) ? 0 : 1;
                break;
            // The remaining answers are the ones that keep Android's normal behaviour.
            case "activityResuming":
            case "appCrashed":
                answer = 1;
                break;
            case "systemNotResponding":
                answer = -1;
                break;
            default:
                answer = 0;
        }
        if (reply != null) {
            reply.writeNoException();
            reply.writeInt(answer);
        }
        return true;
    }

    private static void install(Object controller) throws Exception {
        Object manager = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null);
        Class.forName("android.app.IActivityManager")
            .getMethod("setActivityController", Class.forName(API), boolean.class).invoke(manager, controller, false);
    }

    public static void main(String[] args) {
        int result = 1;
        try {
            if (android.os.Process.myUid() != 0 || Build.VERSION.SDK_INT != 30 || !"SCR01".equals(Build.MODEL))
                throw new IllegalStateException();
            IBinder gate = new HomeGate();
            Class<?> type = Class.forName(API);
            Object controller = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, values) -> {
                    if (method.getName().equals("asBinder")) return gate;
                    throw new UnsupportedOperationException();
                });
            install(controller);
            try {
                System.out.println("SCR|GATE");
                System.out.flush();
                while (System.in.read() != -1) { }
            } finally { install(null); }
            result = 0;
        } catch (Throwable ignored) { }
        System.exit(result);
    }
}

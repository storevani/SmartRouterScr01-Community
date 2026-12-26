# Shrink only. Real names keep crash reports readable and stored enum names stable.
-dontobfuscate

# Started by name through app_process (Hotspot.kt, Launcher.kt), so R8 sees no caller.
-keep class com.storevani.smartrouter.scr01.ApBridge {
    public static void main(java.lang.String[]);
}
-keep class com.storevani.smartrouter.scr01.HomeGate {
    public static void main(java.lang.String[]);
}

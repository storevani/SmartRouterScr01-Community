#!/system/bin/sh
# KernelSU chạy tệp này sớm lúc khởi động, khi Android chưa sẵn sàng. Bind mount và chế độ modem đã tự mất.
# Chỉ còn overlay màu cần tắt sau khi máy lên xong.
rm -rf /data/adb/scr01_sms
/data/adb/ksu/bin/busybox setsid sh -c '
n=0; until [ "$(getprop sys.boot_completed)" = 1 ] || [ $n -ge 90 ]; do sleep 2; n=$((n + 1)); done
sleep 10; cmd overlay disable --user 0 com.android.theme.color.cinnamon' >/dev/null 2>&1 &

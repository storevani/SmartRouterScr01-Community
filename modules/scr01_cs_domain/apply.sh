#!/system/bin/sh
# Modem SCR01 khởi động ở chế độ chỉ dữ liệu nên không nhận SMS. Gửi lại SERVICE DOMAIN = CS + PS,
# giống việc chọn mục đó trong menu dịch vụ. Modem không lưu, nên phải gửi mỗi lần khởi động.
MODDIR=${0%/*}
STATE=/data/adb/scr01_cs_domain

log() {
    mkdir -p "$STATE"; chmod 700 "$STATE"
    [ -f "$STATE/run.log" ] && [ "$(wc -c < "$STATE/run.log")" -gt 65536 ] && mv -f "$STATE/run.log" "$STATE/run.log.1"
    echo "$(date '+%F %T') $*" >> "$STATE/run.log"; echo "$*"
}
fail() { log "FAIL $*"; exit 1; }
active() { [ ! -e "$MODDIR/disable" ] && [ ! -e "$MODDIR/remove" ]; }
domain() {
    dumpsys telephony.registry 2>/dev/null | grep -m1 'mServiceState=' |
        grep -oE "domain=$1 transportType=WWAN registrationState=[A-Z_]+" | head -n 1 | sed 's/.*=//'
}
home() { case "$(domain "$1")" in HOME|ROAMING) return 0;; *) return 1;; esac; }

[ "$(getprop ro.build.version.incremental)" = SCR01KDU1AVK2 ] || fail "firmware khác bản đã kiểm tra"
n=0
until [ "$(getprop sys.boot_completed)" = 1 ] && [ "$(getprop gsm.sim.state)" = LOADED ] &&
    ! dumpsys activity services com.scr01.scroot 2>/dev/null | grep -Eq 'ServiceRecord.*(AutoRootService|ManualFlowGuardService)'; do
    [ $n -lt 90 ] || fail "chưa sẵn sàng sau 3 phút"
    sleep 2; n=$((n + 1))
done
# scr01_sms_receive khởi động lại dịch vụ điện thoại một lần mỗi lần bật máy.
SMS_MODULE=/data/adb/modules/scr01_sms_receive
if [ -d "$SMS_MODULE" ] && [ ! -e "$SMS_MODULE/disable" ] && [ ! -e "$SMS_MODULE/remove" ]; then
    n=0; idle=0
    until cmp -s /data/adb/scr01_sms_receive_state/active_boot /proc/sys/kernel/random/boot_id; do
        if pgrep -f 'scr01_sms_receive/apply[.]sh' >/dev/null; then idle=0; else idle=$((idle + 1)); fi
        [ $idle -lt 10 ] || { log "scr01_sms_receive chưa hoàn tất, vẫn tiếp tục"; break; }
        [ $n -lt 150 ] || { log "scr01_sms_receive chạy quá 5 phút, vẫn tiếp tục"; break; }
        sleep 2; n=$((n + 1))
    done
fi
n=0
until home PS; do [ $n -lt 60 ] || fail "chưa vào mạng 4G sau 2 phút"; sleep 2; n=$((n + 1)); done
active || exit 0

try=1
while [ $try -le 3 ]; do
    # Miền CS có thể mở chậm hơn 4G vài giây.
    n=0; while [ $n -lt 4 ]; do home CS && { log "Miền CS đang mở"; exit 0; }; sleep 2; n=$((n + 1)); done
    sub=$(content query --uri content://telephony/siminfo --projection _id:sim_id --where 'sim_id=0' 2>/dev/null |
        grep -oE '_id=[0-9]+' | head -n 1 | cut -d= -f2)
    [ -n "$sub" ] || fail "không đọc được SIM"
    # ISemTelephony giao dịch 27, invokeOemRilRequestRawForSubscriber(sub, 02 04 00 05 00). Dịch vụ chỉ nhận UID hệ thống.
    out=$(su 1000 -c "service call isemtelephony 27 i32 $sub i32 5 i32 83887106 i32 0 i32 256" 2>&1 | sed -n 2p)
    case "$out" in
        *"0x00000000: 00000000 00000000 "*) log "Đã gửi CS + PS, lần $try";;
        *) log "Lệnh bị từ chối, lần $try: $(echo "$out" | cut -c1-50)";;
    esac
    n=0; while [ $n -lt 20 ]; do sleep 2; home CS && { log "Miền CS đã mở"; exit 0; }; n=$((n + 1)); done
    try=$((try + 1))
done
fail "miền CS chưa mở sau 3 lần"

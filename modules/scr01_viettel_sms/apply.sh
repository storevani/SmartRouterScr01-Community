#!/system/bin/sh
# Thêm smsip vào hồ sơ VIETTEL VOLTE bằng bind mount tạm thời. Không ghi phân vùng.
MODDIR=${0%/*}
. "$MODDIR/common.sh"

n=0
until [ "$(getprop sys.boot_completed)" = 1 ] && [ "$(getprop gsm.sim.state)" = LOADED ] &&
    ! dumpsys activity services com.scr01.scroot 2>/dev/null | grep -Eq 'ServiceRecord.*(AutoRootService|ManualFlowGuardService)'; do
    [ $n -lt 90 ] || fail "chưa sẵn sàng sau 3 phút"
    sleep 2; n=$((n + 1))
done
# scr01_sms_receive khởi động lại dịch vụ điện thoại một lần mỗi lần bật máy, kéo theo IMS. Chờ xong mới đăng ký.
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
[ ! -e "$MODDIR/disable" ] && [ ! -e "$MODDIR/remove" ] || exit 0
# Mã nhà mạng trống trong lúc dịch vụ điện thoại vừa khởi động lại.
n=0
until sim=$(getprop gsm.sim.operator.numeric); [ -n "$sim" ] && [ "$(getprop gsm.sim.state)" = LOADED ]; do
    [ $n -lt 60 ] || fail "không đọc được SIM sau 2 phút"
    sleep 2; n=$((n + 1))
done
[ "$sim" = 45204 ] || { log "SIM $sim không phải Viettel, bỏ qua"; exit 0; }

mkdir -p "$STATE"; chmod 700 "$STATE"
want=$(sha256sum "$MODDIR/imsupdate.json" | cut -c1-64)
now=$(hash_in 1 "$TARGET")
if [ "$now" != "$want" ]; then
    [ "$now" = "$STOCK" ] || fail "tệp gốc khác firmware đã kiểm tra"
    cp "$MODDIR/imsupdate.json" "$STATE/imsupdate.json" && chmod 644 "$STATE/imsupdate.json" &&
        chcon u:object_r:vendor_configs_file:s0 "$STATE/imsupdate.json" || fail "không chuẩn bị được tệp"
    nsenter -t 1 -m -- mount -o bind "$STATE/imsupdate.json" "$TARGET" || fail "không gắn được tệp"
    pid=$(pidof com.sec.imsservice)
    if [ -n "$pid" ] && [ "$(hash_in "$pid" "$TARGET")" != "$want" ]; then
        nsenter -t 1 -m -- umount "$TARGET"; fail "dịch vụ IMS không thấy tệp"
    fi
    restart_ims || fail "dịch vụ IMS không chạy lại"
fi

# Lần đăng ký đầu có thể bị mạng từ chối, nên kiểm tra lặp lại.
n=0
while [ $n -lt 12 ]; do
    sleep 10
    if registered; then log "IMS đã đăng ký smsip"; exit 0; fi
    for s in volte smsip; do
        content query --uri $SWITCH 2>/dev/null | grep -q "name=$s, enabled=1" ||
            content update --uri $SWITCH --bind service:s:$s --bind enabled:b:true
    done
    [ $n -ne 5 ] || for s in volte smsip; do content update --uri $SWITCH --bind service:s:$s --bind enabled:b:true; done
    n=$((n + 1))
done
fail "IMS chưa đăng ký sau 2 phút"

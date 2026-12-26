#!/system/bin/sh
# 1. Bật tính năng SMS mà Samsung đã tắt.  2. Giữ miền CS luôn mở để gửi và nhận tin.
MODDIR=${0%/*}; . "$MODDIR/common.sh"
[ "$(getprop ro.build.version.incremental)" = SCR01KDU1AVK2 ] || { log "Firmware khác bản đã kiểm tra"; exit 1; }
active || exit 0
# sh của Android (mksh) không chuyển fd mở bằng exec cho lệnh con, nên phải nhân sang fd 8 cho flock.
mkdir -p "$STATE"; exec 9> "$STATE/lock"; flock -n 8 8>&9 || { echo "Đã có vòng theo dõi khác đang chạy"; exit 0; }

ready() {
    [ "$(getprop sys.boot_completed)" = 1 ] && pidof com.android.phone >/dev/null &&
        ! dumpsys activity services com.scr01.scroot 2>/dev/null | grep -Eq 'ServiceRecord.*(AutoRootService|ManualFlowGuardService)'
}
# Dịch vụ điện thoại chỉ đọc tính năng SMS lúc khởi động: bật sau đó thì nó vẫn bỏ tin đến và từ chối gửi,
# dù dumpsys đã báo isSmsCapable=true. Vì vậy mỗi lần bật máy phải khởi động lại nó một lần sau khi gắn overlay.
restart_phone() {
    old=$(pidof com.android.phone) || return 1
    [ "$(view_hash "$old")" = "$PATCHED" ] || return 1
    kill -TERM "$old"
    fresh() { new=$(pidof com.android.phone) && [ "$new" != "$old" ] && phone_capable; }
    wait_for 45 1 fresh && boot_id > "$STATE/phone"
}
setup() {
    [ "$(hash_of "$PAYLOAD")" = "$PATCHED" ] || { log "Tệp overlay không khớp"; return 1; }
    lift_overlay || { log "Chưa bật được overlay SMS"; return 1; }
    phone_restarted || restart_phone || { log "Dịch vụ điện thoại chưa nhận tính năng SMS"; return 1; }
    ensure_role
}

wait_for 90 2 ready || { log "Máy chưa sẵn sàng sau 3 phút"; exit 1; }
n=1
until setup; do
    [ $n -lt 5 ] || { log "Dừng sau $n lần, sẽ thử lại khi khởi động lại"; exit 1; }
    active || exit 0
    sleep $((n * 30)); n=$((n + 1))
done
log "Đã bật SMS, ứng dụng $(role)"

# Modem quay về chế độ chỉ dữ liệu sau khi đổi SIM hoặc khởi động lại, nên phải theo dõi liên tục.
key=; was=; closed=0; fails=0; next=0; turn=0
while active; do
    turn=$((turn + 1)); [ $((turn % 30)) != 0 ] || save_role
    now=$(uptime_s); sim=$(getprop gsm.sim.operator.numeric)
    if [ "$sim:$(pidof com.android.phone)" != "$key" ]; then key="$sim:$(pidof com.android.phone)"; was=; closed=0; fails=0; next=0; fi
    scan
    # Trên 5G SA không có miền CS, chỉ xử lý khi dữ liệu đang chạy qua LTE.
    if ! up "$PS" || [ "$(getprop gsm.network.type | cut -d, -f1)" != LTE ]; then closed=0
    elif up "$CS"; then
        [ "$was" = open ] || log "Miền CS đang mở, mạng $sim"
        was=open; closed=0; fails=0; next=0
    else
        # Bỏ qua lần đóng thoáng qua vài giây.
        closed=$((closed + 1))
        if [ $closed -ge 2 ] && [ "$now" -ge $next ]; then
            was=
            open_cs && log "Miền CS đóng, đã gửi CS + PS, mạng $sim" || log "Modem không nhận lệnh, mạng $sim"
            opened() { scan; up "$CS"; }
            if ! wait_for 10 2 opened; then
                fails=$((fails + 1)); wait=30
                # SIM chỉ dữ liệu có thể không bao giờ mở được. Giãn dần để không làm phiền mạng.
                if [ $fails -ge 3 ]; then
                    wait=1800; i=3; while [ $i -lt $fails ] && [ $wait -lt 21600 ]; do wait=$((wait * 2)); i=$((i + 1)); done
                    log "Miền CS chưa mở sau $fails lần, thử lại sau $((wait / 60)) phút"
                fi
                next=$(($(uptime_s) + wait))
            fi
            closed=0
        fi
    fi
    sleep "${SCR01_SMS_POLL:-10}"
done
log "Module đã tắt, dừng theo dõi"

# Phần bật tính năng SMS dựa trên SCR01 SMS Receive 0.2.2 của 27Aaron (MIT, xem LICENSE).
MODDIR=${MODDIR:-${0%/*}}
STATE=${SCR01_SMS_STATE:-/data/adb/scr01_sms}
TARGET=/product/overlay/AccentColorCinnamon/AccentColorCinnamonOverlay.apk
PAYLOAD=$MODDIR/payload/AccentColorCinnamonOverlay.apk
IDMAP=/data/resource-cache/product@overlay@AccentColorCinnamon@AccentColorCinnamonOverlay.apk@idmap
OVERLAY=com.android.theme.color.cinnamon
STOCK=7a206d842ad6baa60a22e10df8b154dc92b76e4ee3f5006adfbca9c89e2d8f19
PATCHED=be3101f4bbae894aa86cbe9493e7c110f9d669967a1622e3f5bfc95dd36591cf
FOSSIFY=org.fossify.messages
FOSSIFY_URL=https://github.com/FossifyOrg/Messages/releases/download/1.10.1/messages-25-foss-release.apk
FOSSIFY_SHA=af81e85e0e5442cf22d9669f43ecc42e39737389cff8fe91fd0ef58dab59703d

log() {
    mkdir -p "$STATE"; chmod 700 "$STATE"
    [ -f "$STATE/run.log" ] && [ "$(wc -c < "$STATE/run.log")" -gt 65536 ] && mv -f "$STATE/run.log" "$STATE/run.log.1"
    echo "$(date '+%F %T') $*" >> "$STATE/run.log"; echo "$*"
}
active() { [ ! -e "$MODDIR/disable" ] && [ ! -e "$MODDIR/remove" ]; }
run() { timeout 15 "$@"; }
uptime_s() { cut -d. -f1 /proc/uptime; }
wait_for() { # số lần, giây chờ, lệnh
    left=$1; pause=$2; shift 2
    until "$@"; do left=$((left - 1)); [ $left -gt 0 ] || return 1; sleep "$pause"; done
}

# --- Mạng ---
# Đọc trạng thái đăng ký một lần cho cả hai miền: CS và PS.
scan() {
    line=$(run dumpsys telephony.registry 2>/dev/null | grep -m1 'mServiceState=')
    domain_of CS; CS=$state; domain_of PS; PS=$state
}
# Vòng theo dõi chạy cả ngày, nên tách chuỗi bằng shell thay vì gọi thêm tiến trình.
domain_of() {
    state=${line#*domain=$1 transportType=WWAN registrationState=}
    [ "$state" = "$line" ] && state= || state=${state%%[!A-Z_]*}
}
up() { [ "$1" = HOME ] || [ "$1" = ROAMING ]; }
# Giống chọn SERVICE DOMAIN = CS + PS trong menu dịch vụ. ISemTelephony giao dịch 27,
# invokeOemRilRequestRawForSubscriber(sub, 02 04 00 05 00). Dịch vụ chỉ nhận UID hệ thống.
open_cs() {
    sub=$(content query --uri content://telephony/siminfo --projection _id:sim_id --where 'sim_id=0' 2>/dev/null |
        grep -oE '_id=[0-9]+' | head -n 1 | cut -d= -f2)
    [ -n "$sub" ] || return 1
    su 1000 -c "service call isemtelephony 27 i32 $sub i32 5 i32 83887106 i32 0 i32 256" 2>&1 |
        grep -q '0x00000000: 00000000 00000000 '
}

# --- Tính năng SMS của Android ---
hash_of() { sha256sum "$1" 2>/dev/null | cut -c1-64; }
view_hash() { run nsenter -t "$1" -m -- sha256sum "$TARGET" 2>/dev/null | cut -c1-64; }
sms_resource() {
    [ "$(run cmd overlay lookup android android:bool/config_sms_capable 2>/dev/null)" = true ] &&
        [ "$(run cmd overlay lookup com.android.phone android:bool/config_sms_capable 2>/dev/null)" = true ]
}
phone_capable() { run dumpsys phone 2>/dev/null | grep -Eq 'isSmsCapable[=:][[:space:]]*true'; }
boot_id() { cat /proc/sys/kernel/random/boot_id; }
phone_restarted() { phone_capable && [ "$(cat "$STATE/phone" 2>/dev/null)" = "$(boot_id)" ]; }
# In gói đang giữ vai trò SMS của user 0, hoặc null.
role() {
    run dumpsys role 2>/dev/null | awk '
    /user_id=|userId=/ { u=($0~/(user_id|userId)=0([^0-9]|$)/); a=0 }
    u && /name=/ { a=($0~/name=android\.app\.role\.SMS([^A-Za-z0-9_.]|$)/) }
    u && a && /holders=/ { sub(/^.*holders=/,""); gsub(/[][{}[:space:]]/,""); v=$0; a=0 }
    END { print (v=="" ? "null" : v) }'
}
has_role() { [ "$(role)" != null ]; }
# Gắn overlay có config_sms_capable=true vào từng không gian mount đang dùng. Không ghi phân vùng.
lift_overlay() {
    chmod 0644 "$PAYLOAD" && chcon u:object_r:vendor_overlay_file:s0 "$PAYLOAD" || return 1
    seen=; changed=0
    for pid in 1 $(pidof system_server zygote64 zygote com.android.phone com.google.android.permissioncontroller); do
        ns=$(readlink "/proc/$pid/ns/mnt" 2>/dev/null); [ -n "$ns" ] || continue
        case " $seen " in *" $ns "*) continue;; esac
        case "$(view_hash "$pid")" in
            "$PATCHED") ;;
            "$STOCK") nsenter -t "$pid" -m -- mount -o bind "$PAYLOAD" "$TARGET" && [ "$(view_hash "$pid")" = "$PATCHED" ] || return 1; changed=1;;
            *) return 1;;
        esac
        seen="$seen $ns"
    done
    [ $changed = 0 ] && sms_resource && return 0
    rm -f "$STATE/phone"
    ids=$(pidof idmap2d) && kill $ids 2>/dev/null; sleep 1
    rm -f "$IDMAP"; run cmd overlay disable --user 0 "$OVERLAY" >/dev/null 2>&1
    run cmd overlay enable --user 0 "$OVERLAY" >/dev/null && wait_for 15 1 sms_resource
}
ensure_fossify() {
    installed "$FOSSIFY" && return 0
    apk=/data/local/tmp/scr01-sms-fossify.apk; rm -f "$apk"
    log "Chưa có ứng dụng SMS, đang tải Fossify Messages"
    timeout 180 /data/adb/ksu/bin/busybox wget -q -O "$apk" "$FOSSIFY_URL" 2>/dev/null
    if [ "$(hash_of "$apk")" = "$FOSSIFY_SHA" ] && timeout 180 pm install -r --user 0 "$apk" 2>&1 | grep -q Success; then rc=0; else rc=1; fi
    rm -f "$apk"; return $rc
}
installed() { [ -n "$1" ] && pm path "$1" 2>/dev/null | grep -q '^package:'; }
# Android bỏ vai trò SMS mỗi lần khởi động vì lúc đó tính năng SMS còn tắt. Nhớ ứng dụng đã chọn để trả lại.
save_role() { holder=$(role); [ "$holder" = null ] || [ "$holder" = "$(cat "$STATE/app" 2>/dev/null)" ] || echo "$holder" > "$STATE/app"; }
ensure_role() {
    has_role && { save_role; return 0; }
    app=$(cat "$STATE/app" 2>/dev/null)
    installed "$app" || { app=$FOSSIFY; ensure_fossify || { log "Không tải hoặc cài được Fossify Messages"; return 1; }; }
    has_role || run cmd role add-role-holder --user 0 android.app.role.SMS "$app" >/dev/null 2>&1
    if ! wait_for 10 1 has_role; then
        # Bật lại ứng dụng để Android xét lại vai trò mặc định.
        run pm disable-user --user 0 "$app" >/dev/null 2>&1; run pm enable --user 0 "$app" >/dev/null 2>&1
        wait_for 10 1 has_role || { log "Chưa đặt được ứng dụng SMS mặc định"; return 1; }
    fi
    save_role
}

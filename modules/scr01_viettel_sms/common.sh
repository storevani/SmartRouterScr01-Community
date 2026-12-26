TARGET=/prism/etc/carriers/KDI/imsupdate.json
STOCK=193961298e647ea060f66a022c02921994cec1e165265b33d239bc69b8896e14
STATE=/data/adb/scr01_viettel_sms
SWITCH=content://com.sec.ims.settings/imsswitch

log() {
    mkdir -p "$STATE"; chmod 700 "$STATE"
    [ -f "$STATE/run.log" ] && [ "$(wc -c < "$STATE/run.log")" -gt 65536 ] && mv -f "$STATE/run.log" "$STATE/run.log.1"
    echo "$(date '+%F %T') $*" >> "$STATE/run.log"; echo "$*"
}
fail() { log "FAIL $*"; exit 1; }
hash_in() { nsenter -t "$1" -m -- sha256sum "$2" 2>/dev/null | cut -c1-64; }
registered() { dumpsys secims 2>/dev/null | grep -F 'IMS Profile: [Name : VIETTEL VOLTE' | grep -qF 'state: [REGISTERED]'; }

set_smsip() { content update --uri "$SWITCH" --bind service:s:smsip --bind "enabled:b:$1" >/dev/null 2>&1; }

# Hủy đăng ký trước khi dừng dịch vụ để mạng không giữ địa chỉ cũ.
restart_ims() {
    was=0
    if registered; then
        was=1; set_smsip false
        n=0; while registered && [ $n -lt 10 ]; do sleep 1; n=$((n + 1)); done
    fi
    old=$(pidof com.sec.imsservice); [ -z "$old" ] || kill $old
    n=0
    while new=$(pidof com.sec.imsservice); [ -z "$new" ] || [ "$new" = "$old" ]; do
        [ $n -lt 30 ] || return 1
        sleep 1; n=$((n + 1))
    done
    [ $was = 1 ] || return 0
    n=0
    until content query --uri "$SWITCH" 2>/dev/null | grep -q 'name=smsip, enabled=1'; do
        [ $n -lt 10 ] || return 1
        set_smsip true; sleep 1; n=$((n + 1))
    done
}

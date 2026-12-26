#!/system/bin/sh
# Giữ mức pin và TTL cho Smart Router. Chạy bằng root, độc lập với ứng dụng để vẫn sạc lại khi ứng dụng bị đóng.
# $1: thư mục riêng của ứng dụng, có conf "mức_dừng ttl" (ttl 0 là tắt) và ttl_loader. Mất conf (gỡ ứng dụng) thì trả về mặc định rồi thoát.
DIR=$1
POWER=${GUARD_POWER:-/sys/class/power_supply}
NET=${GUARD_NET:-/sys/class/net}
HOLD=${GUARD_HOLD:-/proc/mtk_battery_cmd/current_cmd}
UPTIME=${GUARD_UPTIME:-/proc/uptime}
SLATE=$POWER/battery/batt_slate_mode

number() { case "$1" in ''|*[!0-9]*) return 1;; esac; }
put() { read -r was < "$1"; [ "$was" = "$2" ] || echo "$2" > "$1"; }
# Xả: chạy bằng pin dù cắm nguồn. Giữ: dùng nguồn ngoài, không nạp pin.
# Trình điều khiển Samsung có thể sạc lại dù nút giữ vẫn đọc ra 1, nên ghi lại mỗi lượt.
# Nếu vẫn sạc, mức pin vượt quá 1% và nhánh xả kéo về.
charge() { if [ "$2" = 1 ]; then echo "0 1" > "$HOLD"; else put "$HOLD" "0 0"; fi; put "$SLATE" "$1"; }

battery() {
    level=; read -r level < "$POWER/battery/capacity"; number "$level" || level=
    plugged=; read -r plugged < "$POWER/charger/online"
    read -r drain < "$SLATE"; read -r _ hold < "$HOLD"
    if [ "$stop" = 0 ] || [ -z "$level" ] || [ "$level" -lt 20 ] || [ "$plugged" = 0 ]; then drain=0; hold=0
    elif [ "$level" -gt $((stop + 1)) ]; then drain=1; hold=1
    elif [ "$level" -ge "$stop" ]; then hold=1; [ "$level" -gt "$stop" ] || drain=0
    else drain=0; [ "$level" -gt $((stop - 5)) ] || hold=0
    fi
    charge "$drain" "$hold"
}

attached() { tc filter show dev "$1" egress 2>/dev/null | grep -q 'pref 49 bpf'; }
# Lượt đầu và khi đổi số thì gắn lại, vì bộ lọc cũ có thể mang TTL khác.
ttl() {
    active=0
    for path in "$NET"/rmnet*; do
        read -r state < "$path/operstate"; read -r type < "$path/type"; link=${path##*/}
        # Chỉ giao diện di động dạng IP thô. Chương trình đọc tiêu đề IP từ byte đầu.
        case "$state:$type" in up:519|up:520|unknown:519|unknown:520) ;; *) continue;; esac
        if [ "$ttl" != 0 ]; then
            if [ "$applied" != "$ttl" ] && attached "$link"; then tc filter del dev "$link" egress prio 49; fi
            if ! attached "$link"; then
                tc qdisc add dev "$link" clsact 2>/dev/null
                read -r index < "$path/ifindex"
                "$DIR/ttl_loader" "$index" "$ttl" || { failure=ttl$?; continue; }
            fi
            active=$((active + 1))
        elif attached "$link"; then tc filter del dev "$link" egress prio 49 || failure=ttl
        fi
    done 2>/dev/null
    applied=$ttl
}

[ "${GUARD_TEST:-}" = 1 ] || [ "$(id -u)" = 0 ] || exit 1
[ -f "$DIR/conf" ] || exit 1
old=; read -r old < "$DIR/pid"
if number "$old" && [ "$old" != $$ ] && [ -r "/proc/$old/cmdline" ] && tr '\0' ' ' < "/proc/$old/cmdline" 2>/dev/null | grep -Fq "$DIR/guard.sh"; then kill "$old"; fi
echo $$ > "$DIR/pid"
{ echo -1000 > /proc/$$/oom_score_adj; } 2>/dev/null

applied=
while :; do
    stop=0; ttl=0; failure=ok
    if [ ! -f "$DIR/conf" ]; then battery; ttl; exit 0; fi
    read -r owner < "$DIR/pid"; [ "$owner" = $$ ] || exit 0
    read -r stop ttl < "$DIR/conf"
    case "$stop" in 0|70|80|90) ;; *) stop=0;; esac
    if ! number "$ttl" || [ ${#ttl} -gt 3 ] || [ "$ttl" -lt 32 ] || [ "$ttl" -gt 255 ]; then ttl=0; fi
    battery; ttl
    read -r up _ < "$UPTIME"; read -r drain < "$SLATE"; read -r _ hold < "$HOLD"
    echo "${up%.*} ${level:--} $drain $hold $active $failure" > "$DIR/state"
    [ "${GUARD_TEST:-}" != 1 ] || exit 0
    [ "$stop" != 0 ] || [ "$ttl" != 0 ] || exit 0
    sleep 30
done

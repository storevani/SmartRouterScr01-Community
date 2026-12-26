#!/system/bin/sh
# Trả lại tệp cấu hình gốc và cho dịch vụ IMS nạp lại. Không đổi công tắc của module khác.
. "${0%/*}/common.sh"
n=0
while [ "$(hash_in 1 "$TARGET")" != "$STOCK" ] && [ $n -lt 4 ]; do nsenter -t 1 -m -- umount "$TARGET" || break; n=$((n + 1)); done
[ "$(hash_in 1 "$TARGET")" = "$STOCK" ] || fail "chưa trả lại được tệp gốc"
restart_ims || fail "dịch vụ IMS không chạy lại"
log "Đã hoàn tác"

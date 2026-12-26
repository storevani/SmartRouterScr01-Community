#!/system/bin/sh
# Nút Action trong KernelSU Next: xem trạng thái, không thay đổi gì.
MODDIR=${0%/*}; . "$MODDIR/common.sh"
yes_no() { "$@" >/dev/null 2>&1 && echo "có" || echo "chưa"; }
scan
echo "Nhà mạng:        $(getprop gsm.sim.operator.alpha) ($(getprop gsm.sim.operator.numeric))"
echo "Bật tính năng SMS: $(yes_no phone_restarted)"
echo "Ứng dụng SMS:    $(role)"
echo "Dữ liệu 4G/5G:   ${PS:-không rõ}"
echo "Miền CS:         ${CS:-không rõ}"
up "$CS" && echo "Sẵn sàng gửi và nhận SMS." || echo "Chưa sẵn sàng. Nếu vừa khởi động hoặc đổi SIM, chờ 3 phút."
echo; tail -n 8 "$STATE/run.log" 2>/dev/null

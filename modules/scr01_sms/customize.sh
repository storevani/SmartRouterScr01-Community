[ "$(getprop ro.product.model)" = SCR01 ] || abort "Chỉ dành cho SCR01"
[ "$(getprop ro.build.version.incremental)" = SCR01KDU1AVK2 ] || abort "Chỉ dành cho firmware SCR01KDU1AVK2"
# Các module này cùng đổi tính năng SMS hoặc miền CS. Chạy chung sẽ khởi động lại dịch vụ điện thoại nhiều lần.
for old in scr01_sms_receive scr01_viettel_sms scr01_cs_domain SCR01_SMS_Enable; do
    [ ! -d "/data/adb/modules/$old" ] || [ -e "/data/adb/modules/$old/remove" ] ||
        abort "Hãy gỡ module $old trước"
done
set_perm_recursive "$MODPATH" 0 0 0755 0644

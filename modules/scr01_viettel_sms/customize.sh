[ "$(getprop ro.product.model)" = SCR01 ] || abort "Chỉ dành cho SCR01"
[ "$(getprop ro.build.version.incremental)" = SCR01KDU1AVK2 ] || abort "Chỉ dành cho firmware SCR01KDU1AVK2"
set_perm_recursive "$MODPATH" 0 0 0755 0644

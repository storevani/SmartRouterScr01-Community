# Fixed command with no UI, intent or network parameters. Addresses stay on device.
export PATH=/system/bin:/system/xbin
exec 2>/dev/null
fail() { echo "$1"; exit 1; }
[ "$(id -u)" = 0 ] || fail ROOT
# Read-only recovery check after the app has observed its sharing child exit.
# A failed or empty read is not evidence of cleanup.
if [ "$action" = check_clean ]; then
    observed=$(ip -4 rule show) || fail CHECK
    [ -n "$observed" ] || fail CHECK
    printf '%s\n' "$observed" | awk '$1 !~ /^[0-9]+:$/ {bad=1} $1=="17542:" {busy=1} END {exit bad || busy || NR==0}' || fail BUSY
    for table in filter nat; do
        observed=$(iptables -w 2 -t "$table" -S) || fail CHECK
        [ -n "$observed" ] || fail CHECK
        printf '%s\n' "$observed" | awk '$1 != "-P" && $1 != "-N" && $1 != "-A" {bad=1} /SCR01_NB/ {busy=1} END {exit bad || busy || NR==0}' || fail BUSY
    done
    echo CLEAN
    exit 0
fi
hotspot() {
    dumpsys tethering | awk '/(swlan|wlan|ap)[0-9]+ - TetheredState/ {print $1}'
}
ap=$(hotspot)
echo "$ap" | grep -Eq '^(swlan|wlan|ap)[0-9]+$' || fail WIFI
[ "$(echo "$ap" | wc -l)" = 1 ] || fail WIFI
[ "$(cat /proc/sys/net/ipv4/ip_forward)" = 1 ] || fail WIFI
case "${provider:-io.netbird.client}" in
    io.netbird.client) pkg=io.netbird.client ;;
    com.tailscale.ipn) pkg=com.tailscale.ipn ;;
    *) fail VPN ;;
esac
uid=$(cmd package list packages -U --user 0 "$pkg" | awk -v target="package:$pkg" '$1==target{sub(/^uid:/,"",$2);print $2}')
case "$uid" in ''|*[!0-9]*) fail VPN ;; esac
owner() {
    [ -n "$uid" ] && dumpsys connectivity | grep -F "InterfaceName: $tun " | grep -Eq "OwnerUid: ?$uid([^0-9]|$)"
}
lanRoute() {
    ip -4 route show table "$ap" | awk -v dev="$ap" '$2=="dev" && $3==dev && $1~/^[0-9.]+\/[0-9]+$/ {print $1}'
}
lan=$(lanRoute)
[ -n "$lan" ] && [ "$(echo "$lan" | wc -l)" = 1 ] || fail WIFI
# Only specific RFC1918 and shared address space routes, never a VPN default.
# Tailscale installs one route per peer. One 100.64.0.0/10 selector covers them all: the lookup
# still uses the tunnel table, so an address without a peer route falls through to the next rule.
# List peers one by one when a wider tunnel route (exit node) or the Wi-Fi range overlaps.
routes() {
    merge=0
    [ "$pkg" = com.tailscale.ipn ] && merge=1
    ip -4 route show table "$tun" | awk -v dev="$tun" -v lan="$lan" -v merge="$merge" '
        function num(s, a) {split(s,a,"[.]");return ((a[1]*256+a[2])*256+a[3])*256+a[4]}
        BEGIN {
            split(lan,l,"/"); start=num(l[1]); end=start+2^(32-l[2])
            low=num("100.64.0.0"); high=low+2^22
            if(start<high && end>low) merge=0
        }
        $1=="default" {merge=0}
        $2=="dev" && $3==dev && $1~/^[0-9.]+(\/[0-9]+)?$/ {
            split($1,p,"/"); bits=(p[2]==""?32:p[2]+0)
            split(p[1],a,"[.]")
            if(bits<10 && num(p[1])<high && num(p[1])+2^(32-bits)>low) merge=0
            if (!((a[1]==10 && bits>=8) ||
                  (a[1]==172 && a[2]>=16 && a[2]<=31 && bits>=12) ||
                  (a[1]==192 && a[2]==168 && bits>=16) ||
                  (a[1]==100 && a[2]>=64 && a[2]<=127 && bits>=10))) next
            if(num(p[1])<end && num(p[1])+2^(32-bits)>start) next
            if(a[1]==100) peer[++peers]=$1
            else print $1
        }
        END {
            if(peers && merge) print "100.64.0.0/10"
            else for(i=1;i<=peers;i++) print peer[i]
        }' | sort -u
}
returnPath() { ip -4 rule show | grep -Fq "iif $tun lookup $ap"; }
pref=17542
unused() { ip -4 rule show | awk -v n="$pref:" '$1==n {busy=1} END {exit busy || NR==0}'; }
unused || fail BUSY
for table in filter nat; do
    existing=$(iptables -w 2 -t "$table" -S) || fail FILTER
    echo "$existing" | grep -q SCR01_NB && fail BUSY
done
# One identical policy priority. Each rule is removed by its complete selector.
policy() { ip -4 rule "$1" pref "$pref" iif "$ap" from "$lan" to "$2" lookup "$tableId"; }
out() { iptables -w 2 "$@" -i "$ap" -o "$tun" -s "$lan" -m comment --comment SCR01_NB_OUT -j ACCEPT; }
back() { iptables -w 2 "$@" -i "$tun" -o "$ap" -d "$lan" -m conntrack --ctstate ESTABLISHED,RELATED -m comment --comment SCR01_NB_IN -j ACCEPT; }
nat() { iptables -w 2 -t nat "$@" -o "$tun" -s "$lan" -m comment --comment SCR01_NB_NAT -j MASQUERADE; }
added=""
forward=0
reverse=0
snat=0
clear_rules() {
    error=0
    for dest in $added; do policy del "$dest" || unused || error=1; done
    if [ "$snat" = 1 ]; then nat -D POSTROUTING || error=1; fi
    if [ "$reverse" = 1 ]; then back -D FORWARD || error=1; fi
    if [ "$forward" = 1 ]; then out -D FORWARD || error=1; fi
    added=""
    forward=0
    reverse=0
    snat=0
    [ "$error" = 0 ] && unused
}
cleanup() {
    trap - EXIT HUP INT TERM
    if clear_rules && [ "$dirty" = 0 ]; then echo CLOSED; else echo CLEANUP; fi
}
# Android removes tunnel names before the old policy rules are deleted.
table_id() {
    awk -v dev="$tun" '$2==dev && $1~/^[0-9]+$/ {print $1}' /data/misc/net/rt_tables
}
prepare() {
    reason=VPN
    tun=$(ls /sys/class/net | grep -E '^tun[0-9]+$')
    [ -n "$tun" ] || return 1
    [ "$(echo "$tun" | wc -l)" = 1 ] || fail VPN
    owner || return 1
    index=$(cat "/sys/class/net/$tun/ifindex") || return 1
    tableId=$(table_id)
    case "$tableId" in ''|*[!0-9]*) return 1 ;; esac
    [ "$tableId" -ge 1000 ] || return 1
    reason=RETURN
    returnPath || return 1
    reason=TARGET
    targets=$(routes)
    [ -n "$targets" ] || return 1
    count=$(echo "$targets" | wc -l)
    [ "$count" -le 32 ] || fail TARGET
    [ "$(table_id)" = "$tableId" ] && owner
}
same_wifi() {
    [ "$(hotspot)" = "$ap" ] && [ "$(lanRoute)" = "$lan" ] &&
    [ "$(cat /proc/sys/net/ipv4/ip_forward)" = 1 ]
}
same_vpn() {
    [ "$(cat "/sys/class/net/$tun/ifindex")" = "$index" ] &&
    [ "$(table_id)" = "$tableId" ] && owner && returnPath && [ "$(routes)" = "$targets" ]
}
install_rules() {
    unused || fail BUSY
    out -I FORWARD 1 || fail FILTER
    forward=1
    back -I FORWARD 1 || fail FILTER
    reverse=1
    nat -I POSTROUTING 1 || fail FILTER
    snat=1
    for dest in $targets; do
        policy add "$dest" || fail ROUTE
        added="$added $dest"
    done
}
intact() {
    [ "$(ip -4 rule show | grep -c "^$pref:")" = "$count" ] &&
    out -C FORWARD && back -C FORWARD && nat -C POSTROUTING
}
heartbeat() {
    echo "$1"
    read -r -t 15 line && [ "$line" = keep ] || exit 0
}
prepare || fail "$reason"
[ "$action" = start ] || { echo "READY $count"; exit 0; }
dirty=0
trap cleanup EXIT
trap 'exit 1' HUP INT TERM
while same_wifi; do
    install_rules
    while same_wifi && same_vpn; do
        intact || fail LOST
        heartbeat "ACTIVE $count"
    done
    [ "$pkg" = com.tailscale.ipn ] && same_wifi || fail LOST
    clear_rules || { dirty=1; exit 1; }
    # EOF, stop or a hotspot change cancels automatic rebinding.
    heartbeat WAITING
    while same_wifi && ! prepare; do
        heartbeat WAITING
    done
done
fail LOST

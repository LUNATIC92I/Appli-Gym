#!/bin/bash
# Laboratoire réseau isolé (espaces de noms Linux) utilisé pour produire les captures du manuel.
#
#   poste (10.10.20.15, DHCP)  ┐
#   attaquant (10.10.20.66)    ├─ br0 (point de capture, équivalent d'un port SPAN)
#   passerelle (10.10.20.1)    ┘    DNS et DHCP (dnsmasq)
#        ├─ 10.10.30.1 ── srv (10.10.30.20 intranet, .25 FTP, .30 SSH)
#        └─ 100.64.0.1 ── inet (203.0.113.10 portail TLS, 198.51.100.23, 203.0.113.77)
#
# Usage : lab_reseau.sh start | stop
set -e
DIR="$(cd "$(dirname "$0")" && pwd)"
RUN=/tmp/lab-wireshark
NS="poste attaquant passerelle srv inet"

stop() {
  for n in $NS; do ip netns pids $n 2>/dev/null | xargs -r kill 2>/dev/null || true; ip netns del $n 2>/dev/null || true; done
  ip link del br0 2>/dev/null || true
  for v in vposte vatt vgw; do ip link del $v 2>/dev/null || true; done
}

veth_vers_pont() { # $1 = ns, $2 = nom côté pont, $3 = nom côté ns, $4 = MAC
  ip link add $2 type veth peer name t$2
  ip link set t$2 netns $1
  ip link set $2 master br0 up
  ip netns exec $1 ip link set t$2 name $3
  ip netns exec $1 ip link set $3 address $4
  ip netns exec $1 ip link set $3 up
  ip netns exec $1 ip link set lo up
  ip netns exec $1 ethtool -K $3 tso off gso off gro off tx off >/dev/null 2>&1 || true
}

start() {
  stop
  mkdir -p $RUN
  for n in $NS; do ip netns add $n; done
  ip link add br0 type bridge
  ip link set br0 type bridge ageing_time 0   # le pont diffuse tout : br0 voit le trafic comme un port miroir
  ip link set br0 up
  ip link set br0 promisc on
  # Pas d'IPv6 automatique : les captures restent lisibles
  for n in $NS; do ip netns exec $n sysctl -qw net.ipv6.conf.all.disable_ipv6=1 net.ipv6.conf.default.disable_ipv6=1 2>/dev/null || true; done
  sysctl -qw net.ipv6.conf.br0.disable_ipv6=1 2>/dev/null || true

  veth_vers_pont poste vposte eth0 00:0c:29:3a:1f:15
  veth_vers_pont attaquant vatt eth0 00:0c:29:9b:42:66
  veth_vers_pont passerelle vgw lan0 00:1b:54:3c:4d:01
  ip netns exec passerelle ip addr add 10.10.20.1/24 dev lan0
  ip netns exec attaquant ip addr add 10.10.20.66/24 dev eth0
  ip netns exec attaquant ip route add default via 10.10.20.1

  # Segment serveurs
  ip link add srv0 type veth peer name gwsrv
  ip link set srv0 netns srv; ip link set gwsrv netns passerelle
  ip netns exec srv ip link set srv0 address 00:50:56:30:00:20 up
  ip netns exec srv ip link set lo up
  for a in 20 25 30; do ip netns exec srv ip addr add 10.10.30.$a/24 dev srv0; done
  ip netns exec srv ip route add default via 10.10.30.1
  ip netns exec passerelle ip addr add 10.10.30.1/24 dev gwsrv
  ip netns exec passerelle ip link set gwsrv up

  # Segment Internet simulé
  ip link add wan0 type veth peer name inet0
  ip link set wan0 netns passerelle; ip link set inet0 netns inet
  ip netns exec passerelle ip addr add 100.64.0.1/30 dev wan0
  ip netns exec passerelle ip link set wan0 up
  ip netns exec inet ip addr add 100.64.0.2/30 dev inet0
  ip netns exec inet ip link set inet0 up
  ip netns exec inet ip link set lo up
  for a in 203.0.113.10 198.51.100.23 203.0.113.77 192.0.2.53; do ip netns exec inet ip addr add $a/32 dev lo; done
  ip netns exec inet ip route add 10.10.0.0/16 via 100.64.0.1
  ip netns exec passerelle ip route add default via 100.64.0.2
  ip netns exec passerelle sysctl -qw net.ipv4.ip_forward=1
  for n in poste attaquant passerelle srv inet; do
    for i in $(ip netns exec $n ls /sys/class/net); do ip netns exec $n ethtool -K $i tso off gso off gro off tx off >/dev/null 2>&1 || true; done
  done

  # DNS et DHCP sur la passerelle
  ip netns exec passerelle dnsmasq --conf-file="$DIR/dnsmasq.conf" --pid-file=$RUN/dnsmasq.pid \
       --dhcp-leasefile=$RUN/leases --log-facility=$RUN/dnsmasq.log
}

case "$1" in
  start) start ;;
  stop) stop ;;
  *) echo "usage: $0 start|stop"; exit 1 ;;
esac

#!/bin/bash
# Configura esta máquina virtual según su papel: nombre, IP fija y archivo de Compose.
# Uso, dentro de la máquina virtual:  sudo bash vm-configurar.sh datos|cache|servicios
set -e

case "$1" in
  datos)     ip=10 ;;
  cache)     ip=20 ;;
  servicios) ip=50 ;;
  *) echo "Uso: sudo bash vm-configurar.sh datos|cache|servicios" >&2; exit 1 ;;
esac

red="${RED:-192.168.56}"            # red solo-anfitrión de VirtualBox
internet="${INTERNET:-enp0s3}"      # adaptador 1: NAT
interna="${INTERNA:-enp0s8}"        # adaptador 2: solo anfitrión

cd "$(dirname "$0")"
[ "$(id -u)" = 0 ] || { echo "Falta sudo al inicio del comando" >&2; exit 1; }
[ -f .env ] || { echo "Falta infra/.env: crearlo primero con cp .env.example .env" >&2; exit 1; }
for tarjeta in "$internet" "$interna"; do
  [ -e "/sys/class/net/$tarjeta" ] || { echo "No existe el adaptador $tarjeta. Revisar los dos adaptadores de red en VirtualBox" >&2; exit 1; }
done

# 1. Qué piezas corren aquí y dónde están las demás
sed -i -E '/^#?(COMPOSE_FILE|IP_DATOS|IP_CACHE)=/d' .env
cat >> .env <<FIN
COMPOSE_FILE=vm-$1.yml
IP_DATOS=$red.10
IP_CACHE=$red.20
FIN

# 2. Nombre de la máquina
hostnamectl set-hostname "festiva-$1"
sed -i '/ festiva-/d' /etc/hosts
echo "127.0.1.1 festiva-$1" >> /etc/hosts

# 3. Red: Internet automático e IP fija interna. La configuración anterior queda guardada.
mkdir -p /etc/cloud/cloud.cfg.d /root/netplan-anterior
echo 'network: {config: disabled}' > /etc/cloud/cloud.cfg.d/99-festiva.cfg
find /etc/netplan -name '*.yaml' ! -name 60-festiva.yaml -exec mv {} /root/netplan-anterior/ \;
cat > /etc/netplan/60-festiva.yaml <<FIN
network:
  version: 2
  ethernets:
    $internet:
      dhcp4: true
    $interna:
      dhcp4: false
      addresses: [$red.$ip/24]
FIN
chmod 600 /etc/netplan/60-festiva.yaml
netplan generate

echo "Lista: festiva-$1 con IP $red.$ip. Reiniciar con: sudo reboot"

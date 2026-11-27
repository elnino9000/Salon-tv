#!/usr/bin/env bash
# Salon'u kaldırır, HOME tuşu hizmetini ve ekran koruyucuyu eski haline getirir.
# Kullanım: ./uninstall.sh [TV_IP]
set -euo pipefail

PKG=com.salon.tv
SERVICE="$PKG/$PKG.HomeKeyService"
IP="${1:-}"

if [ -n "$IP" ]; then
  [[ "$IP" == *:* ]] || IP="$IP:5555"
  adb connect "$IP"
fi
adb wait-for-device

cur=$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')
new=$(printf '%s' "$cur" | tr ':' '\n' | grep -v -x -F "$SERVICE" | grep -v '^null$' | paste -sd: - || true)
if [ -z "$new" ]; then
  adb shell settings delete secure enabled_accessibility_services
else
  adb shell settings put secure enabled_accessibility_services "$new"
fi

if adb shell settings get secure screensaver_components | grep -q "$PKG"; then
  adb shell settings delete secure screensaver_components
fi

adb uninstall "$PKG" || true
echo "Salon kaldırıldı. HOME tuşu yine Google TV ana ekranını açar."

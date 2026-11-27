#!/usr/bin/env bash
# Salon'u Google TV / Android TV cihazına ADB ile kurar.
#
# Kullanım:
#   ./install.sh 192.168.1.50            # TV'nin IP adresi; Salon.apk yoksa son sürümü indirir
#   ./install.sh 192.168.1.50 app.apk    # belirli bir APK ile
#   ./install.sh                         # USB ile bağlı / zaten "adb connect" yapılmış cihaz
#
# TV'de önce: Ayarlar > Sistem > Hakkında > "Android TV OS derlemesi"ne 7 kez bas,
# sonra Ayarlar > Sistem > Geliştirici seçenekleri > "USB hata ayıklama" ve
# (varsa) "Kablosuz hata ayıklama"yı aç.
set -euo pipefail

REPO="${SALON_REPO:-elnino9000/salon-tv}"
PKG=com.salon.tv
SERVICE="$PKG/$PKG.HomeKeyService"
DREAM="$PKG/$PKG.ClockDream"
IP="${1:-}"
APK="${2:-Salon.apk}"

command -v adb >/dev/null || { echo "adb bulunamadı. Android platform-tools kurulu olmalı."; exit 1; }

if [ -n "$IP" ]; then
  [[ "$IP" == *:* ]] || IP="$IP:5555"
  echo "› $IP adresine bağlanılıyor (TV'de çıkan izni onayla)…"
  adb connect "$IP"
fi
adb wait-for-device

if [ ! -f "$APK" ]; then
  echo "› Son sürüm indiriliyor: github.com/$REPO"
  curl -fL -o "$APK" "https://github.com/$REPO/releases/latest/download/Salon.apk"
fi

echo "› Kuruluyor…"
adb install -r "$APK"

echo "› HOME tuşu hizmeti açılıyor…"
cur=$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')
case "$cur" in
  *"$SERVICE"*) new="$cur" ;;
  ""|null) new="$SERVICE" ;;
  *) new="$cur:$SERVICE" ;;
esac
adb shell settings put secure enabled_accessibility_services "$new"
adb shell settings put secure accessibility_enabled 1

echo "› Ekran koruyucu Salon saat olarak ayarlanıyor…"
adb shell settings put secure screensaver_components "$DREAM"
adb shell settings put secure screensaver_enabled 1

adb shell am start -n "$PKG/.MainActivity" >/dev/null
echo
echo "Tamam. Kumandada HOME'a basınca artık Salon açılır."
echo "Güvenlik için işin bitince TV'de geliştirici seçeneklerindeki hata ayıklamayı kapatabilirsin."

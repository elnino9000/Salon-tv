#!/usr/bin/env bash
# Piyasa TV: ekran koruyucuyu "Tarihten kareler" yapar (telefonda Termux'tan ya da bilgisayardan).
#
# Google TV, dışarıdan kurulan ekran koruyucuların seçilmesine menüden izin vermez;
# bu betik ayarı Wi‑Fi üzerinden (ADB) bir kez yapar. Her şey geri alınabilir.
#
# Kullanım:  bash kur.sh            (TV'nin IP adresini sorar)
#            bash kur.sh 192.168.1.50
set -uo pipefail

PKG=com.salon.tv
DREAM="$PKG/$PKG.photo.PhotoDream"
SAVE="$HOME/.piyasa-eski-ekran-koruyucu"
ADB="${ADB:-}"
SERIAL=""

say()  { printf '%s\n' "$*"; }
ok()   { printf '  ✓ %s\n' "$*"; }
warn() { printf '  ! %s\n' "$*"; }
ask()  { local a; read -r -p "$1 " a; printf '%s' "$a"; }
A() { "$ADB" -s "$SERIAL" "$@"; }
S() { A shell "$@" | tr -d '\r'; }

ensure_adb() {
  if command -v adb >/dev/null 2>&1; then ADB=adb; return; fi
  if [[ "${PREFIX:-}" == *com.termux* ]]; then
    say "› adb kuruluyor…"
    pkg install -y android-tools >/dev/null 2>&1 && command -v adb >/dev/null && { ADB=adb; return; }
  fi
  say "adb bulunamadı. Termux'ta şunu çalıştır: pkg install android-tools"; exit 1
}

connect() {
  local ip="${1:-}"
  if [ -z "$ip" ]; then
    say ""
    say "TV'de bir kez yapılacaklar:"
    say "  1. Ayarlar › Sistem › Hakkında › \"Android TV OS derlemesi\"ne 7 kez bas."
    say "  2. Ayarlar › Sistem › Geliştirici seçenekleri › \"USB hata ayıklama\"yı aç."
    say "  3. TV'nin IP adresi: Ayarlar › Ağ ve İnternet › bağlı Wi‑Fi."
    say ""
    ip=$(ask "TV'nin IP adresi (ör. 192.168.1.50):")
  fi
  [ -z "$ip" ] && { say "IP adresi gerekli."; exit 1; }
  [[ "$ip" == *:* ]] || ip="$ip:5555"
  say "› $ip adresine bağlanılıyor. TV'de \"hata ayıklamaya izin ver\" sorusu çıkarsa \"Her zaman izin ver\"i seç."
  "$ADB" connect "$ip" >/dev/null 2>&1
  for _ in $(seq 1 20); do
    [ "$("$ADB" -s "$ip" get-state 2>/dev/null)" = device ] && { SERIAL="$ip"; ok "Bağlandı: $ip"; return; }
    sleep 1
  done
  say ""
  say "Bağlanamadı. Yeni Google TV'lerde \"Kablosuz hata ayıklama\" ile eşleme gerekir:"
  say "  Geliştirici seçenekleri › Kablosuz hata ayıklama › aç › \"Cihazı eşleme kodu ile eşle\""
  local pair code port
  pair=$(ask "Eşleme ekranındaki IP:port (boş bırakırsan çıkar):")
  [ -z "$pair" ] && exit 1
  code=$(ask "6 haneli eşleme kodu:")
  "$ADB" pair "$pair" "$code" || { say "Eşleme başarısız."; exit 1; }
  port=$(ask "Kablosuz hata ayıklama ana ekranındaki IP:port (eşleme portundan farklıdır):")
  "$ADB" connect "$port" >/dev/null 2>&1
  [ "$("$ADB" -s "$port" get-state 2>/dev/null)" = device ] || { say "Bağlanamadı."; exit 1; }
  SERIAL="$port"; ok "Bağlandı: $port"
}

set_saver() {
  S pm list packages | grep -qx "package:$PKG" || { warn "Önce Piyasa uygulamasını TV'ye kur."; return; }
  local cur; cur=$(S settings get secure screensaver_components)
  [ "$cur" != "$DREAM" ] && [ ! -f "$SAVE" ] && printf '%s' "$cur" > "$SAVE"
  S settings put secure screensaver_components "$DREAM"
  S settings put secure screensaver_enabled 1
  S settings put secure screensaver_activate_on_sleep 1
  S settings put system screen_off_timeout 1200000
  ok "Ekran koruyucu: Tarihten kareler, 20 dakika hareketsizlikte"
  say "› Piyasa tam hızda derleniyor (1 dakika sürebilir)…"
  S cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 && ok "Derlendi"
  S am start -a android.intent.action.MAIN -n com.android.systemui/.Somnambulator >/dev/null 2>&1 \
    && ok "Deneme için ekran koruyucu şimdi açıldı; kumandada bir tuşa basınca kapanır"
}

restore_saver() {
  local old=""; [ -f "$SAVE" ] && old=$(cat "$SAVE")
  if [ -n "$old" ] && [ "$old" != null ]; then
    S settings put secure screensaver_components "$old"
  else
    S settings delete secure screensaver_components >/dev/null
  fi
  rm -f "$SAVE"
  ok "Google'ın ortam modu geri geldi"
}

main() {
  ensure_adb
  connect "${1:-}"
  say ""
  say "  1) Ekran koruyucuyu \"Tarihten kareler\" yap"
  say "  2) Google'ın ortam moduna geri dön"
  case "$(ask "Seçim:")" in
    1) set_saver ;;
    2) restore_saver ;;
    *) say "Çıkılıyor" ;;
  esac
  say "Bitti. İstersen TV'de geliştirici seçeneklerindeki hata ayıklamayı kapatabilirsin."
}

main "$@"

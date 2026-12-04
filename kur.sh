#!/usr/bin/env bash
# "Sinemadan kareler" ekran koruyucusunu Google TV'ye kurar (telefonda Termux'tan ya da bilgisayardan).
#
# Eklenti uygulama satırında görünmez; yalnızca ekran koruyucudur. Google TV, dışarıdan kurulan
# ekran koruyucuların menüden seçilmesine izin vermez; bu betik kurulumu ve ayarı Wi‑Fi üzerinden
# (ADB) bir kez yapar. Her şey geri alınabilir.
#
# Kullanım:  bash kur.sh            (TV'nin IP adresini sorar)
#            bash kur.sh 192.168.1.50
set -uo pipefail

PKG=com.salon.tv
DREAM="$PKG/$PKG.photo.PhotoDream"
SAVE="$HOME/.tarih-eski-ekran-koruyucu"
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
  if ! timeout 15 "$ADB" connect "$ip" >/dev/null 2>&1; then
    say ""
    warn "TV'ye 15 saniyede ulaşılamadı."
    say "  Telefon TV ile AYNI Wi‑Fi'ye bağlı olmalı (mobil veri / 5G ile bağlanmaz)."
    say "  Telefonda Wi‑Fi'yi aç, TV'nin ağına bağlan ve komutu yeniden çalıştır."
    exit 1
  fi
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
  say "› Eklenti indiriliyor…"
  local apk; apk="$(mktemp -d)/SinemadanKareler.apk"
  curl -fsSL -o "$apk" "https://github.com/elnino9000/Salon-tv/releases/latest/download/SinemadanKareler.apk" \
    || { warn "İndirilemedi; internet bağlantısını kontrol et."; return; }
  A install -r "$apk" >/dev/null || { warn "TV'ye kurulamadı."; return; }
  ok "Eklenti kuruldu (uygulama satırında görünmez)"
  S pm clear "$PKG" >/dev/null 2>&1   # eski fotoğraf listesi silinsin, en yenisi hemen insin
  allow_autostart
  local cur; cur=$(S settings get secure screensaver_components)
  [ "$cur" != "$DREAM" ] && [ ! -f "$SAVE" ] && printf '%s' "$cur" > "$SAVE"
  S settings put secure screensaver_components "$DREAM"
  S settings put secure screensaver_enabled 1
  S settings put secure screensaver_activate_on_sleep 1
  S settings put system screen_off_timeout 1200000
  ok "Ekran koruyucu: Sinemadan kareler, 20 dakika hareketsizlikte"
  say "› Eklenti derleniyor…"
  S cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 && ok "Derlendi"
  show_now
}

# TCL gibi bazı TV'ler "otomatik başlatma" izni olmayan uygulamaların servislerini engeller (TclAppBoot).
# Ekran koruyucu bir servis olduğu için bu izin şart.
allow_autostart() {
  local op done=0
  for op in AUTO_START OP_AUTO_START 10008 10021 10022 10037; do
    S appops set "$PKG" "$op" allow 2>&1 | grep -qiE "unknown|error|exception|invalid" || done=1
  done
  local now; now=$(S appops get "$PKG" 2>/dev/null | grep -i "auto" | tr '\n' ' ')
  if [ -n "$now" ]; then ok "Otomatik başlatma izni: $now"; else [ $done = 1 ] && ok "Otomatik başlatma izni verildi"; fi
}

# Ekran koruyucuyu hemen başlatır (Android'in ekran koruyucu servisine "başla" der)
show_now() {
  say "› Ayar kontrolü: $(S settings get secure screensaver_components) · açık: $(S settings get secure screensaver_enabled)"
  S service call dreams 1 >/dev/null 2>&1
  sleep 3
  if S dumpsys dreams 2>/dev/null | grep -qi "dreaming=true\|mCurrentDream.*$PKG\|isDreaming=true"; then
    ok "Ekran koruyucu şimdi açık; kumandada bir tuşa basınca kapanır"
  else
    warn "TV ekran koruyucuyu hemen başlatmadı. Kumandaya dokunmadan 1 dakika bekle: deneme için süre 1 dakikaya indirildi."
    S settings put system screen_off_timeout 60000
    say "  Gördükten sonra süreyi 20 dakikaya geri almak için: bash kur.sh ve menüden 1"
  fi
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
  A uninstall "$PKG" >/dev/null 2>&1 && ok "Eklenti TV'den kaldırıldı"
}

# Sorun bulmak için: ekran koruyucuyu başlatır, TV'nin kayıtlarından ilgili satırları gösterir
diagnose() {
  say "› Kontrol ediliyor…"
  say "  kurulu: $(S pm list packages | grep -c "package:$PKG\$") · seçili: $(S settings get secure screensaver_components) · açık: $(S settings get secure screensaver_enabled)"
  say "  sürüm: $(S getprop ro.build.version.release) · cihaz: $(S getprop ro.product.model)"
  say "  izinler: $(S appops get "$PKG" 2>/dev/null | tr '\n' ' ' | cut -c1-300)"
  A logcat -c >/dev/null 2>&1
  S service call dreams 1 >/dev/null 2>&1
  sleep 8
  say "──── dreams ────"
  S dumpsys dreams 2>/dev/null | grep -iE "dream|component|enabled" | head -15
  say "──── kayıt ────"
  A logcat -d 2>/dev/null | grep -iE "salon|PhotoDream|DreamService|DreamController|DreamManager|AndroidRuntime|FATAL" | tail -25
  say "────────────"
  say "Bu ekranın fotoğrafını gönder (gerekirse yukarı kaydırıp iki fotoğraf)."
}

main() {
  ensure_adb
  connect "${1:-}"
  say ""
  say "  1) \"Tarihten kareler\" ekran koruyucusunu kur / güncelle"
  say "  2) Kaldır, Google'ın ortam moduna geri dön"
  say "  3) Ekran koruyucuyu şimdi göster"
  say "  4) Sorun bul (kayıtları göster)"
  case "$(ask "Seçim:")" in
    1) set_saver ;;
    2) restore_saver ;;
    3) allow_autostart; show_now ;;
    4) diagnose ;;
    *) say "Çıkılıyor" ;;
  esac
  say "Bitti. İstersen TV'de geliştirici seçeneklerindeki hata ayıklamayı kapatabilirsin."
}

main "$@"

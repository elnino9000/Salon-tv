#!/usr/bin/env bash
# Salon TV araçları (Mac / Linux)
#
# Wi‑Fi ile TV'ye bağlanır ve menüden şunları yapar:
#   1) Salon'u kur / güncelle        4) Reklamlı Google TV ana ekranını kapat
#   2) Gereksiz uygulamaları temizle  5) Yapılanları geri al
#   3) TV'yi hızlandır                6) Salon'u kaldır
#
# Kullanım:  ./salon.sh            (IP adresini sorar)
#            ./salon.sh 192.168.1.50
#
# Kaldırılan sistem uygulamaları silinmez, yalnızca bu kullanıcıdan kaldırılır;
# "Yapılanları geri al" hepsini geri getirir. Kayıt: salon-kaldirilanlar.txt
set -uo pipefail

REPO="${SALON_REPO:-elnino9000/Salon-tv}"
PKG=com.salon.tv
ADDON=com.salon.tv.homekey
SERVICE="$ADDON/$ADDON.HomeKeyService"
DREAM="$PKG/$PKG.photo.PhotoDream"
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LOG="$DIR/salon-kaldirilanlar.txt"
ADB="${ADB:-}"
SERIAL=""

# Google TV / Android TV'de çoğu evde gereksiz olan uygulamalar: paket|açıklama
JUNK=(
  "com.google.android.apps.tv.dreamx|Google ortam modu (öneri ve reklam gösteren ekran koruyucu)"
  "com.google.android.tvrecommendations|Ana ekran öneri servisi"
  "com.google.android.leanbacklauncher.recommendations|Android TV öneri servisi"
  "com.google.android.play.games|Google Play Oyunlar"
  "com.google.android.videos|Google TV / Play Filmler mağazası"
  "com.google.android.youtube.tvmusic|YouTube Music"
  "com.google.android.youtube.tvkids|YouTube Kids"
  "com.google.android.feedback|Google geri bildirim gönderici"
  "com.google.android.tv.bugreportsender|Hata raporu gönderici"
  "com.google.android.marvin.talkback|TalkBack ekran okuyucu"
  "com.android.printspooler|Yazdırma servisi"
  "com.google.android.partnersetup|Üretici kurulum yardımcısı"
  "com.netflix.ninja|Netflix"
  "com.amazon.amazonvideo.livingroom|Prime Video"
  "com.disney.disneyplus|Disney+"
  "com.wbd.stream|HBO Max"
  "com.spotify.tv.android|Spotify"
  "com.apple.atve.androidtv.appletv|Apple TV"
)
# Google TV'nin reklamlı ana ekranı ve onu geri açan kurulum yardımcısı
STOCK_HOME=(
  com.google.android.apps.tv.launcherx
  com.google.android.tungsten.setupwraith
  com.google.android.tvlauncher
  com.google.android.leanbacklauncher
)

say()  { printf '%s\n' "$*"; }
ok()   { printf '  ✓ %s\n' "$*"; }
warn() { printf '  ! %s\n' "$*"; }
ask()  { local a; read -r -p "$1 " a; printf '%s' "$a"; }
yes_no() { local a; a=$(ask "$1 [e/H]"); [[ "$a" =~ ^[eEyY] ]]; }
A() { "$ADB" -s "$SERIAL" "$@"; }
S() { A shell "$@" | tr -d '\r'; }

ensure_adb() {
  if [ -n "$ADB" ]; then return; fi
  if command -v adb >/dev/null 2>&1; then ADB=adb; return; fi
  if [ -x "$DIR/platform-tools/adb" ]; then ADB="$DIR/platform-tools/adb"; return; fi
  if [[ "${PREFIX:-}" == *com.termux* ]]; then
    say "› Telefonda adb kuruluyor…"
    pkg install -y android-tools >/dev/null 2>&1 && command -v adb >/dev/null && { ADB=adb; return; }
    say "adb kurulamadı. Termux'ta şunu çalıştır: pkg install android-tools"; exit 1
  fi
  say "› adb bulunamadı, Google'ın platform-tools paketi indiriliyor (bir kez)…"
  local os=linux; [ "$(uname)" = Darwin ] && os=darwin
  curl -fsSL -o "$DIR/platform-tools.zip" "https://dl.google.com/android/repository/platform-tools-latest-$os.zip" \
    && unzip -q -o "$DIR/platform-tools.zip" -d "$DIR" && rm -f "$DIR/platform-tools.zip" \
    || { say "İndirilemedi. https://developer.android.com/tools/releases/platform-tools adresinden elle kur."; exit 1; }
  ADB="$DIR/platform-tools/adb"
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

installed() { S pm list packages | grep -qx "package:$1"; }

fetch_apk() { # $1: dosya adı (Salon.apk / SalonHome.apk) → yerel yol
  if [ -f "$DIR/$1" ]; then printf '%s' "$DIR/$1"; return; fi
  local f; f="$(mktemp -d)/$1"
  curl -fsSL -o "$f" "https://github.com/$REPO/releases/latest/download/$1" || return 1
  printf '%s' "$f"
}

install_salon() {
  local apk home
  say "› Salon ve HOME tuşu eklentisi hazırlanıyor…"
  apk="${SALON_APK:-$(fetch_apk Salon.apk)}" || { warn "İndirilemedi (github.com/$REPO)."; return; }
  home="${SALON_HOME_APK:-$(fetch_apk SalonHome.apk)}" || { warn "Eklenti indirilemedi."; return; }
  say "› Kuruluyor…"
  A install -r "$apk" >/dev/null || { warn "Salon kurulamadı."; return; }
  ok "Salon kuruldu"
  A install -r "$home" >/dev/null || { warn "HOME tuşu eklentisi kurulamadı."; return; }
  ok "HOME tuşu eklentisi kuruldu"
  local cur new
  cur=$(S settings get secure enabled_accessibility_services)
  case "$cur" in
    *"$SERVICE"*) new="$cur" ;;
    ""|null) new="$SERVICE" ;;
    *) new="$cur:$SERVICE" ;;
  esac
  S settings put secure enabled_accessibility_services "$new"
  S settings put secure accessibility_enabled 1
  ok "HOME tuşu artık Salon'u açıyor"
  S settings put secure screensaver_components "$DREAM"
  S settings put secure screensaver_enabled 1
  S settings put secure screensaver_activate_on_sleep 1
  S settings put system screen_off_timeout 1200000
  ok "Ekran koruyucu: Salon fotoğrafları, 20 dakika hareketsizlikte"
  S appops set "$PKG" REQUEST_INSTALL_PACKAGES allow >/dev/null 2>&1 && ok "Uygulama içinden güncelleme izni verildi"
  say "› Salon tam hızda derleniyor (1-2 dakika sürebilir)…"
  S cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 && ok "Salon tam hızda derlendi: geçişler akıcı"
  S am start -n "$PKG/.MainActivity" >/dev/null
}

remove_pkg() { # paketi bu kullanıcıdan kaldırır, kayda yazar
  if S pm uninstall -k --user 0 "$1" | grep -q Success; then
    echo "REMOVED $1" >> "$LOG"; ok "Kaldırıldı: $1"
  else
    warn "Kaldırılamadı: $1"
  fi
}

clean_apps() {
  say ""
  say "Her uygulama için sorulacak. Emin değilsen Enter'a bas (kaldırılmaz)."
  say "Kaldırılanlar 5) Yapılanları geri al ile geri getirilebilir."
  say ""
  local all; all=$(S pm list packages)
  local found=0 entry pkg desc
  for entry in "${JUNK[@]}"; do
    pkg="${entry%%|*}"; desc="${entry#*|}"
    grep -qx "package:$pkg" <<<"$all" || continue
    found=1
    yes_no "Kaldırılsın mı: $desc ($pkg)?" && remove_pkg "$pkg"
  done
  [ $found = 0 ] && ok "Bilinen gereksiz uygulama bulunamadı"
  say ""
  if yes_no "Sonradan yüklenmiş diğer uygulamaları da tek tek sorayım mı? (Bunlar tamamen silinir, Play Store'dan yeniden kurulabilir)"; then
    for pkg in $(S pm list packages -3 | sed 's/^package://' | sort); do
      [ "$pkg" = "$PKG" ] && continue
      if yes_no "Silinsin mi: $pkg?"; then
        A uninstall "$pkg" 2>/dev/null | grep -q Success && ok "Silindi: $pkg" || warn "Silinemedi: $pkg"
      fi
    done
  fi
}

speed_up() {
  S settings put global window_animation_scale 0.5
  S settings put global transition_animation_scale 0.5
  S settings put global animator_duration_scale 0.5
  ok "Animasyonlar 2 kat hızlı"
  S pm trim-caches 9999999999999 >/dev/null 2>&1 && ok "Uygulama önbellekleri temizlendi"
  S am kill-all >/dev/null 2>&1 && ok "Arka plandaki uygulamalar kapatıldı"
  if installed com.google.android.apps.tv.dreamx; then
    yes_no "Google ortam modu (arka planda çalışan, öneri gösteren ekran koruyucu) kaldırılsın mı?" \
      && remove_pkg com.google.android.apps.tv.dreamx
  fi
  say "  Daha fazlası için 2) Gereksiz uygulamaları temizle."
}

kill_stock_home() {
  installed "$PKG" || { warn "Önce Salon'u kur (1). Yoksa TV'de ana ekran kalmaz."; return; }
  say ""
  say "Google TV'nin kendi (reklamlı) ana ekranı devre dışı bırakılacak; HOME her zaman Salon'u açar."
  say "Bilinen yan etkiler: Google TV'nin öneri satırları, profil ve \"Sizin için\" sekmesi kaybolur."
  say "Ayarlar, Salon › ⚙ Ayarlar › Android TV ayarları'ndan açılır. Geri almak için 5."
  local a; a=$(ask "Devam etmek için EVET yaz:")
  [ "$a" = EVET ] || { say "Vazgeçildi."; return; }
  local p
  for p in "${STOCK_HOME[@]}"; do
    installed "$p" || continue
    if S pm disable-user --user 0 "$p" | grep -qi "disabled"; then
      echo "DISABLED $p" >> "$LOG"; ok "Devre dışı: $p"
    else
      warn "Devre dışı bırakılamadı: $p"
    fi
  done
  S cmd package set-home-activity "$PKG/.MainActivity" >/dev/null 2>&1
  S input keyevent KEYCODE_HOME
  ok "Reklamsız mod açık"
}

restore() {
  local p line
  for p in "${STOCK_HOME[@]}"; do
    installed "$p" && S pm enable "$p" >/dev/null 2>&1
  done
  ok "Google TV ana ekranı yeniden etkin"
  if [ -f "$LOG" ]; then
    while read -r line; do
      case "$line" in
        "REMOVED "*) p="${line#REMOVED }"
          S cmd package install-existing "$p" | grep -q -i "installed" && ok "Geri geldi: $p" || warn "Geri getirilemedi (Play Store'dan kur): $p" ;;
      esac
    done < "$LOG"
    mv "$LOG" "$LOG.eski"
  fi
  S settings put global window_animation_scale 1
  S settings put global transition_animation_scale 1
  S settings put global animator_duration_scale 1
  ok "Animasyonlar normal"
}

uninstall_salon() {
  # Önce stok ana ekran açılmalı; yoksa TV ana ekransız kalır
  local p
  for p in "${STOCK_HOME[@]}"; do installed "$p" && S pm enable "$p" >/dev/null 2>&1; done
  local cur new
  cur=$(S settings get secure enabled_accessibility_services)
  new=$(printf '%s' "$cur" | tr ':' '\n' | grep -v -x -F "$SERVICE" | grep -v '^null$' | paste -sd: - || true)
  if [ -z "$new" ]; then S settings delete secure enabled_accessibility_services >/dev/null
  else S settings put secure enabled_accessibility_services "$new"; fi
  S settings get secure screensaver_components | grep -q "$PKG" && S settings delete secure screensaver_components >/dev/null
  A uninstall "$ADDON" >/dev/null 2>&1
  A uninstall "$PKG" >/dev/null 2>&1
  ok "Salon kaldırıldı, Google TV ana ekranı geri geldi"
}

main() {
  ensure_adb
  connect "${1:-}"
  while true; do
    say ""
    say "──── Salon TV araçları ────"
    say "  1) Salon'u kur / güncelle"
    say "  2) Gereksiz uygulamaları temizle"
    say "  3) TV'yi hızlandır"
    say "  4) Reklamlı Google TV ana ekranını tamamen kapat"
    say "  5) Yapılanları geri al"
    say "  6) Salon'u kaldır"
    say "  0) Çıkış"
    case "$(ask "Seçim:")" in
      1) install_salon ;;
      2) clean_apps ;;
      3) speed_up ;;
      4) kill_stock_home ;;
      5) restore ;;
      6) uninstall_salon ;;
      0|q|"") break ;;
      *) say "Geçersiz seçim" ;;
    esac
  done
  say "Bitti. Güvenlik için TV'de geliştirici seçeneklerindeki hata ayıklamayı kapatabilirsin."
}

[ "${SALON_TEST:-}" = 1 ] || main "$@"

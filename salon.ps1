# Salon TV araçları (Windows)
#
# Wi‑Fi ile TV'ye bağlanır ve menüden şunları yapar:
#   1) Salon'u kur / güncelle        4) Reklamlı Google TV ana ekranını kapat
#   2) Gereksiz uygulamaları temizle  5) Yapılanları geri al
#   3) TV'yi hızlandır                6) Salon'u kaldır
#
# Kullanım: salon.bat dosyasına çift tıkla (ya da: salon.bat 192.168.1.50)
param([string]$Ip = "")

$ErrorActionPreference = "Continue"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ProgressPreference = "SilentlyContinue"

$Repo = if ($env:SALON_REPO) { $env:SALON_REPO } else { "elnino9000/Salon-tv" }
$Pkg = "com.salon.tv"
$Addon = "com.salon.tv.homekey"
$Service = "$Addon/$Addon.HomeKeyService"
$Dream = "$Pkg/$Pkg.photo.PhotoDream"
$Dir = $PSScriptRoot
$Log = Join-Path $Dir "salon-kaldirilanlar.txt"
$script:Adb = ""
$script:Serial = ""

$Junk = @(
  @("com.google.android.apps.tv.dreamx", "Google ortam modu (öneri ve reklam gösteren ekran koruyucu)"),
  @("com.google.android.tvrecommendations", "Ana ekran öneri servisi"),
  @("com.google.android.leanbacklauncher.recommendations", "Android TV öneri servisi"),
  @("com.google.android.play.games", "Google Play Oyunlar"),
  @("com.google.android.videos", "Google TV / Play Filmler mağazası"),
  @("com.google.android.youtube.tvmusic", "YouTube Music"),
  @("com.google.android.youtube.tvkids", "YouTube Kids"),
  @("com.google.android.feedback", "Google geri bildirim gönderici"),
  @("com.google.android.tv.bugreportsender", "Hata raporu gönderici"),
  @("com.google.android.marvin.talkback", "TalkBack ekran okuyucu"),
  @("com.android.printspooler", "Yazdırma servisi"),
  @("com.google.android.partnersetup", "Üretici kurulum yardımcısı"),
  @("com.netflix.ninja", "Netflix"),
  @("com.amazon.amazonvideo.livingroom", "Prime Video"),
  @("com.disney.disneyplus", "Disney+"),
  @("com.wbd.stream", "HBO Max"),
  @("com.spotify.tv.android", "Spotify"),
  @("com.apple.atve.androidtv.appletv", "Apple TV")
)
$StockHome = @(
  "com.google.android.apps.tv.launcherx",
  "com.google.android.tungsten.setupwraith",
  "com.google.android.tvlauncher",
  "com.google.android.leanbacklauncher"
)

function Ok($m)   { Write-Host "  ✓ $m" -ForegroundColor Green }
function Warn($m) { Write-Host "  ! $m" -ForegroundColor Yellow }
function Ask($m)  { return (Read-Host $m) }
function YesNo($m) { return ((Read-Host "$m [e/H]") -match '^[eEyY]') }

# adb komutu; çıktıyı tek metin olarak döndürür
function A { $out = & $script:Adb -s $script:Serial @args 2>&1; return (($out | Out-String) -replace "`r", "").Trim() }
function S { return (A shell @args) }

function Ensure-Adb {
  $cmd = Get-Command adb -ErrorAction SilentlyContinue
  if ($cmd) { $script:Adb = $cmd.Source; return }
  $local = Join-Path $Dir "platform-tools\adb.exe"
  if (-not (Test-Path $local)) {
    Write-Host "› adb bulunamadı, Google'ın platform-tools paketi indiriliyor (bir kez)…"
    $zip = Join-Path $Dir "platform-tools.zip"
    try {
      Invoke-WebRequest -UseBasicParsing -Uri "https://dl.google.com/android/repository/platform-tools-latest-windows.zip" -OutFile $zip
      Expand-Archive -Path $zip -DestinationPath $Dir -Force
      Remove-Item $zip
    } catch {
      Write-Host "İndirilemedi. https://developer.android.com/tools/releases/platform-tools adresinden elle kur."
      exit 1
    }
  }
  $script:Adb = $local
}

function Try-Serial($s) {
  for ($i = 0; $i -lt 20; $i++) {
    $st = ((& $script:Adb -s $s get-state 2>$null) | Out-String).Trim()
    if ($st -eq "device") { return $true }
    Start-Sleep -Seconds 1
  }
  return $false
}

function Connect($ip) {
  if (-not $ip) {
    Write-Host ""
    Write-Host "TV'de bir kez yapılacaklar:"
    Write-Host "  1. Ayarlar › Sistem › Hakkında › 'Android TV OS derlemesi'ne 7 kez bas."
    Write-Host "  2. Ayarlar › Sistem › Geliştirici seçenekleri › 'USB hata ayıklama'yı aç."
    Write-Host "  3. TV'nin IP adresi: Ayarlar › Ağ ve İnternet › bağlı Wi‑Fi."
    Write-Host ""
    $ip = Ask "TV'nin IP adresi (ör. 192.168.1.50)"
  }
  if (-not $ip) { Write-Host "IP adresi gerekli."; exit 1 }
  if ($ip -notmatch ":") { $ip = "$($ip):5555" }
  Write-Host "› $ip adresine bağlanılıyor. TV'de izin sorusu çıkarsa 'Her zaman izin ver'i seç."
  & $script:Adb connect $ip | Out-Null
  if (Try-Serial $ip) { $script:Serial = $ip; Ok "Bağlandı: $ip"; return }
  Write-Host ""
  Write-Host "Bağlanamadı. Yeni Google TV'lerde 'Kablosuz hata ayıklama' ile eşleme gerekir:"
  Write-Host "  Geliştirici seçenekleri › Kablosuz hata ayıklama › aç › 'Cihazı eşleme kodu ile eşle'"
  $pair = Ask "Eşleme ekranındaki IP:port (boş bırakırsan çıkar)"
  if (-not $pair) { exit 1 }
  $code = Ask "6 haneli eşleme kodu"
  & $script:Adb pair $pair $code
  $port = Ask "Kablosuz hata ayıklama ana ekranındaki IP:port (eşleme portundan farklıdır)"
  & $script:Adb connect $port | Out-Null
  if (Try-Serial $port) { $script:Serial = $port; Ok "Bağlandı: $port"; return }
  Write-Host "Bağlanamadı."; exit 1
}

function Packages { return ((S pm list packages) -split "`n" | ForEach-Object { $_.Trim() -replace '^package:', '' }) }
function Installed($p) { return (Packages) -contains $p }

function Fetch-Apk($name) {
  $local = Join-Path $Dir $name
  if (Test-Path $local) { return $local }
  $f = Join-Path $env:TEMP $name
  Invoke-WebRequest -UseBasicParsing -Uri "https://github.com/$Repo/releases/latest/download/$name" -OutFile $f
  return $f
}

function Install-Salon {
  Write-Host "› Salon ve HOME tuşu eklentisi hazırlanıyor…"
  try {
    $apk = if ($env:SALON_APK) { $env:SALON_APK } else { Fetch-Apk "Salon.apk" }
    $homeApk = Fetch-Apk "SalonHome.apk"
  } catch { Warn "İndirilemedi (github.com/$Repo)."; return }
  Write-Host "› Kuruluyor…"
  $r = A install -r $apk
  if ($r -notmatch "Success") { Warn "Salon kurulamadı: $r"; return }
  Ok "Salon kuruldu"
  $r = A install -r $homeApk
  if ($r -notmatch "Success") { Warn "HOME tuşu eklentisi kurulamadı: $r"; return }
  Ok "HOME tuşu eklentisi kuruldu"
  $cur = S settings get secure enabled_accessibility_services
  if ($cur -like "*$Service*") { $new = $cur }
  elseif (-not $cur -or $cur -eq "null") { $new = $Service }
  else { $new = "$($cur):$Service" }
  S settings put secure enabled_accessibility_services $new | Out-Null
  S settings put secure accessibility_enabled 1 | Out-Null
  Ok "HOME tuşu artık Salon'u açıyor"
  S settings put secure screensaver_components $Dream | Out-Null
  S settings put secure screensaver_enabled 1 | Out-Null
  S settings put secure screensaver_activate_on_sleep 1 | Out-Null
  S settings put system screen_off_timeout 1200000 | Out-Null
  Ok "Ekran koruyucu: Salon fotoğrafları, 20 dakika hareketsizlikte"
  S appops set $Pkg REQUEST_INSTALL_PACKAGES allow | Out-Null
  Ok "Uygulama içinden güncelleme izni verildi"
  S am start -n "$Pkg/.MainActivity" | Out-Null
}

function Remove-Pkg($p) {
  if ((S pm uninstall -k --user 0 $p) -match "Success") {
    Add-Content -Path $Log -Value "REMOVED $p" -Encoding UTF8; Ok "Kaldırıldı: $p"
  } else { Warn "Kaldırılamadı: $p" }
}

function Clean-Apps {
  Write-Host ""
  Write-Host "Her uygulama için sorulacak. Emin değilsen Enter'a bas (kaldırılmaz)."
  Write-Host "Kaldırılanlar 5) Yapılanları geri al ile geri getirilebilir."
  Write-Host ""
  $all = Packages
  $found = $false
  foreach ($j in $Junk) {
    if ($all -notcontains $j[0]) { continue }
    $found = $true
    if (YesNo "Kaldırılsın mı: $($j[1]) ($($j[0]))?") { Remove-Pkg $j[0] }
  }
  if (-not $found) { Ok "Bilinen gereksiz uygulama bulunamadı" }
  Write-Host ""
  if (YesNo "Sonradan yüklenmiş diğer uygulamaları da tek tek sorayım mı? (Bunlar tamamen silinir, Play Store'dan yeniden kurulabilir)") {
    $third = (S pm list packages -3) -split "`n" | ForEach-Object { $_.Trim() -replace '^package:', '' } | Where-Object { $_ -and $_ -ne $Pkg } | Sort-Object
    foreach ($p in $third) {
      if (YesNo "Silinsin mi: $p?") {
        if ((A uninstall $p) -match "Success") { Ok "Silindi: $p" } else { Warn "Silinemedi: $p" }
      }
    }
  }
}

function Speed-Up {
  S settings put global window_animation_scale 0.5 | Out-Null
  S settings put global transition_animation_scale 0.5 | Out-Null
  S settings put global animator_duration_scale 0.5 | Out-Null
  Ok "Animasyonlar 2 kat hızlı"
  S pm trim-caches 9999999999999 | Out-Null
  Ok "Uygulama önbellekleri temizlendi"
  S am kill-all | Out-Null
  Ok "Arka plandaki uygulamalar kapatıldı"
  if (Installed "com.google.android.apps.tv.dreamx") {
    if (YesNo "Google ortam modu (arka planda çalışan, öneri gösteren ekran koruyucu) kaldırılsın mı?") {
      Remove-Pkg "com.google.android.apps.tv.dreamx"
    }
  }
  Write-Host "  Daha fazlası için 2) Gereksiz uygulamaları temizle."
}

function Kill-StockHome {
  if (-not (Installed $Pkg)) { Warn "Önce Salon'u kur (1). Yoksa TV'de ana ekran kalmaz."; return }
  Write-Host ""
  Write-Host "Google TV'nin kendi (reklamlı) ana ekranı devre dışı bırakılacak; HOME her zaman Salon'u açar."
  Write-Host "Bilinen yan etkiler: Google TV'nin öneri satırları, profil ve 'Sizin için' sekmesi kaybolur."
  Write-Host "Ayarlar, Salon › ⚙ Ayarlar › Android TV ayarları'ndan açılır. Geri almak için 5."
  if ((Ask "Devam etmek için EVET yaz") -cne "EVET") { Write-Host "Vazgeçildi."; return }
  $all = Packages
  foreach ($p in $StockHome) {
    if ($all -notcontains $p) { continue }
    if ((S pm disable-user --user 0 $p) -match "disabled") {
      Add-Content -Path $Log -Value "DISABLED $p" -Encoding UTF8; Ok "Devre dışı: $p"
    } else { Warn "Devre dışı bırakılamadı: $p" }
  }
  S cmd package set-home-activity "$Pkg/.MainActivity" | Out-Null
  S input keyevent KEYCODE_HOME | Out-Null
  Ok "Reklamsız mod açık"
}

function Enable-StockHome {
  $all = Packages
  foreach ($p in $StockHome) { if ($all -contains $p) { S pm enable $p | Out-Null } }
}

function Restore {
  Enable-StockHome
  Ok "Google TV ana ekranı yeniden etkin"
  if (Test-Path $Log) {
    foreach ($line in Get-Content $Log -Encoding UTF8) {
      if ($line -like "REMOVED *") {
        $p = $line.Substring(8)
        if ((S cmd package install-existing $p) -match "installed") { Ok "Geri geldi: $p" }
        else { Warn "Geri getirilemedi (Play Store'dan kur): $p" }
      }
    }
    Move-Item -Force $Log "$Log.eski"
  }
  S settings put global window_animation_scale 1 | Out-Null
  S settings put global transition_animation_scale 1 | Out-Null
  S settings put global animator_duration_scale 1 | Out-Null
  Ok "Animasyonlar normal"
}

function Uninstall-Salon {
  Enable-StockHome   # önce stok ana ekran; yoksa TV ana ekransız kalır
  $cur = S settings get secure enabled_accessibility_services
  $new = (($cur -split ":") | Where-Object { $_ -and $_ -ne $Service -and $_ -ne "null" }) -join ":"
  if (-not $new) { S settings delete secure enabled_accessibility_services | Out-Null }
  else { S settings put secure enabled_accessibility_services $new | Out-Null }
  if ((S settings get secure screensaver_components) -like "*$Pkg*") { S settings delete secure screensaver_components | Out-Null }
  A uninstall $Addon | Out-Null
  A uninstall $Pkg | Out-Null
  Ok "Salon kaldırıldı, Google TV ana ekranı geri geldi"
}

Ensure-Adb
Connect $Ip
while ($true) {
  Write-Host ""
  Write-Host "──── Salon TV araçları ────"
  Write-Host "  1) Salon'u kur / güncelle"
  Write-Host "  2) Gereksiz uygulamaları temizle"
  Write-Host "  3) TV'yi hızlandır"
  Write-Host "  4) Reklamlı Google TV ana ekranını tamamen kapat"
  Write-Host "  5) Yapılanları geri al"
  Write-Host "  6) Salon'u kaldır"
  Write-Host "  0) Çıkış"
  switch (Ask "Seçim") {
    "1" { Install-Salon }
    "2" { Clean-Apps }
    "3" { Speed-Up }
    "4" { Kill-StockHome }
    "5" { Restore }
    "6" { Uninstall-Salon }
    { $_ -in @("0", "q", "") } { Write-Host "Bitti. Güvenlik için TV'de geliştirici seçeneklerindeki hata ayıklamayı kapatabilirsin."; exit 0 }
    default { Write-Host "Geçersiz seçim" }
  }
}

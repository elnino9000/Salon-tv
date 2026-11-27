# Salon

Google TV ve Android TV için reklamsız, hızlı, kişisel bir ana ekran. HOME'a basınca Google TV'nin reklamlı önerileri yerine Salon açılır.

![Salon ana ekranı](docs/ana-ekran.png)

Hobi projesi; olduğu gibi paylaşılır (MIT). Google, Netflix ya da YouTube ile bağı yoktur.

## Ekranda ne var

**Solda: öneriler.** Seçili önerinin büyük görseli ve ayrıntısı, altında "Senin için" kartları. Öneriler her ~20 dakikada bir yeniden karılır.

- **Netflix:** Türkiye Top 10, Dünya Top 10 ve benzer yapımlardan rastgele öneriler. Türkçe adı, açıklaması, **IMDb puanı**, türü, sezon sayısı, yılı ve yaş sınırıyla. OK ile yapım doğrudan Netflix'te açılır.
- **YouTube:**
  - Türkiye'nin **son 1–2 günlük gündemi**: en çok izlenen yeni videolar.
  - **İlgi alanların:** Salon'dan açtığın videolardan kendiliğinden çıkar, telefondan da eklenir. Örneğin yapay zeka videoları açtıysan bir süre onlar önerilir.
  - **Sık izlediğin kanallar:** iki kez video açtığın kanallar kendiliğinden eklenir.
  - Kısa videolar, canlı yayın kayıtları ve eski videolar gelmez. Karmaşık küçük resimler tam ekrana yayılmaz; çerçeveli bir kartta durur. BÜYÜK HARFLİ başlıklar normal harfe çevrilir.

![YouTube önerisi seçiliyken](docs/ana-ekran-youtube.png)

**Sağda: siyah-kırmızı panel.** Saat ve tarih, hava durumu, dolar/euro/gram altın/BIST (30 sn'de bir), alt alta uygulamalar (uygulamanın TV logosuyla). HOME'a basınca ya da bir yerden dönünce seçim hep en üstteki uygulamaya gelir. OK'a basılı tutunca menü açılır: Taşı, Aç, Gizle, Uygulama bilgileri, Kaldır.

**Fotoğraf ekran koruyucusu.** Kumandaya 20 dakika dokunulmazsa açılır. Wikimedia Commons "Seçkin resimler" arşivinden 2.000'den fazla yüksek çözünürlüklü fotoğraf gösterir: manzaralar, sanat eserleri, tarihten kareler, uzay, hayvanlar, mimari ve Türkiye. Seçki her hafta yenilenir. 4K ekranda 3840 px, diğerlerinde 1920 px fotoğraf kullanılır.

![Ekran koruyucu](docs/ekran-koruyucu.png)

**Telefondan yönetim.** TV'deki QR kodu okut. Ad, şehir ve piyasa sembollerini ayarla; ilgi alanı ve kanal ekle; uygulamaları gizle ya da kaldır; telefondan TV'ye APK gönderip kur.

## Akıcılık

- **R8 ve önceden derleme:** sürüm R8 ile küçültülür; APK'daki temel profil (baseline profile) Salon'un kodunu ilk açılışta makine koduna çevirtir. Termux kurulumu (menü **1**) ayrıca `cmd package compile -m speed` ile tamamını tam hızda derler.
- **Animasyonsuz liste:** uygulama satırları büyüme animasyonu kullanmaz; seçim anında kırmızıya döner.
- **Önbellek:** öne çıkan görseller önceden indirilip belleğe alınır. Kumandayla gezinirken bekleme olmaz; büyük görsel ancak seçim 0,12 sn durunca değişir.
- **Akıllı yenileme:** her veri kendi aralığıyla yenilenir (piyasa 30 sn, hava 10 dk, gündem 20 dk, Netflix 6 saat). Salon'a geri dönünce vakti gelmemiş hiçbir şey yeniden çekilmez.
- **Uygulama listesi:** yalnızca bir uygulama kurulunca ya da kaldırılınca yeniden okunur.
- **Sınırlı yeniden çizim:** her bölüm yalnızca kendi verisini izler. Fiyat değişince sadece fiyatlar, dakika değişince sadece saat yeniden çizilir.

## Kurulum (telefon + kumanda)

1. TV'de Play Store'dan **Downloader**'ı kur. Şu adresi aç ve **Yükle**'ye bas:

   ```
   github.com/elnino9000/Salon-tv/releases/latest/download/Salon.apk
   ```

2. Salon açılınca QR kodu telefonla okut ve PIN'i gir.
3. **HOME tuşu, ekran koruyucu ve derin temizlik** için telefon sayfasındaki ilgili bölümdeki komutu kopyala, Termux'a yapıştır ve menüden **1**'i seç.
   - Bu adım HOME tuşu eklentisini (`SalonHome.apk`) kurar ve sistem ekran koruyucusunu "Salon fotoğrafları" yapar.
   - Eklenti ayrıdır, çünkü Google Play Protect erişilebilirlik hizmeti içeren uygulamaların internetten kurulmasını engeller.

**Güncelleme.** Yeni sürüm çıkınca panelde "Salon ayarları · Güncelleme var" yazar. Ayarlar › Salon'u güncelle'ye bas.

## Veriler nereden gelir

API anahtarı yok; TV yalnızca küçük JSON dosyalarını indirir.

| Veri | Kaynak | Yenilenme |
| --- | --- | --- |
| YouTube gündemi | `tools/youtube_oneriler.py` (YouTube araması: bugün + izlenmeye göre) → `veri` dalı | ~20 dk |
| Netflix | `tools/netflix_top10.py` (Tudum Top 10, netflix.com/tr yapım sayfaları, IMDb açık veri) → `veri/netflix-tr.json` | her gün |
| Ekran koruyucu | `tools/ekran_koruyucu.py` (Wikimedia Commons seçkin resimler) → `veri/ekran-koruyucu.json` | haftalık |
| İlgi alanları, kanallar | TV doğrudan YouTube'dan | 30–60 dk |
| Piyasalar | Yahoo Finance (BIST ~15 dk gecikmeli) | 30 sn |
| Hava durumu | Open-Meteo | 10 dk |

## Derleme

JDK 17 ve Android SDK gerekir.

```bash
./gradlew assembleRelease                 # app/build/outputs/apk/release/app-release.apk
SALON_SHOT_DIR=… ./gradlew :app:recordPaparazziDebug   # ekran görüntüleri
```

`main` dalına yapılan her push'ta GitHub Actions APK'yı derler ve **Releases** sayfasına koyar.

> İmzalama anahtarı (`app/salon.keystore`), güncellemeler eskisinin üzerine kurulabilsin diye depoda duruyor. Kişisel kullanım için yeterli; Play Store için kendi gizli anahtarını kullan.

## Kod haritası

| Dosya | Görevi |
| --- | --- |
| `MainActivity.kt` | Ekran, menüler, boşta kalınca fotoğraf gösterisi |
| `HomeModel.kt` | Tüm veriler ve yenilenme zamanları |
| `SalonApplication.kt` | Görsel yükleyici (önbellek, kimlik) |
| `ui/HomeScreen.kt` | Ana ekran |
| `ui/Mix.kt` | Önerilerin 20 dakikalık karışımı |
| `ui/SettingsScreen.kt`, `ui/Dialogs.kt`, `ui/PhoneDialog.kt` | Ayarlar ve pencereler |
| `data/Media.kt` | YouTube (kanal akışı, arama, ilgi alanları), gündem, Netflix |
| `data/Apps.kt`, `Markets.kt`, `Weather.kt`, `Store.kt`, `Updater.kt` | Uygulamalar, piyasa, hava, ayarlar, güncelleme |
| `photo/` | Fotoğraf ekran koruyucusu |
| `phone/PhonePanel.kt`, `assets/panel.html` | Telefondan yönetim (ev ağında, PIN'li) |
| `homekey/` | HOME tuşu eklentisi |
| `salon.sh` | Telefondan (Termux) ya da bilgisayardan ADB ile kurulum, temizlik, reklamsız mod |

## Lisans

MIT

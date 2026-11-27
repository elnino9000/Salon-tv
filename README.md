# Salon

Google TV ve Android TV için reklamsız, hızlı, kişisel bir ana ekran. HOME'a bastığında Google TV'nin reklamlı önerileri yerine tek bakışta saat, piyasalar, hava durumu ve kendi uygulamaların gelir.

![Salon ana ekranı](docs/ana-ekran.png)

Tasarımı [Loca](https://github.com/ayhankorkmaz/loca)'dan esinlenmiştir. Hobi projesidir ve olduğu gibi paylaşılır (MIT). Google ya da uygulama sağlayıcılarıyla bağı yoktur.

## Ekranda ne var

**Sol sütun: saat ve piyasalar**
- Büyük serif saat. Dakika değişince rakam kayarak gelir. Altında selamlama ("İyi akşamlar, Onur") ve tarih.
- Dolar, euro, gram altın ve BIST 100 kutuları. Her kutuda günlük değişim ve gün içi grafik var. En fazla 6 sembol eklenebilir: `THYAO.IS`, `BTC-USD`, `GC=F`…
- BIST seansının açık mı kapalı mı olduğu ve verinin kaç dakikalık olduğu gösterilir. Bağlantı koparsa uyarı çıkar.

**Orta kart: şimdi ne açsam**
- Bu saatte ve bu günlerde en çok açtığın uygulamayı önerir ("Cuma akşamı favorin"). Tek tuşla açılır.
- Yalnızca Salon'dan yaptığın açılışlara bakar. Ek izin istemez, veri cihazdan çıkmaz.

**Sağ kart: hava durumu**
- Şu anki sıcaklık, hissedilen sıcaklık, nem ve rüzgâr.
- Önümüzdeki 12 saat (2 saatte bir) ve 3 günlük tahmin.
- Yağış bekleniyorsa "16:00 civarı yağış · %70" uyarısı çıkar. Yağmur ya da kar varken kartta hafif bir animasyon oynar.
- Kartın rengi gökyüzüne göre değişir: açık, bulutlu, yağmurlu ya da gece.

**Alt sıra: uygulamalar**
- Markaların renginde, isimli kutular. Bilinmeyen uygulamaların rengi simgesinden çıkarılır.
- OK'a basılı tutunca şu menü açılır: **Aç, Taşı, Gizle, Uygulama bilgileri, Kaldır**.
- Sıralama elle, en çok kullanılana göre ya da A'dan Z'ye yapılabilir.

**Ayrıca**
- **Hız:** son piyasa ve hava verisi saklanır, açılışta ağ beklenmeden anında görünür.
- **Canlı veri:** ekran açıkken piyasalar 30 saniyede, hava durumu 5 dakikada bir yenilenir. Fiyat değişince kutu bir an yeşil ya da kırmızı parlar. Bir uygulamadan dönünce veriler hemen tazelenir; ekran kapalıyken hiçbir şey çekilmez.
- **Temalar:** Bordo (varsayılan), Gece mavisi, Orman yeşili.
- **HOME tuşu:** Google TV'nin kendi ana ekranı kapatılmaz. Küçük bir erişilebilirlik hizmeti ("Salon: HOME tuşu") yalnızca HOME tuşunu dinler ve ekrandaki içeriği okumaz.
- **Ekran koruyucu:** siyah zeminde saat, hava durumu ve piyasa özeti. Ekran yanmasın diye dakikada bir yer değiştirir.
- **Gizlilik:** reklam, hesap, API anahtarı ve takip yok. Ayarlar yalnızca cihazda saklanır.

<details><summary>Gece mavisi tema</summary>

![Gece mavisi tema](docs/ana-ekran-gece.png)
</details>

## Kurulum (Wi‑Fi ile)

Kablo gerekmez. Bilgisayar ve TV aynı Wi‑Fi'da olmalı.

**TV'de bir kez yapılacaklar**
1. **Ayarlar › Sistem › Hakkında › Android TV OS derlemesi**'ne 7 kez bas. "Artık geliştiricisiniz" yazısı çıkar.
2. **Ayarlar › Sistem › Geliştirici seçenekleri** › **USB hata ayıklama**'yı aç.
3. TV'nin IP adresine bak: **Ayarlar › Ağ ve İnternet** › bağlı olduğun Wi‑Fi (ör. `192.168.1.50`).

**Bilgisayarda**
1. [Releases](../../releases/latest) sayfasından **Salon-araclar.zip**'i indir ve bir klasöre aç.
2. Betiği çalıştır:
   - **Windows:** `salon.bat` dosyasına çift tıkla.
   - Klasörde `Salon.apk` varsa betik onu kurar; yoksa son sürümü indirir.
   - **Mac / Linux:** terminalde `./salon.sh` yaz.
3. Betik `adb` aracı yoksa kendisi indirir, sonra TV'nin IP adresini sorar. TV'de "hata ayıklamaya izin verilsin mi?" sorusu çıkınca **Her zaman izin ver**'i seç.
4. Menüden **1) Salon'u kur** seç. Salon kurulur, HOME tuşu Salon'u açar, ekran koruyucu ayarlanır.

```
──── Salon TV araçları ────
  1) Salon'u kur / güncelle
  2) Gereksiz uygulamaları temizle
  3) TV'yi hızlandır
  4) Reklamlı Google TV ana ekranını tamamen kapat
  5) Yapılanları geri al
  6) Salon'u kaldır
```

> Yeni Google TV'lerde bağlantı kurulamazsa betik **Kablosuz hata ayıklama** eşlemesine geçer. TV'de **Geliştirici seçenekleri › Kablosuz hata ayıklama › Cihazı eşleme kodu ile eşle** ekranındaki IP:port ve 6 haneli kodu yazman yeterli.

**Bilgisayarsız kurulum.** TV'de Play Store'dan **Downloader** uygulamasını kur. Adres kısmına `github.com/elnino9000/salon-tv/releases/latest/download/Salon.apk` yaz ve indirilen dosyayı kur. Sonra Salon'da **⚙ Ayarlar › Erişilebilirlik hizmeti**'nden "Salon: HOME tuşu"nu aç. Bu yolla 2–4 arasındaki temizlik ve reklamsız mod seçenekleri kullanılamaz.

**Güncelleme.** Yeni sürüm çıkınca ana ekrandaki ⚙ kutusu **⬆ Güncelle** olur. OK'a basınca Salon kendini indirip kurar. Ayarlar'daki "Salon'u güncelle" satırından elle de denetlenebilir.

İşin bitince güvenlik için TV'de geliştirici seçeneklerindeki hata ayıklamayı kapatabilirsin.

## Reklamlar, gereksiz uygulamalar ve hız

| Menü | Ne yapar | Geri alınır mı |
| --- | --- | --- |
| **2) Gereksiz uygulamaları temizle** | Google ortam modu, öneri servisleri, Play Oyunlar, YouTube Music/Kids, önceden yüklü yayın uygulamaları gibi bilinenleri tek tek sorar. İstersen sonradan yüklediğin uygulamaları da sorar. | Sistem uygulamaları evet (5). Sonradan yüklenenler Play Store'dan yeniden kurulur. |
| **3) TV'yi hızlandır** | Animasyonları 2 kat hızlandırır, önbellekleri temizler, arka plandaki uygulamaları kapatır. | Evet (5) |
| **4) Reklamlı ana ekranı kapat** | Google TV'nin kendi ana ekranını (öneriler, reklamlar) devre dışı bırakır. TV açılınca ve HOME'a basınca yalnızca Salon gelir. | Evet (5) |

Kaldırılan sistem uygulamaları cihazdan silinmez, yalnızca kullanıcıdan kaldırılır. Bu yüzden **5) Yapılanları geri al** hepsini geri getirir. Kayıt, betiğin yanındaki `salon-kaldirilanlar.txt` dosyasında tutulur.

TV'nin içinden de yönetebilirsin: **⚙ Ayarlar › Uygulamaları yönet** bölümünde her uygulamayı ana ekrandan gizleyebilir, TV'den kaldırabilir ya da sistem uygulamasıysa **Devre dışı bırak** ekranını açabilirsin.

## Kumanda

| Tuş | Ne yapar |
| --- | --- |
| OK | Uygulamayı ya da orta karttaki öneriyi açar |
| OK'a basılı tut | Menü: Aç, Taşı, Gizle, Uygulama bilgileri, Kaldır |
| Yukarı / Aşağı | Alt sıra ile orta kart arasında geçer |
| Sol / Sağ (taşırken) | Kutuyu kaydırır. OK ya da Geri ile biter |
| HOME | Salon'a döner ve en başa gider |
| Geri | Ayarlardan ana ekrana döner |

## Veri kaynakları

Hepsi ücretsiz ve anahtarsız.

- **Hava durumu:** [Open-Meteo](https://open-meteo.com/). Şehir, Open-Meteo'nun geocoding servisiyle koordinata çevrilir.
- **Piyasalar:** Yahoo Finance'in herkese açık grafik uç noktası. Resmi değildir ve bir gün bozulabilir. Döviz ve altın neredeyse anlıktır, BIST verisi ~15 dk gecikmelidir.
  - **Gram altın:** `GC=F × USDTRY=X ÷ 31,1035` formülüyle hesaplanır.

## Derleme

JDK 17 ve Android SDK gerekir.

```bash
./gradlew assembleRelease
# çıktı: app/build/outputs/apk/release/app-release.apk

./gradlew :app:recordPaparazziDebug   # ana ekranın ekran görüntüsünü örnek verilerle üretir
```

`main` dalına yapılan her push'ta GitHub Actions APK'yı derler ve **Releases** sayfasına `Salon.apk` olarak koyar.

> İmzalama anahtarı (`app/salon.keystore`) güncellemeler eskisinin üzerine kurulabilsin diye depoda duruyor. Bu, kişisel kullanım için yeterli. Uygulamayı Play Store'a koymak istersen kendi gizli anahtarını kullan.

## Kod haritası

| Dosya | Görevi |
| --- | --- |
| `MainActivity.kt` | Uygulama durumu, veri yenileme, uygulama menüsü |
| `ui/HomeScreen.kt` | Ana ekran: saat ve piyasalar, öneri kartı, hava durumu, uygulama sırası |
| `ui/Theme.kt` | Temalar |
| `data/Suggest.kt` | "Şimdi ne açsam" önerisi |
| `ui/SettingsScreen.kt` | TV'deki ayarlar |
| `ui/Dialogs.kt` | Kumandayla kullanılan menü ve metin girişi |
| `data/Store.kt` | Ayarlar (SharedPreferences) |
| `data/Apps.kt` | Kurulu uygulamaları listeleme, sıralama, açma |
| `data/Weather.kt` | Open-Meteo |
| `data/Markets.kt` | Yahoo Finance, gram altın |
| `data/Updater.kt` | GitHub Releases'tan uygulama içi güncelleme |
| `salon.sh`, `salon.ps1`, `salon.bat` | Wi‑Fi ile kurulum, temizlik, hızlandırma, reklamsız mod |
| `HomeKeyService.kt` | HOME tuşunu yakalayan erişilebilirlik hizmeti |
| `ClockDream.kt` | Ekran koruyucu |

## Lisans

MIT

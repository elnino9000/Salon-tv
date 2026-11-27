# Salon

Google TV ve Android TV için reklamsız, hızlı, kişisel bir ana ekran. HOME'a bastığında Google TV'nin reklamlı önerileri yerine tek bakışta saat, piyasalar, hava durumu ve kendi uygulamaların gelir.

İki görünüm var; TV'de **⚙ Ayarlar › Görünüm**'den ya da telefon sayfasından değiştirilir.

**Sinema** (varsayılan): arkada seçili içeriğin büyük görseli, altta yuvarlak uygulama simgeleri ve "Senin için" satırı.

![Sinema görünümü](docs/sinema.png)

**Fiyort**: solda büyük görsel ve öneriler, sağda saat, hava, piyasalar ve alt alta uygulamalar.

![Fiyort görünümü](docs/fiyort.png)

(Ekran görüntülerindeki uygulama simgeleri örnek çizimdir; TV'de her uygulamanın kendi simgesi görünür.)

## Ekranda ne var

**Sol sütun: saat ve piyasalar**
- Büyük serif saat. Dakika değişince rakam kayarak gelir. Altında selamlama ("İyi akşamlar, Onur") ve tarih.
- Dolar, euro, gram altın ve BIST 100 kutuları. Her kutuda günlük değişim ve gün içi grafik var. En fazla 6 sembol eklenebilir: `THYAO.IS`, `BTC-USD`, `GC=F`…
- BIST seansının açık mı kapalı mı olduğu ve verinin kaç dakikalık olduğu gösterilir. Bağlantı koparsa uyarı çıkar.

**Sol sütun: hava durumu** (piyasaların altında)
- Şu anki sıcaklık, hissedilen sıcaklık, önümüzdeki 12 saat ve sonraki günler.
- Yağış bekleniyorsa "16:00 civarı yağış · %70" uyarısı çıkar. Yağmur ya da kar varken hafif bir animasyon oynar.

**Öneriler: her ~20 dakikada bir değişir**
- **Takip ettiğin kanallar:** son 3 haftanın videoları, en yenisi önde. Kanallar telefon sayfasından eklenir ve çıkarılır.
- **Türkiye'de bugün çok izlenenler:** son 24 saatte yüklenen, en çok izlenen videolar; aynı kanaldan tek video.
- **Kategoriler:** gündem, futbol, finans, dünya, gezi, yemek ve teknoloji. Her birinden güncel, çok izlenen bir video gelir; kategoriler her seferinde karışır.
- **Netflix:** Türkiye Top 10'dan diziler ve filmler.
- **Eskiler gelmez:** takip edilenlerde 21 günden, diğerlerinde 8 günden eski videolar gösterilmez. Kısa videolar (shorts) ve canlı yayın kayıtları elenir.
- **Görseller:** her kartın görseli o videonun kendi küçük resmidir. OK'a basınca video doğrudan YouTube'da açılır.
- **Liste nereden gelir:** YouTube taramasını TV yapmaz. GitHub Actions ~20 dakikada bir `tools/youtube_oneriler.py` ile listeyi hazırlar (API anahtarı yok, YouTube aramasının "bugün yüklenen + çok izlenen" filtresi) ve depodaki `veri` dalına küçük bir JSON olarak koyar. TV yalnızca o dosyayı indirir.

**Alt sıra: uygulamalar**
- Apple TV tarzı geniş yatay kutular: kutunun tamamı uygulamanın kendi TV görseli (logo); çerçeve ve yazı yok. Seçili olan büyür, gölgelenir, adı altında belirir; diğerleri hafif söner. Ayarlar gri zeminde dişli.
- (Ekran görüntüsündeki logolar örnek; TV'de her uygulamanın kendi görseli görünür.)
- OK'a basılı tutunca şu menü açılır: **Aç, Taşı, Gizle, Uygulama bilgileri, Kaldır**.
- Sıralama elle, en çok kullanılana göre ya da A'dan Z'ye yapılabilir.

**Ayrıca**
- **Hız:** son piyasa ve hava verisi saklanır, açılışta ağ beklenmeden anında görünür.
- **Canlı veri:** ekran açıkken piyasalar 30 saniyede, hava durumu 5 dakikada bir yenilenir. Fiyat değişince kutu bir an yeşil ya da kırmızı parlar. Bir uygulamadan dönünce veriler hemen tazelenir; ekran kapalıyken hiçbir şey çekilmez.
- **Temalar:** Koyu (varsayılan), Bordo, Gece mavisi, Orman yeşili.
- **HOME tuşu:** Google TV'nin kendi ana ekranı kapatılmaz. Küçük bir erişilebilirlik hizmeti ("Salon: HOME tuşu") yalnızca HOME tuşunu dinler ve ekrandaki içeriği okumaz.
- **Fotoğraf ekran koruyucusu:** kumandaya 20 dakika dokunulmazsa tam ekran, yüksek çözünürlüklü fotoğraflar: manzaralar, sanat eserleri, tarihten kareler, uzay, hayvanlar, mimari ve Türkiye. Kaynak Wikimedia Commons "Seçkin resimler" arşivi; her hafta binlerce fotoğraflık yeni bir seçki (`tools/ekran_koruyucu.py`). Yumuşak geçiş ve yavaş yakınlaşma, altta eserin adı ve sahibi, köşede saat ve hava. 4K ekranda 3840 px, diğerlerinde 1920 px görsel.
  ![Ekran koruyucu](docs/ekran-koruyucu.png)
  - Salon ana ekranında süre **⚙ Ayarlar › Fotoğraf gösterisi**'nden değişir (10/20/30/60 dk ya da kapalı).
  - Diğer uygulamalarda da açılması için sistem ekran koruyucusu "Salon fotoğrafları" olmalı. Telefon/bilgisayar betiğinde **1** bunu ve 20 dakikalık süreyi otomatik ayarlar.
- **Telefondan yönetim:** TV'deki QR kodu okut; ayarları, uygulamaları ve APK göndermeyi telefondan yap.
- **Gizlilik:** reklam, hesap, API anahtarı ve takip yok. Ayarlar yalnızca cihazda saklanır, telefon paneli yalnızca ev ağında açılır.


## Kurulum: yalnızca telefon ve TV

Bilgisayar gerekmez. Telefon ve TV aynı Wi‑Fi'da olsun.

**1. Salon'u TV'ye indir (bir kez)**
1. TV'de **Play Store**'u aç, **Downloader** uygulamasını (AFTVnews) ara ve kur.
2. Downloader'ı aç. Adres kutusuna şunu yaz:

   ```
   github.com/elnino9000/Salon-tv/releases/latest/download/Salon.apk
   ```

   > Kumandayla yazmak zorsa telefona **Google TV** uygulamasını kur. **Kumanda** düğmesine bas, sonra klavye simgesine dokun ve adresi telefondan yaz.

3. **Go**'ya bas. İnince **Yükle**'yi seç. İlk seferde TV, Downloader için "bilinmeyen uygulama yükleme" izni ister; aç ve geri dön.
4. **Aç**'a bas. Salon açılır ve ekranda bir QR kod belirir.

**2. Telefonla bağla**
1. Telefonun kamerasıyla QR kodu okut. Açılan sayfaya TV'deki 4 haneli **PIN**'i yaz.
2. HOME tuşunun Salon'u açması için sayfadaki **HOME tuşu ve derin temizlik** bölümünü izle (aşağıda da anlatılıyor).

> **Neden ayrı?** HOME tuşunu yakalamak için erişilebilirlik hizmeti gerekir. Google Play Protect, böyle bir hizmet içeren uygulamaların Downloader gibi internet kaynaklarından kurulmasını engeller. Bu yüzden ana uygulama bu hizmeti içermez; hizmet küçük bir eklentide (`SalonHome.apk`) durur ve ADB ile kurulur.

**Telefon sayfasından yapabileceklerin**
- Ad, şehir, piyasa sembolleri ve tema ayarı.
- Uygulamaları ana ekrandan **gizleme**, TV'den **kaldırma** ve sistem uygulamalarını **devre dışı bırakma**. TV'de onay ekranı açılır, kumandayla onaylarsın.
- **TV'ye uygulama gönderme:** telefondaki bir `.apk` dosyasını seç. TV'de kurulum ekranı açılır.

Sayfa yalnızca ev ağından açılır ve her istekte PIN sorulur. Sayfayı tekrar açmak için TV'de **⚙ Ayarlar › Telefondan yönet**'e git.

**Güncelleme.** Yeni sürüm çıkınca ana ekrandaki ⚙ kutusu **⬆ Güncelle** olur. OK'a basman yeterli.

## HOME tuşu, derin temizlik ve tamamen reklamsız mod

HOME tuşu eklentisini kurmak, Google TV'nin kendi sistem uygulamalarını silmek ve reklamlı ana ekranı tamamen kapatmak için **ADB** gerekir. Telefon sayfası bunun için hazır bir komut verir. Menüde **1** Salon'u ve HOME tuşu eklentisini kurar.

**Android telefonla (bilgisayarsız)**
1. TV'de: **Ayarlar › Sistem › Hakkında › Android TV OS derlemesi**'ne 7 kez bas. Sonra **Geliştirici seçenekleri**'nde **USB hata ayıklama**'yı ve varsa **Kablosuz hata ayıklama**'yı aç.
2. Telefona **Termux**'u kur (F-Droid'den ya da Play Store'dan).
3. Termux'ta şunları yaz:

   ```
   pkg install -y android-tools curl
   curl -LO https://raw.githubusercontent.com/elnino9000/Salon-tv/main/salon.sh
   bash salon.sh
   ```

4. TV'nin IP adresini yaz (**Ayarlar › Ağ ve İnternet**) ve TV'de çıkan izni onayla. Menü açılır.

**iPhone ile** bu kısım yapılamaz. Sistem uygulamalarını **⚙ Ayarlar › Uygulamaları yönet › Devre dışı bırak** ile kapatabilirsin.

**Bilgisayarın varsa:** [Releases](../../releases/latest)'ten **Salon-araclar.zip**'i indir. Windows'ta `salon.bat`'a çift tıkla, Mac ya da Linux'ta `./salon.sh` çalıştır.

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
| `ui/CinemaHome.kt`, `ui/FjordHome.kt` | İki görünüm: Sinema ve Fiyort |
| `data/Media.kt` | YouTube kanal akışı, keşif listesi, Netflix Top 10 |
| `ui/Mix.kt` | Önerilerin 20 dakikalık karışımı |
| `tools/youtube_oneriler.py`, `.github/workflows/oneriler.yml` | Türkiye gündemi ve kategoriler (her ~20 dk, `veri` dalı) |
| `data/Updater.kt` | GitHub Releases'tan uygulama içi güncelleme |
| `phone/PhonePanel.kt`, `assets/panel.html` | Telefondan yönetim paneli (ev ağında, PIN'li) |
| `salon.sh`, `salon.ps1`, `salon.bat` | Wi‑Fi ile kurulum, temizlik, hızlandırma, reklamsız mod |
| `homekey/…/HomeKeyService.kt` | HOME tuşunu yakalayan erişilebilirlik hizmeti (ayrı eklenti, `SalonHome.apk`) |
| `ClockDream.kt` | Ekran koruyucu |

## Lisans

MIT

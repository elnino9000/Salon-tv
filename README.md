# Salon

Google TV ve Android TV için reklamsız, hızlı, kişisel bir ana ekran. HOME'a bastığında Google TV'nin reklamlı önerileri yerine tek bakışta saat, piyasalar, hava durumu ve kendi uygulamaların gelir.

![Salon ana ekranı](docs/ana-ekran.png)

Tasarımı [Loca](https://github.com/ayhankorkmaz/loca)'dan esinlenmiştir. Hobi projesidir ve olduğu gibi paylaşılır (MIT). Google ya da uygulama sağlayıcılarıyla bağı yoktur.

## Ekranda ne var

**Sol sütun: saat ve piyasalar**
- Büyük serif saat. Dakika değişince rakam kayarak gelir. Altında selamlama ve tarih.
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
- **Yenileme sıklığı:** ekran açıkken piyasalar dakikada bir, hava durumu 10 dakikada bir yenilenir. Bir uygulamadan dönünce de hemen tazelenir. Ekran kapalıyken hiçbir şey çekilmez.
- **Temalar:** Bordo (varsayılan), Gece mavisi, Orman yeşili.
- **HOME tuşu:** Google TV'nin kendi ana ekranı kapatılmaz. Küçük bir erişilebilirlik hizmeti ("Salon: HOME tuşu") yalnızca HOME tuşunu dinler ve ekrandaki içeriği okumaz.
- **Ekran koruyucu:** siyah zeminde saat, hava durumu ve piyasa özeti. Ekran yanmasın diye dakikada bir yer değiştirir.
- **Gizlilik:** reklam, hesap, API anahtarı ve takip yok. Ayarlar yalnızca cihazda saklanır.

<details><summary>Gece mavisi tema</summary>

![Gece mavisi tema](docs/ana-ekran-gece.png)
</details>

## Kurulum

Bilgisayarda [Android platform-tools](https://developer.android.com/tools/releases/platform-tools) (`adb`) kurulu olmalı.

1. TV'de geliştirici seçeneklerini aç: **Ayarlar › Sistem › Hakkında › Android TV OS derlemesi**'ne 7 kez bas.
2. **Ayarlar › Sistem › Geliştirici seçenekleri**'nden **USB hata ayıklama**'yı (ve varsa **Kablosuz hata ayıklama**'yı) aç.
3. TV'nin IP adresini öğren: **Ayarlar › Ağ ve İnternet**.
4. Bilgisayarda şunu çalıştır:

   ```bash
   ./install.sh 192.168.1.50
   ```

   TV'de çıkan "USB hata ayıklamaya izin verilsin mi?" sorusunu onayla. Betik son sürümü indirir, kurar, HOME tuşu hizmetini açar ve ekran koruyucuyu ayarlar.

5. İşin bitince istersen hata ayıklamayı tekrar kapat.

Kaldırmak için `./uninstall.sh 192.168.1.50` komutunu çalıştır. HOME tuşu yine Google TV ana ekranını açar.

> ADB olmadan da kurabilirsin: APK'yı "Downloader" gibi bir uygulamayla yükle. Sonra Salon'da **⚙ Salon ayarları › Erişilebilirlik hizmeti**'nden "Salon: HOME tuşu" hizmetini elle aç.

## Kumanda

| Tuş | Ne yapar |
| --- | --- |
| OK | Uygulamayı ya da orta karttaki öneriyi açar |
| OK'a basılı tut | Menü: Aç, Taşı, Gizle, Bilgi, Kaldır |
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
| `HomeKeyService.kt` | HOME tuşunu yakalayan erişilebilirlik hizmeti |
| `ClockDream.kt` | Ekran koruyucu |

## Lisans

MIT

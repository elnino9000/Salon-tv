# Salon

Google TV ve Android TV için kişisel ana ekran. HOME'a bastığında tek ekranda saati, hava durumunu, piyasaları ve kendi sıraladığın uygulamaları gösterir.

![Salon ana ekranı](docs/ana-ekran.png)

Hobi projesi. Olduğu gibi paylaşılıyor (MIT). Google ya da uygulama sağlayıcılarıyla bağı yok.

## Özellikler

- **Saat ve selamlama:** büyük saat, tarih, saate göre "Günaydın / İyi akşamlar" ve istersen adın.
- **Hava durumu:** şu anki durum, hissedilen sıcaklık, rüzgâr ve 3 günlük tahmin. Yağmur ihtimali %30'u geçerse gösterilir.
- **Piyasalar:** en fazla 8 sembol için fiyat, günlük değişim ve gün içi çizgi grafik. BIST 100, dolar, euro, gram altın, Bitcoin ve Yahoo Finance'teki her sembol (ör. `THYAO.IS`).
- **Uygulamalar:** TV afişleriyle bir ızgara. Kumandada OK'a basılı tutunca şu menü açılır: **Aç, Taşı, Gizle, Uygulama bilgileri, Kaldır**.
  - *Taşı:* kutuyu yön tuşlarıyla istediğin yere götür, OK ile bitir.
  - Sıralama üç türlü olabilir: elle, en çok kullanılan ya da A'dan Z'ye.
- **HOME tuşu:** Google TV'nin kendi ana ekranı kapatılmaz. Küçük bir erişilebilirlik hizmeti ("Salon: HOME tuşu") yalnızca HOME tuşunu dinler ve Salon'u açar. Ekrandaki içeriği okumaz.
- **Ekran koruyucu:** siyah zeminde saat, tarih ve hava durumu. Ekran yanmasın diye dakikada bir yer değiştirir.
- **Ayarlar TV'de:** ad, şehir, semboller, kartları açıp kapatma, 12/24 saat, sıralama, gizli uygulamalar.
- **Gizlilik:** hesap, API anahtarı ve takip yok. Ayarlar yalnızca cihazda saklanır.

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
| OK | Uygulamayı açar |
| OK'a basılı tut | Menü: Aç, Taşı, Gizle, Bilgi, Kaldır |
| Yön tuşları (taşırken) | Kutuyu kaydırır. OK ya da Geri ile biter |
| HOME | Salon'a döner ve en başa gider |
| Geri | Ayarlardan ana ekrana döner |

## Veri kaynakları

Hepsi ücretsiz ve anahtarsız.

- **Hava durumu:** [Open-Meteo](https://open-meteo.com/). Şehir, Open-Meteo'nun geocoding servisiyle koordinata çevrilir.
- **Piyasalar:** Yahoo Finance'in herkese açık grafik uç noktası. Resmi değildir, ~15 dk gecikmeli olabilir ve bir gün bozulabilir.
  - **Gram altın:** `GC=F × USDTRY=X ÷ 31,1035` formülüyle hesaplanır.

## Derleme

JDK 17 ve Android SDK gerekir.

```bash
./gradlew assembleRelease
# çıktı: app/build/outputs/apk/release/app-release.apk
```

`main` dalına yapılan her push'ta GitHub Actions APK'yı derler ve **Releases** sayfasına `Salon.apk` olarak koyar.

> İmzalama anahtarı (`app/salon.keystore`) güncellemeler eskisinin üzerine kurulabilsin diye depoda duruyor. Bu, kişisel kullanım için yeterli. Uygulamayı Play Store'a koymak istersen kendi gizli anahtarını kullan.

## Kod haritası

| Dosya | Görevi |
| --- | --- |
| `MainActivity.kt` | Uygulama durumu, veri yenileme, uygulama menüsü |
| `ui/HomeScreen.kt` | Ana ekran: saat, hava durumu, piyasalar, uygulama ızgarası |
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

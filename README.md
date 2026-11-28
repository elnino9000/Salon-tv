# Piyasa

Google TV için küçük, hızlı, reklamsız bir bilgi ekranı ve ekran koruyucu. Ana ekranın yerine geçmez; Google TV'nin uygulama satırında durur.

![Piyasa](docs/ekran.png)

Hobi projesi; olduğu gibi paylaşılır (MIT). Google, Netflix ya da Wikimedia ile bağı yoktur.

## Ekranda ne var

- **Saat ve tarih**, "İyi akşamlar, Onur" selamı.
- **Hava durumu:** şimdi ve 4 günlük (Open-Meteo, 10 dakikada bir).
- **Piyasalar:** dolar, euro, gram altın, BIST 100 ve günlük değişim (Yahoo Finance, 30 saniyede bir; BIST ~15 dk gecikmeli).
- **Netflix Top 10:** Türkiye ve dünya, dizi ve film. Üstüne gelinen yapımın türü, sezonu, yılı ve kısa açıklaması alttaki kutuda görünür. IMDb puanı satırda yazar. OK'a basınca yapım Netflix'te açılır.

Görsel ve animasyon yok: kumandayla gezinirken yalnızca seçili satırın rengi değişir.

## Ekran koruyucu: Tarihten kareler

Wikimedia Commons'un **seçkin tarihî fotoğraflarından** yüzlerce kare: savaşlar, önemli olaylar, insanlar, şehirler. Haritalar, tablolar ve belgeler alınmaz. Dik fotoğraflar kırpılmadan, bütün olarak gösterilir. Seçki her hafta yenilenir.

- Uygulamada **Fotoğraf gösterisi**'ne basınca hemen açılır. Uygulama açıkken 20 dakika dokunulmazsa da açılır.
- TV'nin **kendi ekran koruyucusu** yapmak için (Google TV menüden izin vermez) telefonda Termux'ta bir kez:

  ```
  pkg install -y android-tools curl && curl -fsSLO https://raw.githubusercontent.com/elnino9000/Salon-tv/main/kur.sh && bash kur.sh
  ```

  Menüden **1**'i seç. **2** Google'ın ortam moduna geri döndürür.

## Kurulum

TV'de **Downloader** ile şu adresi aç ve **Yükle**'ye bas:

```
github.com/elnino9000/Salon-tv/releases/latest/download/Piyasa.apk
```

Güncellemeler: Ayarlar › Güncelleme.

## Veriler nereden gelir

API anahtarı yok; TV yalnızca küçük JSON dosyalarını indirir.

| Veri | Kaynak | Yenilenme |
| --- | --- | --- |
| Netflix | `tools/netflix_top10.py` (Tudum Top 10, netflix.com/tr yapım sayfaları, IMDb açık veri) → `veri/netflix-tr.json` | her gün |
| Ekran koruyucu | `tools/ekran_koruyucu.py` (Wikimedia Commons seçkin tarihî fotoğraflar) → `veri/ekran-koruyucu.json` | haftalık |
| Piyasalar | Yahoo Finance | 30 sn |
| Hava durumu | Open-Meteo | 10 dk |

## Derleme

JDK 17 ve Android SDK gerekir.

```bash
./gradlew assembleRelease              # app/build/outputs/apk/release/app-release.apk
./gradlew :app:recordPaparazziDebug    # ekran görüntüsü
```

`main` dalına yapılan her push'ta GitHub Actions APK'yı derler ve **Releases** sayfasına koyar.

> İmzalama anahtarı (`app/salon.keystore`), güncellemeler eskisinin üzerine kurulabilsin diye depoda duruyor. Kişisel kullanım için yeterli.

## Kod haritası

| Dosya | Görevi |
| --- | --- |
| `MainActivity.kt`, `Model.kt` | Ekran, veriler ve yenilenme zamanları |
| `ui/Screen.kt`, `ui/Settings.kt` | Ana ekran ve ayarlar |
| `data/` | Piyasa, hava, Netflix, ayarlar, güncelleme |
| `photo/` | Ekran koruyucu |
| `kur.sh` | Ekran koruyucuyu TV'nin sistem ekran koruyucusu yapar (ADB) |

## Lisans

MIT

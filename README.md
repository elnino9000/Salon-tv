# Tarihten kareler

Google TV ve Android TV için ekran koruyucu: dünya tarihinden binlerce fotoğraf, ekran çözünürlüğünde (4K TV'de 3840 px).

Uygulama satırında görünmez, reklam yok. Hobi projesi; olduğu gibi paylaşılır (MIT). Google ya da Wikimedia ile bağı yoktur.

## Fotoğraflar

Wikimedia Commons'tan, `tools/ekran_koruyucu.py` ile her hafta yeniden seçilir (`veri/ekran-koruyucu.json`):

- Topluluğun seçtiği **seçkin tarihî resimlerin** hepsi.
- Büyük tarihî arşivlerden rastgele, yatay ve yüksek çözünürlüklü kareler:
  - I. ve II. Dünya Savaşı, Gelibolu, Kurtuluş Savaşı, Atatürk, eski İstanbul (Abdullah Frères, Sébah & Joaillier)
  - Prokudin-Gorski'nin 1905–1915 renkli fotoğrafları, Apollo, Titanik, Wright kardeşler
  - Dorothea Lange, Lewis Hine, Mathew Brady, Ansel Adams, Frank Hurley ve diğerleri

Haritalar, tablolar, belgeler ve ağır sahneler (ceset, katliam) alınmaz. Ekrandan çok daha dik ya da kare fotoğraflar kırpılmadan gösterilir. Her kare 40 saniye durur; son 40 kare tekrar etmez. Köşede saat ve hava durumu yazar.

## Kurulum (telefon, Termux)

Google TV, dışarıdan kurulan ekran koruyucuların menüden seçilmesine izin vermez. Kurulum ve ayar bir kez, Wi‑Fi üzerinden ADB ile yapılır:

1. TV'de: Ayarlar › Sistem › Hakkında › "Android TV OS derlemesi"ne 7 kez bas. Sonra Geliştirici seçenekleri › **USB hata ayıklama**'yı aç.
2. Telefonda Termux'ta:

   ```
   pkg install -y android-tools curl && curl -fsSLO https://raw.githubusercontent.com/elnino9000/Salon-tv/main/kur.sh && bash kur.sh
   ```

3. Menüden **1**'i seç. **2** her şeyi kaldırır ve Google'ın ortam modunu geri getirir.

## Derleme

```bash
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release.apk
```

`main` dalına yapılan her push'ta GitHub Actions APK'yı derler ve **Releases** sayfasına `TarihtenKareler.apk` olarak koyar.

## Lisans

MIT. Fotoğrafların lisansları ekranda ve Wikimedia Commons'taki sayfalarında yazar (çoğu kamu malı).

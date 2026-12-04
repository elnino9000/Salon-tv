# Sinemadan kareler

Google TV ve Android TV için ekran koruyucu: eski sinemadan binlerce film afişi ve unutulmaz kare, ekran çözünürlüğünde (4K TV'de 3840 px).

Uygulama satırında görünmez, reklam yok. Hobi projesi; olduğu gibi paylaşılır (MIT). Google ya da Wikimedia ile bağı yoktur.

## Görseller

Wikimedia Commons'tan, `tools/ekran_koruyucu.py` ile haftada iki kez (pazartesi ve perşembe) yeniden seçilir (`veri/ekran-koruyucu.json`). Commons yalnızca özgür ya da telif süresi dolmuş görselleri barındırır:

- **Film afişleri ve lobi kartları:** 1910–1977 arası Amerikan afişleri, Yeşilçam, İtalyan, Fransız, Alman, Polonya, Sovyet ve Japon afişleri
- **Film kareleri:** sessiz film kareleri, tanıtım fotoğrafları, kamu malı fragmanlardan alınmış kareler (Casablanca, Rüzgâr Gibi Geçti, Oz Büyücüsü…), Chaplin, Buster Keaton, Harold Lloyd, Laurel ve Hardy, Metropolis, Nosferatu

Çıplaklık ve ağır sahneler alınmaz. Dik afişler kırpılmadan, arkada kendi bulanık görüntüsüyle gösterilir. Her kare 40 saniye durur; bütün liste bitmeden hiçbiri tekrar etmez. Köşede saat ve hava durumu yazar.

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

`main` dalına yapılan her push'ta GitHub Actions APK'yı derler ve **Releases** sayfasına `SinemadanKareler.apk` olarak koyar.

## Lisans

MIT. Fotoğrafların lisansları ekranda ve Wikimedia Commons'taki sayfalarında yazar (çoğu kamu malı).

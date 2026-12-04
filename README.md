# Sinemadan kareler

Google TV ve Android TV için ekran koruyucu: kült ve unutulmaz filmlerin afişleri ve sahneleri, yüksek çözünürlükte (4K'ya kadar).

Uygulama satırında görünmez, reklam yok. Kişisel hobi projesi; olduğu gibi paylaşılır (MIT). Google ya da TMDB ile bağı yoktur.

![TMDB](https://www.themoviedb.org/assets/2/v4/logos/v2/blue_short-8e7b30f73a4020692ccca9c88bafe5dcb6f8a62a4c6bc55cd9ba82bb2cd95f6c.svg)

## Görseller

Görseller ve film bilgileri **TMDB**'den (The Movie Database) gelir. *This product uses the TMDB API but is not endorsed or certified by TMDB.*

`tools/ekran_koruyucu.py` haftada iki kez (pazartesi ve perşembe) yeni bir seçki yapar (`veri/ekran-koruyucu.json`):

- **Film listesi elle seçilmiştir:** `veri/filmler.txt` — Yeşilçam ve yerli klasikler (Sevmek Zamanı, Hababam Sınıfı, Selvi Boylum Al Yazmalım, Dönüş, Eşkıya…) ve dünya sinemasının kült filmleri (Casablanca, Rear Window, The Godfather, A Streetcar Named Desire…). Film eklemek ya da çıkarmak için bu dosyayı düzenle.
- **Her film için:** TMDB'de en beğenilen 10 sahneden 5'i (yazısız, en az 1920 px; her seçkide başka 5'i) ve en fazla 2 afiş (önce Türkçe afiş); sahneler ve afişler karışık gösterilir
- **Bilgi notu:** filmin Türkçe ve özgün adı, sloganı, yılı, yönetmeni ve iki başrol oyuncusu
- Ekranda filmin Türkçe adı, yılı ve "TMDB" yazar

Dik afişler kırpılmadan, arkada kendi bulanık görüntüsüyle gösterilir. Her kare 40 saniye durur; bütün liste bitmeden hiçbiri tekrar etmez. Köşede saat ve hava durumu yazar.

Kendi kopyan için TMDB'den ücretsiz API anahtarı alıp depoya `TMDB_ANAHTAR` adlı Actions sırrı olarak ekle.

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

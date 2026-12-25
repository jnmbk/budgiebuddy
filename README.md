# BudgieBuddy — Muhabbet Kuşum 🦜

Android telefonunuzun ana ekranında yaşayan, gerçekçi görünümlü, gerçekçi sesli ve doğal muhabbet kuşu (*Melopsittacus undulatus*) beden dili hareketlerine sahip Kotlin + Jetpack Compose uygulaması.

## Özellikler

- **3 Ana Ekran Modu:**
  - **Yüzen Kuş (Overlay):** Ana ekranda tünek üzerinde durur; dokununca öter, parmakla okşayınca kendini sevdirir, basılı tutup sürükleyerek taşınabilir, çift dokununca hızlı yem/su menüsü açılır.
  - **Canlı Duvar Kağıdı (Live Wallpaper):** Günün saatine göre (sabah, öğlen, akşam, yıldızlı gece) değişen doğal dal üzerinde yaşar ve dokunmaya/okşamaya tepki verir.
  - **Ana Ekran Widget'ı:** Güncel durumu gösterir ve tek dokunuşla **Öt / Sev / Yem / Su** sunar.
- **Sade "Tipini Seç" Ekranı:**
  - **Hazır Türler:** 22 gerçek muhabbet kuşu renk mutasyonu (*Klasik Yeşil, Gök Mavisi, Kobalt, Mor, Leylak, Gökkuşağı/Rainbow, Sarı Yüzlü, Opalin, Spangle/Pullu, Tarçın, Gri Kanat, Parçalı, Lutino, Albino, Kremio* vb.).
  - **Kendi Rengini Seç:** Kafa, Üst Gövde/Sırt, Alt Gövde/Karın, Kanatlar (+ 7 kanat deseni) ve Kuyruk için bağımsız renk seçimi + Gaga üstü (cere) ve göz tipi.
- **15 Doğal Muhabbet Kuşu Hareketi:** Kafa sallama & göz bebeği küçülüp büyümesi (*eye pinning*), yanak kabartıp sevdirme, kanat-bacak germe, tüy kabartıp silkelenme & kuyruk sallama, tüy bakımı (*preening*), tek ayak üstünde dinlenme, kanat çırpma, esneme, gaga gıcırdatma, yem yeme, su içme, gündüz rastgele şekerleme ve gece başını kanadının/sırtının tüylerine gömerek uyuma.
- **14 Parçalık Biyoakustik Ses Bankası:** 44.1 kHz gerçekçi temas ötüşleri, mutlu şakıma, sevdirme mırıldanması, gaga gıcırdatma, yem kırma, su içme ve kanat çırpma sesleri.

## Derleme

```bash
gradle testDebugUnitTest assembleDebug
```

Derlenen APK dosyası `app/build/outputs/apk/debug/app-debug.apk` yolunda oluşur.

## Otomatik Yayınlama (Release Please)

Bu repo **Release Please** + **GitHub Actions** ile otomatik sürümleme ve APK derleme yapacak şekilde yapılandırılmıştır:
- `fix: ...` commit'i → yama sürümü (`1.0.1`)
- `feat: ...` commit'i → yeni özellik sürümü (`1.1.0`)
- `feat!: ...` commit'i → ana sürüm (`2.0.0`)

`main` dalına Conventional Commit formatında değişiklik gönderildiğinde Release Please otomatik olarak bir **Release PR** açar (`CHANGELOG.md` ve `app/build.gradle.kts` sürümünü günceller). Bu PR birleştirildiğinde GitHub Actions yeni sürümü oluşturur, APK'yı derler ve `budgiebuddy-vX.Y.Z.apk` dosyasını otomatik olarak Release'e ekler.

## Lisans

Bu proje [MIT Lisansı](LICENSE) altında lisanslanmıştır.



# ChessAI Overlay

Chess.com Android uygulaması üstünde çalışan overlay. Ekranı okur, Stockfish ile analiz eder, en iyi hamleyi yeşil ok olarak gösterir.

---

## Kurulum

### 1. Stockfish Binary

APK'ya dahil edilmesi gereken Stockfish ARM binary'sini indir:

```
https://github.com/official-stockfish/Stockfish/releases
```

İndir: `stockfish-android-armv8` (arm64-v8a için)

Dosyayı şuraya koy:
```
app/src/main/assets/stockfish
```

### 2. Build

Android Studio ile aç → Build → Build APK  
veya terminal:
```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

### 3. İzinler

İlk açılışta iki izin istenir:
- **Diğer uygulamaların üzerinde göster** → Ayarlar'dan aç
- **Ekran kaydı** → "Şimdi Başlat" de

---

## Kullanım

1. Chess.com'u aç, oyuna gir
2. ChessAI overlay'inde **▶** butonuna bas
3. Yeşil ok en iyi hamleyi gösterir
4. **■** ile durdur

### Ayarlar (⚙)

| Ayar | Açıklama |
|------|----------|
| Derinlik | Stockfish arama derinliği (1-30). Yüksek = daha iyi ama yavaş |
| Düşünme Süresi | ms cinsinden. "Süre kullan" seçiliyse depth yerine bu kullanılır |
| ELO Sınırı | Aktifse Stockfish belirtilen ELO seviyesinde oynar (500-3200) |
| Tarama Hızı | Ekranın kaç ms'de bir okunacağı |

---

## Notlar

- Chess.com'un board renkleri değişirse `BoardParser.java` içindeki `LIGHT_SQ` / `DARK_SQ` sabitlerini güncelle
- Taş tipi tespiti şu an heuristic (konum bazlı); tam doğruluk için CNN gerekir
- Android 8+ (API 26+) gerekli

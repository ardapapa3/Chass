# ChessAI Overlay

Chess.com Android uygulaması üstünde çalışan overlay. Ekranı okur, Stockfish ile analiz eder, en iyi hamleyi yeşil ok olarak gösterir.

---

## Kurulum

### 1. Stockfish Binary

CI otomatik indirir. Elle derlemek istersen `stockfish-android-armv8` dosyasını şuraya koy:

```
app/src/full/jniLibs/arm64-v8a/libstockfish.so
```

### 2. Build

```bash
gradle assembleFullDebug   # Stockfish dahil
gradle assembleLiteDebug   # motor yok (kurulum testi)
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

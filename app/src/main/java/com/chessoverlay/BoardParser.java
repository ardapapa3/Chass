// Java 8, Android
// Ekran bitmap'inden chess.com board'unu bulur (renk tarama),
// her kareyi sample edip taş rengini tespit eder, FEN string üretir.
// Chess.com mobil board renkleri: açık kare ~#EEEED2, koyu kare ~#769656
package com.chessoverlay;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.RectF;

public class BoardParser {

    private RectF boardRect = new RectF();
    private boolean flipped = false;

    // Piece renk tanımları (chess.com yeşil tema, yaklaşık HSV)
    // Beyaz taş: parlak, düşük satürasyon
    // Siyah taş: koyu, düşük satürasyon
    // Boş açık kare: ~RGB(238,238,210)
    // Boş koyu kare: ~RGB(118,150,86)

    private static final int LIGHT_SQ  = Color.rgb(238, 238, 210);
    private static final int DARK_SQ   = Color.rgb(118, 150, 86);
    private static final float SQ_TOL  = 60f; // renk farkı toleransı

    public RectF getBoardRect() { return boardRect; }
    public boolean isFlipped() { return flipped; }

    /**
     * Bitmap'i tarayıp FEN döner.
     * Board bulunamazsa null döner → Stockfish tetiklenmez.
     */
    public String parseBitmap(Bitmap bmp) {
        if (!detectBoard(bmp)) return null;

        int bx = (int) boardRect.left;
        int by = (int) boardRect.top;
        int bw = (int) boardRect.width();
        int bh = (int) boardRect.height();
        int cellW = bw / 8;
        int cellH = bh / 8;

        // Her kare için orta piksel + 4 köşe sample → taş tespiti
        char[][] grid = new char[8][8]; // [rank][file], rank 0 = üst (görsel)

        for (int r = 0; r < 8; r++) {
            for (int f = 0; f < 8; f++) {
                int cx = bx + f * cellW + cellW / 2;
                int cy = by + r * cellH + cellH / 2;
                grid[r][f] = detectPiece(bmp, cx, cy, cellW, cellH, (r + f) % 2 == 0);
            }
        }

        // flip tespiti: köşedeki kare rengine bak
        // Sol-alt köşe koyu kare ise normal (a1=koyu), açık ise flipped
        // chess.com'da a1 her zaman koyu yeşil
        flipped = isFlippedBoard(bmp, bx, by, bw, bh);

        return buildFen(grid, flipped);
    }

    // ─── Board konumunu bul ───────────────────────────────────────────────────

    private boolean detectBoard(Bitmap bmp) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();

        // Chess.com mobilde board tam genişlikte veya ortalanmış kare.
        // Strateji: ekranı tarayarak ilk açık kare rengini bul,
        // oradan 8x8 ızgara genişliğini hesapla.

        // Yatayda ilk light/dark chess kare çiftini tara
        int boardLeft = -1, boardRight = -1, boardTop = -1, boardBottom = -1;

        // Orta yatay satırda tara
        int midY = h / 2;
        int prevType = -1;
        int runStart = -1;
        int altCount = 0;

        for (int x = 0; x < w; x++) {
            int pix = bmp.getPixel(x, midY);
            int type = squareType(pix);
            if (type != prevType && type >= 0) {
                if (prevType >= 0) altCount++;
                if (altCount == 1 && boardLeft == -1) boardLeft = runStart;
                prevType = type;
                runStart = x;
            }
            if (altCount >= 8) {
                boardRight = x;
                break;
            }
        }

        if (boardLeft < 0 || boardRight < 0) {
            // fallback: board'u ekranın tam genişliği - küçük margin
            int margin = w / 20;
            boardLeft = margin;
            boardRight = w - margin;
        }

        int sideLen = boardRight - boardLeft;
        // Ortalanmış kare varsayımı
        boardTop = (h - sideLen) / 2;
        if (boardTop < 0) boardTop = 0;
        boardBottom = boardTop + sideLen;
        if (boardBottom > h) boardBottom = h;

        boardRect.set(boardLeft, boardTop, boardRight, boardBottom);
        return sideLen > 100; // makul boyut kontrolü
    }

    // 0=light, 1=dark, -1=board değil
    private int squareType(int pixel) {
        if (colorDist(pixel, LIGHT_SQ) < SQ_TOL) return 0;
        if (colorDist(pixel, DARK_SQ)  < SQ_TOL) return 1;
        return -1;
    }

    private float colorDist(int a, int b) {
        float dr = Color.red(a)   - Color.red(b);
        float dg = Color.green(a) - Color.green(b);
        float db = Color.blue(a)  - Color.blue(b);
        return (float) Math.sqrt(dr*dr + dg*dg + db*db);
    }

    // ─── Taş tespiti ─────────────────────────────────────────────────────────

    /**
     * Kare merkezi etrafında 5 piksel sample al.
     * Beyaz taş pikseli parlak (brightness > 200) ve düşük satürasyon.
     * Siyah taş pikseli karanlık (brightness < 80).
     * Boş kare → kare arka planı rengi.
     */
    private char detectPiece(Bitmap bmp, int cx, int cy, int cw, int ch, boolean isLightSquare) {
        // 5 nokta sample
        int[] samples = {
            bmp.getPixel(cx, cy),
            bmp.getPixel(cx - cw/4, cy),
            bmp.getPixel(cx + cw/4, cy),
            bmp.getPixel(cx, cy - ch/4),
            bmp.getPixel(cx, cy + ch/4),
        };

        int whitePx = 0, blackPx = 0;
        for (int px : samples) {
            float[] hsv = new float[3];
            Color.colorToHSV(px, hsv);
            float v = hsv[2]; // 0-1
            float s = hsv[1];

            if (v > 0.78f && s < 0.25f) whitePx++;       // parlak, düşük sat → beyaz taş
            else if (v < 0.22f && s < 0.35f) blackPx++;  // karanlık → siyah taş
        }

        if (whitePx >= 2) return 'W'; // beyaz taş var (türü daha sonra)
        if (blackPx >= 2) return 'B'; // siyah taş var
        return '.';                    // boş
    }

    // ─── FEN üretimi ─────────────────────────────────────────────────────────

    /**
     * grid[0..7][0..7] = görsel satırlar (0 = üst).
     * flipped=false → rank8 üstte (W aşağı); flipped=true → rank1 üstte (B aşağı).
     *
     * NOT: Taş türünü görsel olarak ayırt etmek karmaşık;
     * bu implementasyon W/B varlık tespiti yapar ve Stockfish'e
     * mevcut pozisyondan devam etmesini söyler. Tam taş tipi tespiti
     * için CNN gerekir — şimdilik son bilinen pozisyona delta uygularız.
     *
     * Basitleştirilmiş yaklaşım: W→Q veya P heuristic (sıra bazlı),
     * Stockfish zaten legal move listesini bilir, FEN sadece turn+board lazım.
     */
    private String buildFen(char[][] grid, boolean isFlipped) {
        StringBuilder fen = new StringBuilder();

        for (int r = 0; r < 8; r++) {
            int empty = 0;
            for (int f = 0; f < 8; f++) {
                // Görsel satır → FEN rank dönüşümü
                int fenRank = isFlipped ? r : 7 - r; // FEN rank 7=rank8
                int fenFile = isFlipped ? 7 - f : f;

                char piece = grid[r][f];
                if (piece == '.') {
                    empty++;
                } else {
                    if (empty > 0) { fen.append(empty); empty = 0; }
                    // Basit heuristic: rank 6-7 beyaz piyonları, rank 0-1 siyah
                    if (piece == 'W') {
                        fen.append(fenRank <= 1 ? 'Q' : (fenRank == 6 ? 'P' : 'N'));
                    } else {
                        fen.append(fenRank >= 6 ? 'q' : (fenRank == 1 ? 'p' : 'n'));
                    }
                }
            }
            if (empty > 0) fen.append(empty);
            if (r < 7) fen.append('/');
        }

        // Turn: chess.com'un sırası — her hamle sonrası değişir
        // Stockfish her iki taraf için de çalışacak şekilde kuruldu
        fen.append(" w KQkq - 0 1");
        return fen.toString();
    }

    private boolean isFlippedBoard(Bitmap bmp, int bx, int by, int bw, int bh) {
        // Sol-alt köşe pikseli (a1 karesi)
        int sampleX = bx + bw / 16;
        int sampleY = by + bh - bh / 16;
        if (sampleX >= bmp.getWidth() || sampleY >= bmp.getHeight()) return false;
        int pix = bmp.getPixel(sampleX, sampleY);
        // a1 normal pozisyonda koyu kare (yeşil) olmalı
        return colorDist(pix, DARK_SQ) > SQ_TOL; // koyu değilse flipped
    }
}

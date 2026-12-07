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

    private static final int LIGHT_SQ  = Color.rgb(238, 238, 210);
    private static final int DARK_SQ   = Color.rgb(118, 150, 86);
    private static final float SQ_TOL  = 60f;

    public RectF getBoardRect() { return boardRect; }
    public boolean isFlipped() { return flipped; }

    public String parseBitmap(Bitmap bmp) {
        if (!detectBoard(bmp)) return null;
        int bx = (int) boardRect.left;
        int by = (int) boardRect.top;
        int bw = (int) boardRect.width();
        int bh = (int) boardRect.height();
        int cellW = bw / 8;
        int cellH = bh / 8;
        char[][] grid = new char[8][8];
        for (int r = 0; r < 8; r++) {
            for (int f = 0; f < 8; f++) {
                int cx = bx + f * cellW + cellW / 2;
                int cy = by + r * cellH + cellH / 2;
                grid[r][f] = detectPiece(bmp, cx, cy, cellW, cellH, (r + f) % 2 == 0);
            }
        }
        flipped = isFlippedBoard(bmp, bx, by, bw, bh);
        return buildFen(grid, flipped);
    }

    private boolean detectBoard(Bitmap bmp) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();

        // Yatay tarama — board sol/sağ sınırını bul
        int[] scanRows = { h / 2, h * 2 / 5, h * 3 / 5, h / 3, h * 2 / 3 };
        int bestLeft = -1, bestRight = -1, bestCount = 0;
        for (int midY : scanRows) {
            int prevType = -1, runStart = -1, altCount = 0, candidateLeft = -1;
            for (int x = 0; x < w; x++) {
                int type = squareType(bmp.getPixel(x, midY));
                if (type >= 0) {
                    if (type != prevType) {
                        if (prevType >= 0) altCount++;
                        if (candidateLeft == -1) candidateLeft = runStart >= 0 ? runStart : x;
                        prevType = type; runStart = x;
                    }
                } else {
                    if (altCount > bestCount && altCount >= 7) {
                        bestCount = altCount; bestLeft = candidateLeft; bestRight = x;
                    }
                    prevType = -1; runStart = -1; altCount = 0; candidateLeft = -1;
                }
            }
            if (altCount > bestCount && altCount >= 7) {
                bestCount = altCount; bestLeft = candidateLeft; bestRight = w;
            }
            if (bestCount >= 7) break;
        }

        int boardLeft, boardRight;
        if (bestLeft >= 0 && bestRight > bestLeft) {
            boardLeft = bestLeft; boardRight = bestRight;
        } else {
            int margin = w / 20; boardLeft = margin; boardRight = w - margin;
        }

        int sideLen = boardRight - boardLeft;

        // Dikey tarama — board üst/alt sınırını bul
        int midX = (boardLeft + boardRight) / 2;
        int[] scanCols = { midX, midX - sideLen / 4, midX + sideLen / 4 };
        int bestTop = -1, bestBottom = -1, bestVCount = 0;
        for (int scanX : scanCols) {
            if (scanX < 0 || scanX >= w) continue;
            int prevType = -1, runStart = -1, altCount = 0, candidateTop = -1;
            for (int y = 0; y < h; y++) {
                int type = squareType(bmp.getPixel(scanX, y));
                if (type >= 0) {
                    if (type != prevType) {
                        if (prevType >= 0) altCount++;
                        if (candidateTop == -1) candidateTop = runStart >= 0 ? runStart : y;
                        prevType = type; runStart = y;
                    }
                } else {
                    if (altCount > bestVCount && altCount >= 7) {
                        bestVCount = altCount; bestTop = candidateTop; bestBottom = y;
                    }
                    prevType = -1; runStart = -1; altCount = 0; candidateTop = -1;
                }
            }
            if (altCount > bestVCount && altCount >= 7) {
                bestVCount = altCount; bestTop = candidateTop; bestBottom = h;
            }
            if (bestVCount >= 7) break;
        }

        int boardTop, boardBottom;
        if (bestTop >= 0 && bestBottom > bestTop) {
            boardTop = bestTop; boardBottom = bestBottom;
        } else {
            boardTop = (h - sideLen) / 2;
            if (boardTop < 0) boardTop = 0;
            boardBottom = boardTop + sideLen;
        }

        boardRect.set(boardLeft, boardTop, boardRight, boardBottom);
        return sideLen > 100;
    }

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

    private char detectPiece(Bitmap bmp, int cx, int cy, int cw, int ch, boolean isLightSquare) {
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
            float v = hsv[2];
            float s = hsv[1];
            if (v > 0.78f && s < 0.25f) whitePx++;
            else if (v < 0.22f && s < 0.35f) blackPx++;
        }
        if (whitePx >= 2) return 'W';
        if (blackPx >= 2) return 'B';
        return '.';
    }

    private String buildFen(char[][] grid, boolean isFlipped) {
        StringBuilder fen = new StringBuilder();
        for (int r = 0; r < 8; r++) {
            int empty = 0;
            for (int f = 0; f < 8; f++) {
                int fenRank = isFlipped ? r : 7 - r;
                char piece = grid[r][f];
                if (piece == '.') {
                    empty++;
                } else {
                    if (empty > 0) { fen.append(empty); empty = 0; }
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
        fen.append(" w KQkq - 0 1");
        return fen.toString();
    }

    private boolean isFlippedBoard(Bitmap bmp, int bx, int by, int bw, int bh) {
        int sampleX = bx + bw / 16;
        int sampleY = by + bh - bh / 16;
        if (sampleX >= bmp.getWidth() || sampleY >= bmp.getHeight()) return false;
        int pix = bmp.getPixel(sampleX, sampleY);
        return colorDist(pix, DARK_SQ) > SQ_TOL;
    }
}

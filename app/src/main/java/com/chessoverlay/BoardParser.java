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
    int[] scanCols = { midX, midX - sideLen/4, midX + sideLen/4 };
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
        // fallback: yatay genişliği kullan, ekran ortasına yerleştir
        boardTop = (h - sideLen) / 2;
        if (boardTop < 0) boardTop = 0;
        boardBottom = boardTop + sideLen;
    }

    boardRect.set(boardLeft, boardTop, boardRight, boardBottom);
    return sideLen > 100;
}

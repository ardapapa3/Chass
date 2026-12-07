// Java 8, Android
// Uygulama ayarları — SharedPreferences ile saklanır
package com.chessoverlay;

import android.content.Context;
import android.content.SharedPreferences;

public class AppSettings {

    private static final String PREF = "chess_overlay_prefs";

    // ─── Alanlar ─────────────────────────────────────────────────────────────
    public int    depth       = 15;      // Stockfish arama derinliği
    public int    moveTimeMs  = 1000;    // ms cinsinden düşünme süresi
    public boolean useMoveTime = false;  // true→moveTime, false→depth
    public int    elo         = 1500;    // UCI_Elo değeri
    public boolean eloEnabled = false;  // elo sınırı aktif mi
    public int    captureIntervalMs = 800; // board tarama sıklığı

    // ─── Kaydet/Yükle ────────────────────────────────────────────────────────

    public void save(Context ctx) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putInt("depth", depth)
                .putInt("moveTimeMs", moveTimeMs)
                .putBoolean("useMoveTime", useMoveTime)
                .putInt("elo", elo)
                .putBoolean("eloEnabled", eloEnabled)
                .putInt("captureIntervalMs", captureIntervalMs)
                .apply();
    }

    public static AppSettings load(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        AppSettings s = new AppSettings();
        s.depth              = p.getInt("depth", 15);
        s.moveTimeMs         = p.getInt("moveTimeMs", 1000);
        s.useMoveTime        = p.getBoolean("useMoveTime", false);
        s.elo                = p.getInt("elo", 1500);
        s.eloEnabled         = p.getBoolean("eloEnabled", false);
        s.captureIntervalMs  = p.getInt("captureIntervalMs", 800);
        return s;
    }
}

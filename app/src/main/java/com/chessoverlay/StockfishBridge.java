// Java 8, Android
// Assets'teki "stockfish" binary'yi private files'a kopyalar, Process olarak çalıştırır.
// UCI protokolü üzerinden FEN gönderir, bestmove alır.
// Ayarlar: depth, moveTime (ms), elo (UCI_LimitStrength + UCI_Elo)
package com.chessoverlay;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StockfishBridge {

    private static final String TAG = "StockfishBridge";

    private Context ctx;
    private Process sfProcess;
    private PrintWriter sfIn;
    private BufferedReader sfOut;

    private ExecutorService executor = Executors.newSingleThreadExecutor();

    // Ayarlar — SettingsManager'dan çekilir
    private AppSettings settings;

    public interface BestMoveCallback {
        void onBestMove(String move); // "e2e4" veya null
    }

    public StockfishBridge() {}

    public void init(Context context, AppSettings settings) {
        this.ctx = context;
        this.settings = settings;
        executor.submit(this::startEngine);
    }

    // eski imza uyumluluğu için — OverlayService'teki çağrı güncellendi
    public void init() {
        // Context OverlayService tarafından inject edilecek, bu stub
    }

    public void setContext(Context ctx, AppSettings settings) {
        this.ctx = ctx;
        this.settings = settings;
        executor.submit(this::startEngine);
    }

    private void startEngine() {
        try {
            // Android 10+ veri klasorunden calistirmaya izin vermez;
            // binary libstockfish.so adiyla nativeLibraryDir'e kurulur.
            File sfFile = new File(ctx.getApplicationInfo().nativeLibraryDir, "libstockfish.so");
            if (!sfFile.exists()) {
                Log.e(TAG, "libstockfish.so yok (lite surum?): " + sfFile);
                return;
            }

            ProcessBuilder pb = new ProcessBuilder(sfFile.getAbsolutePath());
            pb.redirectErrorStream(true);
            sfProcess = pb.start();

            sfIn  = new PrintWriter(new OutputStreamWriter(sfProcess.getOutputStream()), true);
            sfOut = new BufferedReader(new InputStreamReader(sfProcess.getInputStream()));

            send("uci");
            waitFor("uciok");
            applySettings();
            send("isready");
            waitFor("readyok");
            Log.d(TAG, "Stockfish hazır");
        } catch (Exception e) {
            Log.e(TAG, "Engine başlatma hatası", e);
        }
    }

    private void applySettings() {
        if (settings == null) return;

        if (settings.eloEnabled) {
            send("setoption name UCI_LimitStrength value true");
            send("setoption name UCI_Elo value " + settings.elo);
        } else {
            send("setoption name UCI_LimitStrength value false");
        }

        int threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
        send("setoption name Threads value " + threads);
        send("setoption name Hash value 128");
    }

    /**
     * FEN pozisyonunu ayarla, Stockfish'i çalıştır, bestMove callback'e gönder.
     * depth veya moveTime ayarına göre "go" komutu seçilir.
     */
    public void setPosition(String fen, BestMoveCallback cb) {
        if (sfProcess == null || sfIn == null) return;

        executor.submit(() -> {
            try {
                send("stop");
                send("ucinewgame");
                send("isready");
                waitFor("readyok");

                send("position fen " + fen);

                String goCmd;
                if (settings != null && settings.useMoveTime) {
                    goCmd = "go movetime " + settings.moveTimeMs;
                } else {
                    int depth = (settings != null) ? settings.depth : 15;
                    goCmd = "go depth " + depth;
                }
                send(goCmd);

                String bestMove = null;
                String line;
                while ((line = sfOut.readLine()) != null) {
                    if (line.startsWith("bestmove")) {
                        String[] parts = line.split("\\s+");
                        if (parts.length >= 2 && !parts[1].equals("(none)")) {
                            bestMove = parts[1];
                        }
                        break;
                    }
                }

                final String result = bestMove;
                if (cb != null) cb.onBestMove(result);

            } catch (Exception e) {
                Log.e(TAG, "setPosition hatası", e);
            }
        });
    }

    public void updateSettings(AppSettings s) {
        this.settings = s;
        executor.submit(() -> {
            send("stop");
            applySettings();
        });
    }

    public void destroy() {
        try {
            if (sfIn != null) send("quit");
            if (sfProcess != null) sfProcess.destroy();
        } catch (Exception ignored) {}
        executor.shutdownNow();
    }

    private void send(String cmd) {
        if (sfIn != null) sfIn.println(cmd);
    }

    private void waitFor(String token) throws IOException {
        String line;
        while ((line = sfOut.readLine()) != null) {
            if (line.contains(token)) break;
        }
    }

    // Assets'ten private data dizinine kopyala
    private File copyAsset(String name) throws IOException {
        File out = new File(ctx.getFilesDir(), name);
        if (out.exists()) return out;

        try (InputStream in = ctx.getAssets().open(name);
             FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        }
        return out;
    }
}

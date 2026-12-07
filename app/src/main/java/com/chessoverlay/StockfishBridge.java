// Java 8, Android
// libstockfish.so → nativeLibraryDir'den çalıştırır, UCI protokolü ile iletişir.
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
    private volatile boolean engineReady = false;

    private ExecutorService executor = Executors.newSingleThreadExecutor();
    private AppSettings settings;

    public interface BestMoveCallback {
        void onBestMove(String move);
    }

    public boolean isReady() { return engineReady; }

    public StockfishBridge() {}

    public void init(Context context, AppSettings settings) {
        this.ctx = context;
        this.settings = settings;
        executor.submit(this::startEngine);
    }

    public void setContext(Context ctx, AppSettings settings) {
        this.ctx = ctx;
        this.settings = settings;
        executor.submit(this::startEngine);
    }

    private void startEngine() {
        try {
            File sfFile = new File(ctx.getApplicationInfo().nativeLibraryDir, "libstockfish.so");
            if (!sfFile.exists()) {
                Log.e(TAG, "libstockfish.so BULUNAMADI. Yol: " + sfFile.getAbsolutePath()
                        + " — full flavor ile derlendi mi?");
                File dir = new File(ctx.getApplicationInfo().nativeLibraryDir);
                File[] libs = dir.listFiles();
                if (libs != null) for (File l : libs) Log.e(TAG, "  bulundu: " + l.getName());
                else Log.e(TAG, "  nativeLibraryDir listelenemedi");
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
            engineReady = true;
            Log.d(TAG, "Stockfish hazır — " + sfFile.getAbsolutePath());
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

    public void setPosition(String fen, BestMoveCallback cb) {
        if (!engineReady || sfProcess == null || sfIn == null) {
            Log.w(TAG, "setPosition çağrıldı ama engine hazır değil — atlanıyor");
            return;
        }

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
}

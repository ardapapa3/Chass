// Android Foreground Service, Java 8
// MediaProjection ile ekranı okur, BoardParser ile FEN üretir,
// Stockfish ile en iyi hamleyi hesaplar, OverlayView ile ok çizer.
// Sağda: [▶] toggle + [⚙] settings butonu → SettingsPanel açılır/kapanır.
package com.chessoverlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.nio.ByteBuffer;

public class OverlayService extends Service {

    private static final String CHANNEL_ID = "chess_overlay";
    private static final int    NOTIF_ID   = 42;

    private WindowManager    wm;
    private OverlayView      arrowView;
    private View             floatPanel;    // toggle + settings butonu
    private SettingsPanel    settingsPanel;

    private MediaProjection  projection;
    private VirtualDisplay   virtualDisplay;
    private ImageReader      imageReader;

    private BoardParser      boardParser;
    private StockfishBridge  stockfish;
    private AppSettings      settings;

    private Handler          mainHandler;
    private HandlerThread    captureThread;
    private Handler          captureHandler;

    private boolean          running = false;

    // ─── Lifecycle ───────────────────────────────────────────────────────────

    @Override
    public void onCreate() {
        super.onCreate();
        wm          = (WindowManager) getSystemService(WINDOW_SERVICE);
        mainHandler = new Handler(Looper.getMainLooper());
        boardParser = new BoardParser();
        settings    = AppSettings.load(this);

        captureThread = new HandlerThread("CaptureThread");
        captureThread.start();
        captureHandler = new Handler(captureThread.getLooper());

        stockfish = new StockfishBridge();
        stockfish.setContext(this, settings);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIF_ID, buildNotification());

        int    resultCode = intent.getIntExtra("resultCode", -1);
        Intent data       = intent.getParcelableExtra("data");

        MediaProjectionManager pm =
                (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        projection = pm.getMediaProjection(resultCode, data);

        setupViews();
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onDestroy() {
        stopCapture();
        if (projection    != null) projection.stop();
        if (arrowView     != null) wm.removeView(arrowView);
        if (floatPanel    != null) wm.removeView(floatPanel);
        if (settingsPanel != null) settingsPanel.destroy();
        if (stockfish     != null) stockfish.destroy();
        if (captureThread != null) captureThread.quitSafely();
        super.onDestroy();
    }

    // ─── View kurulumu ───────────────────────────────────────────────────────

    private void setupViews() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int sw = dm.widthPixels;
        int sh = dm.heightPixels;

        // Transparan ok canvas (touch almaz)
        arrowView = new OverlayView(this);
        WindowManager.LayoutParams arrowLp = new WindowManager.LayoutParams(
                sw, sh,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        arrowLp.gravity = Gravity.TOP | Gravity.LEFT;
        wm.addView(arrowView, arrowLp);

        // Floating panel: [▶ Başlat] ve [⚙] yan yana
        floatPanel = buildFloatPanel(sh);
        WindowManager.LayoutParams panelLp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        panelLp.gravity = Gravity.TOP | Gravity.RIGHT;
        panelLp.x = 0;
        panelLp.y = sh / 3;
        wm.addView(floatPanel, panelLp);

        // Ayarlar paneli (başta gizli)
        settingsPanel = new SettingsPanel(this, wm, settings, newSettings -> {
            settings = newSettings;
            stockfish.updateSettings(newSettings);
            // Tarama aralığını güncelle
            if (running) {
                captureHandler.removeCallbacks(captureLoop);
                captureHandler.post(captureLoop);
            }
        });
    }

    private View buildFloatPanel(int screenH) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(6), dp(6), dp(6), dp(6));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(210, 15, 15, 15));
        bg.setCornerRadius(dp(16));
        root.setBackground(bg);

        // ▶ / ■ toggle butonu
        TextView toggleBtn = roundIconBtn("▶", Color.argb(255, 30, 160, 70));
        root.addView(toggleBtn);

        // ⚙ ayarlar butonu
        TextView settingsBtn = roundIconBtn("⚙", Color.argb(255, 60, 60, 80));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(8);
        settingsBtn.setLayoutParams(slp);
        root.addView(settingsBtn);

        // Toggle mantığı
        toggleBtn.setOnClickListener(v -> {
            if (!running) {
                startCapture();
                toggleBtn.setText("■");
                ((GradientDrawable) toggleBtn.getBackground())
                        .setColor(Color.argb(255, 180, 40, 40));
                running = true;
            } else {
                stopCapture();
                toggleBtn.setText("▶");
                ((GradientDrawable) toggleBtn.getBackground())
                        .setColor(Color.argb(255, 30, 160, 70));
                running = false;
                arrowView.clearArrow();
            }
        });

        // Settings toggle
        settingsBtn.setOnClickListener(v -> settingsPanel.toggle());

        return root;
    }

    private TextView roundIconBtn(String icon, int color) {
        TextView tv = new TextView(this);
        tv.setText(icon);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        tv.setTextColor(Color.WHITE);
        tv.setGravity(Gravity.CENTER);
        int size = dp(48);
        tv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);
        tv.setBackground(bg);
        return tv;
    }

    // ─── Ekran yakalama döngüsü ──────────────────────────────────────────────

    private void startCapture() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        imageReader = ImageReader.newInstance(
                dm.widthPixels, dm.heightPixels, PixelFormat.RGBA_8888, 2);
        virtualDisplay = projection.createVirtualDisplay(
                "ChessCapture", dm.widthPixels, dm.heightPixels, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(), null, null);
        captureHandler.post(captureLoop);
    }

    private final Runnable captureLoop = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            processFrame();
            captureHandler.postDelayed(this, settings.captureIntervalMs);
        }
    };

    private void processFrame() {
        if (imageReader == null) return;
        Image image = imageReader.acquireLatestImage();
        if (image == null) return;
        try {
            Bitmap bmp = imageToBitmap(image);
            String fen = boardParser.parseBitmap(bmp);
            bmp.recycle();

            if (fen == null || fen.isEmpty()) return;

            stockfish.setPosition(fen, bestMove -> {
                if (bestMove == null || bestMove.length() < 4) return;
                String fromSq = bestMove.substring(0, 2);
                String toSq   = bestMove.substring(2, 4);
                boolean flip  = boardParser.isFlipped();
                android.graphics.RectF rect = boardParser.getBoardRect();

                float[] from = squareToScreen(fromSq, rect, flip);
                float[] to   = squareToScreen(toSq,   rect, flip);
                mainHandler.post(() -> arrowView.drawArrow(from[0], from[1], to[0], to[1]));
            });
        } finally {
            image.close();
        }
    }

    private Bitmap imageToBitmap(Image image) {
        Image.Plane[] planes = image.getPlanes();
        ByteBuffer    buf    = planes[0].getBuffer();
        int pixelStride = planes[0].getPixelStride();
        int rowStride   = planes[0].getRowStride();
        int rowPadding  = rowStride - pixelStride * image.getWidth();
        Bitmap bmp = Bitmap.createBitmap(
                image.getWidth() + rowPadding / pixelStride,
                image.getHeight(), Bitmap.Config.ARGB_8888);
        bmp.copyPixelsFromBuffer(buf);
        return bmp;
    }

    private float[] squareToScreen(String sq, android.graphics.RectF rect, boolean flipped) {
        int file = sq.charAt(0) - 'a';
        int rank = sq.charAt(1) - '1';
        if (flipped) { file = 7 - file; rank = 7 - rank; }
        float cw = rect.width()  / 8f;
        float ch = rect.height() / 8f;
        float x  = rect.left + file * cw + cw / 2f;
        float y  = rect.bottom  - rank * ch - ch / 2f;
        return new float[]{x, y};
    }

    private void stopCapture() {
        captureHandler.removeCallbacks(captureLoop);
        if (virtualDisplay != null) { virtualDisplay.release(); virtualDisplay = null; }
        if (imageReader    != null) { imageReader.close();      imageReader    = null; }
    }

    // ─── Notification ────────────────────────────────────────────────────────

    private Notification buildNotification() {
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "Chess Overlay", NotificationManager.IMPORTANCE_LOW);
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                .createNotificationChannel(ch);

        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("ChessAI aktif")
                .setContentText("Overlay çalışıyor — durdurmak için uygulamayı açın")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }
}

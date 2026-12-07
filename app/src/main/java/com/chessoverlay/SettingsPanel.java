// Java 8, Android
// Floating ayarlar paneli — toggle butonun altında açılır/kapanır.
// Depth, MoveTime, ELO, CaptureInterval ayarları.
// TYPE_APPLICATION_OVERLAY, dokunulabilir.
package com.chessoverlay;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

public class SettingsPanel {

    private final Context ctx;
    private final WindowManager wm;
    private View panelView;
    private boolean visible = false;

    private AppSettings settings;
    private OnSettingsChanged listener;
    private WindowManager.LayoutParams panelParams;

    public interface OnSettingsChanged {
        void onChange(AppSettings s);
    }

    public SettingsPanel(Context ctx, WindowManager wm, AppSettings initial, OnSettingsChanged l) {
        this.ctx = ctx;
        this.wm = wm;
        this.settings = initial;
        this.listener = l;
        buildPanel();
    }

    // ─── Panel oluştur ───────────────────────────────────────────────────────

    private void buildPanel() {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int panelW = (int) dp(260);

        // Ana container
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(14), dp(14), dp(14));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(235, 20, 20, 20));
        bg.setCornerRadius(dp(12));
        root.setBackground(bg);

        // ── Başlık ──────────────────────────────────────────────────────────
        TextView title = new TextView(ctx);
        title.setText("⚙  Ayarlar");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setPadding(0, 0, 0, dp(10));
        root.addView(title);

        // ── Derinlik ────────────────────────────────────────────────────────
        root.addView(label("Derinlik (Depth): " + settings.depth));
        TextView depthVal = (TextView) root.getChildAt(root.getChildCount() - 1);
        SeekBar depthBar = seekBar(1, 30, settings.depth - 1);
        depthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                settings.depth = p + 1;
                depthVal.setText("Derinlik (Depth): " + settings.depth);
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(depthBar);

        // ── Süre (MoveTime) ─────────────────────────────────────────────────
        root.addView(label("Düşünme Süresi: " + settings.moveTimeMs + " ms"));
        TextView timeVal = (TextView) root.getChildAt(root.getChildCount() - 1);
        // 100ms adımlarla 100-5000ms
        SeekBar timeBar = seekBar(0, 49, settings.moveTimeMs / 100 - 1);
        timeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                settings.moveTimeMs = (p + 1) * 100;
                timeVal.setText("Düşünme Süresi: " + settings.moveTimeMs + " ms");
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(timeBar);

        // Süre mi, Derinlik mi?
        CheckBox useMoveTimeCb = checkBox("Süre kullan (kapalı = Derinlik)", settings.useMoveTime);
        useMoveTimeCb.setOnCheckedChangeListener((v, c) -> settings.useMoveTime = c);
        root.addView(useMoveTimeCb);

        divider(root);

        // ── ELO ─────────────────────────────────────────────────────────────
        CheckBox eloCb = checkBox("ELO sınırı aktif", settings.eloEnabled);
        root.addView(eloCb);

        root.addView(label("ELO: " + settings.elo));
        TextView eloVal = (TextView) root.getChildAt(root.getChildCount() - 1);
        // 500-3200 arası
        SeekBar eloBar = seekBar(0, 270, (settings.elo - 500) / 10);
        eloBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                settings.elo = 500 + p * 10;
                eloVal.setText("ELO: " + settings.elo);
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(eloBar);
        eloCb.setOnCheckedChangeListener((v, c) -> {
            settings.eloEnabled = c;
            eloBar.setEnabled(c);
            eloVal.setAlpha(c ? 1f : 0.4f);
        });
        eloBar.setEnabled(settings.eloEnabled);
        eloVal.setAlpha(settings.eloEnabled ? 1f : 0.4f);

        divider(root);

        // ── Tarama Hızı ─────────────────────────────────────────────────────
        root.addView(label("Tarama Hızı: " + settings.captureIntervalMs + " ms"));
        TextView capVal = (TextView) root.getChildAt(root.getChildCount() - 1);
        // 300-2000ms
        SeekBar capBar = seekBar(0, 17, (settings.captureIntervalMs - 300) / 100);
        capBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                settings.captureIntervalMs = 300 + p * 100;
                capVal.setText("Tarama Hızı: " + settings.captureIntervalMs + " ms");
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(capBar);

        divider(root);

        // ── Kaydet butonu ────────────────────────────────────────────────────
        Button saveBtn = new Button(ctx);
        saveBtn.setText("Kaydet & Uygula");
        saveBtn.setTextColor(Color.WHITE);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.argb(255, 30, 140, 60));
        btnBg.setCornerRadius(dp(8));
        saveBtn.setBackground(btnBg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        lp.topMargin = dp(6);
        saveBtn.setLayoutParams(lp);
        saveBtn.setOnClickListener(v -> {
            settings.save(ctx);
            if (listener != null) listener.onChange(settings);
            hide();
        });
        root.addView(saveBtn);

        panelView = root;

        panelParams = new WindowManager.LayoutParams(
                panelW,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        panelParams.gravity = Gravity.TOP | Gravity.RIGHT;
        panelParams.x = 0;
        panelParams.y = (int) dp(160); // toggle butonun altı
    }

    // ─── Göster/Gizle ────────────────────────────────────────────────────────

    public void toggle() {
        if (visible) hide(); else show();
    }

    public void show() {
        if (visible) return;
        wm.addView(panelView, panelParams);
        visible = true;
    }

    public void hide() {
        if (!visible) return;
        wm.removeView(panelView);
        visible = false;
    }

    public void destroy() {
        if (visible) hide();
    }

    // ─── Yardımcılar ─────────────────────────────────────────────────────────

    private TextView label(String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(Color.argb(255, 200, 200, 200));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private SeekBar seekBar(int min, int max, int progress) {
        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, progress));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        sb.setLayoutParams(lp);
        return sb;
    }

    private CheckBox checkBox(String text, boolean checked) {
        CheckBox cb = new CheckBox(ctx);
        cb.setText(text);
        cb.setTextColor(Color.argb(255, 200, 200, 200));
        cb.setChecked(checked);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        cb.setLayoutParams(lp);
        return cb;
    }

    private void divider(LinearLayout root) {
        View d = new View(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = dp(10);
        lp.bottomMargin = dp(4);
        d.setLayoutParams(lp);
        d.setBackgroundColor(Color.argb(80, 255, 255, 255));
        root.addView(d);
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                ctx.getResources().getDisplayMetrics());
    }
}

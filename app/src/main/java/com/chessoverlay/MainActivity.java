// Android, Java 8, minSdk 26
// MainActivity: overlay izni al, MediaProjection başlat, OverlayService'i çalıştır
package com.chessoverlay;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_OVERLAY = 1001;
    private static final int REQ_PROJECTION = 1002;

    private MediaProjectionManager projManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        projManager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);

        Button btn = findViewById(R.id.btn_start);
        btn.setText("Oyunu Başlat");
        btn.setOnClickListener(v -> checkAndStart());
    }

    private void checkAndStart() {
        // 1. SYSTEM_ALERT_WINDOW izni
        if (!Settings.canDrawOverlays(this)) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(i, REQ_OVERLAY);
            Toast.makeText(this, "Lütfen 'Diğer uygulamaların üzerinde göster' iznini verin", Toast.LENGTH_LONG).show();
            return;
        }
        // 2. MediaProjection izni (ekran okuma)
        startActivityForResult(projManager.createScreenCaptureIntent(), REQ_PROJECTION);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_OVERLAY) {
            if (Settings.canDrawOverlays(this)) {
                checkAndStart();
            }
            return;
        }

        if (requestCode == REQ_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                // OverlayService'e projection token'ı gönder
                Intent svc = new Intent(this, OverlayService.class);
                svc.putExtra("resultCode", resultCode);
                svc.putExtra("data", data);
                startForegroundService(svc);
                // Ana ekranı kapat, overlay devralır
                finish();
            } else {
                Toast.makeText(this, "Ekran izni gerekli", Toast.LENGTH_SHORT).show();
            }
        }
    }
}

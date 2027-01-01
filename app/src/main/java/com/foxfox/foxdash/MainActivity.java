package com.foxfox.foxdash;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int CAPTURE_REQUEST = 701;
    private TextView status;
    private boolean auto = false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 40, 32, 32);
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("FOXDash AI\n\nВерсия 0.3 — серия скриншотов");
        title.setTextSize(24);
        root.addView(title);

        TextView info = new TextView(this);
        info.setText("1. Включи службу FoxDash в специальных возможностях.\n2. Открой Geometry Dash.\n3. Вернись сюда и запусти захват экрана.\n4. Разреши запись экрана в системном окне Android.");
        info.setTextSize(16);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = 20;
        root.addView(info, ip);

        Button settings = new Button(this);
        settings.setText("Открыть специальные возможности");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(settings);

        Button capture = new Button(this);
        capture.setText("Запустить анализ экрана");
        capture.setOnClickListener(v -> {
            MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            startActivityForResult(manager.createScreenCaptureIntent(), CAPTURE_REQUEST);
        });
        root.addView(capture);

        Button burstButton = new Button(this);
        burstButton.setText("Сделать 5 скриншотов для ИИ");
        burstButton.setOnClickListener(v -> {
            if (!ScreenCaptureService.isRunning) {
                Toast.makeText(this, "Сначала запусти анализ экрана", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent i = new Intent(this, ScreenCaptureService.class);
            i.setAction(ScreenCaptureService.ACTION_BURST);
            startService(i);
            status.setText("Снимаю 5 кадров с интервалом 0,35 секунды. Открой Geometry Dash и начни уровень.");
        });
        root.addView(burstButton);

        Button autoButton = new Button(this);
        autoButton.setText("Включить / выключить автопрыжок");
        autoButton.setOnClickListener(v -> {
            if (!ScreenCaptureService.isRunning) {
                Toast.makeText(this, "Сначала запусти анализ экрана", Toast.LENGTH_SHORT).show();
                return;
            }
            auto = !auto;
            Intent i = new Intent(this, ScreenCaptureService.class);
            i.setAction(ScreenCaptureService.ACTION_AUTO);
            i.putExtra(ScreenCaptureService.EXTRA_AUTO, auto);
            startService(i);
            status.setText(auto ? "Автопрыжок включён — проверяй на простом уровне" : "Автопрыжок выключен. Анализ продолжается.");
        });
        root.addView(autoButton);

        Button tap = new Button(this);
        tap.setText("Тест касания по центру экрана");
        tap.setOnClickListener(v -> {
            if (TapAccessibilityService.instance == null)
                Toast.makeText(this, "Сначала включи службу FoxDash", Toast.LENGTH_LONG).show();
            else if (!TapAccessibilityService.instance.tapCenter())
                Toast.makeText(this, "Не удалось выполнить касание", Toast.LENGTH_SHORT).show();
            else Toast.makeText(this, "Касание отправлено", Toast.LENGTH_SHORT).show();
        });
        root.addView(tap);

        status = new TextView(this);
        status.setText("Сначала запусти анализ экрана.");
        status.setTextSize(15);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = 18;
        root.addView(status, sp);
        setContentView(root);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CAPTURE_REQUEST) {
            if (resultCode == RESULT_OK && data != null) {
                Intent service = new Intent(this, ScreenCaptureService.class);
                service.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
                service.putExtra(ScreenCaptureService.EXTRA_DATA, data);
                startForegroundService(service);
                status.setText("Захват экрана запущен. Анализирую область перед кубиком.");
                Toast.makeText(this, "Захват экрана разрешён", Toast.LENGTH_SHORT).show();
            } else {
                status.setText("Разрешение на захват экрана не выдано.");
            }
        }
    }
}

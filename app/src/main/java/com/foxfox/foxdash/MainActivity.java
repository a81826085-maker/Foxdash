package com.foxfox.foxdash;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 32);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = new TextView(this);
        title.setText("FOXDash AI\n\nВерсия 0.1 — тест управления");
        title.setTextSize(24);
        root.addView(title);
        TextView info = new TextView(this);
        info.setText("1. Включи службу FoxDash в настройках специальных возможностей.\n2. Вернись сюда и нажми «Тест касания».\n\nПока это проверка управления. Автоматическое распознавание препятствий будет следующим этапом.");
        info.setTextSize(16);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2); ip.topMargin = 24; root.addView(info, ip);
        Button settings = new Button(this); settings.setText("Открыть специальные возможности");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(settings);
        Button tap = new Button(this); tap.setText("Тест касания по центру экрана");
        tap.setOnClickListener(v -> {
            if (TapAccessibilityService.instance == null) Toast.makeText(this, "Сначала включи службу FoxDash", Toast.LENGTH_LONG).show();
            else if (!TapAccessibilityService.instance.tapCenter()) Toast.makeText(this, "Не удалось выполнить касание", Toast.LENGTH_SHORT).show();
            else Toast.makeText(this, "Касание отправлено", Toast.LENGTH_SHORT).show();
        });
        root.addView(tap);
        setContentView(root);
    }
}

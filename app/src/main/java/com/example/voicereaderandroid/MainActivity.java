package com.example.voicereaderandroid;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private AudioManager audioManager;
    private SharedPreferences prefs;
    private TextView volLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        prefs = getSharedPreferences("VoiceReaderPrefs", MODE_PRIVATE);

        int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int savedVol = prefs.getInt("tts_volume", (int) (maxVol * 0.8));

        ScrollView scroll = new ScrollView(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);
        scroll.addView(layout);

        Button permBtn = new Button(this);
        permBtn.setText("1. Разрешить доступ к уведомлениям");
        permBtn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        layout.addView(permBtn);

        CheckBox nightCheck = new CheckBox(this);
        nightCheck.setText("Включить ночной режим (тишина)");
        nightCheck.setTextSize(16);
        nightCheck.setChecked(prefs.getBoolean("night_enabled", true));
        nightCheck.setPadding(0, 40, 0, 20);
        layout.addView(nightCheck);

        TextView startLabel = new TextView(this);
        startLabel.setText("Начало тишины (ЧЧ:ММ):");
        layout.addView(startLabel);

        EditText startInput = new EditText(this);
        startInput.setText(prefs.getString("night_start", "00:00"));
        layout.addView(startInput);

        TextView endLabel = new TextView(this);
        endLabel.setText("Конец тишины (ЧЧ:ММ):");
        layout.addView(endLabel);

        EditText endInput = new EditText(this);
        endInput.setText(prefs.getString("night_end", "08:30"));
        layout.addView(endInput);

        TextView repeatLabel = new TextView(this);
        repeatLabel.setText("Сколько раз повторять напоминание:");
        repeatLabel.setPadding(0, 30, 0, 0);
        layout.addView(repeatLabel);

        EditText repeatInput = new EditText(this);
        repeatInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        repeatInput.setText(String.valueOf(prefs.getInt("repeat_count", 10)));
        layout.addView(repeatInput);

        volLabel = new TextView(this);
        volLabel.setText("Громкость озвучки: " + savedVol + " из " + maxVol + " (меняйте кнопками + / - на телефоне во время теста)");
        volLabel.setPadding(0, 30, 0, 10);
        layout.addView(volLabel);

        Button saveBtn = new Button(this);
        saveBtn.setText("Сохранить настройки");
        saveBtn.setOnClickListener(v -> {
            int repeats = 10;
            try {
                repeats = Integer.parseInt(repeatInput.getText().toString().trim());
                if (repeats < 1) repeats = 1;
            } catch (Exception ignored) {}

            prefs.edit()
                .putBoolean("night_enabled", nightCheck.isChecked())
                .putString("night_start", startInput.getText().toString().trim())
                .putString("night_end", endInput.getText().toString().trim())
                .putInt("repeat_count", repeats)
                .apply();

            Toast.makeText(this, "Настройки сохранены!", Toast.LENGTH_SHORT).show();
        });
        layout.addView(saveBtn);

        Button testBtn = new Button(this);
        testBtn.setText("Тест голоса (настройка громкости)");
        testBtn.setOnClickListener(v -> {
            int targetVol = prefs.getInt("tts_volume", (int) (maxVol * 0.8));
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0);
            sendBroadcast(new Intent("TEST_TTS_ACTION"));
        });
        layout.addView(testBtn);

        Button stopBtn = new Button(this);
        stopBtn.setText("Остановить озвучку сейчас");
        stopBtn.setOnClickListener(v -> sendBroadcast(new Intent("STOP_TTS_ACTION")));
        layout.addView(stopBtn);

        setContentView(scroll);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            int direction = (keyCode == KeyEvent.KEYCODE_VOLUME_UP) ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);

            int currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            prefs.edit().putInt("tts_volume", currentVol).apply();
            volLabel.setText("Громкость озвучки: " + currentVol + " из " + maxVol + " (сохранено!)");
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}

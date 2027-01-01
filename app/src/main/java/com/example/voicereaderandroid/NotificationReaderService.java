package com.example.voicereaderandroid;

import android.app.Notification;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.speech.tts.TextToSpeech;

import java.util.Calendar;
import java.util.Locale;

public class NotificationReaderService extends NotificationListenerService {
    private TextToSpeech tts;
    private AudioManager audioManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable repeatTask;
    private int currentRepeat = 0;

    private int previousVolume = -1;
    private boolean isTestMode = false;

    private final BroadcastReceiver stopReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            stopSpeaking();
        }
    };

    private final BroadcastReceiver testReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            startRepeating("Большой Брат следит за тобой", 10, true);
        }
    };

    private final BroadcastReceiver screenOnReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                stopSpeaking();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("ru", "RU"));
            }
        });
        registerReceiver(stopReceiver, new IntentFilter("STOP_TTS_ACTION"), Context.RECEIVER_NOT_EXPORTED);
        registerReceiver(testReceiver, new IntentFilter("TEST_TTS_ACTION"), Context.RECEIVER_NOT_EXPORTED);
        registerReceiver(screenOnReceiver, new IntentFilter(Intent.ACTION_SCREEN_ON));
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName().toLowerCase();

        if (!pkg.contains("calendar") && !pkg.contains("tasks") && !pkg.contains("reminder")) {
            return;
        }

        SharedPreferences prefs = getSharedPreferences("VoiceReaderPrefs", MODE_PRIVATE);

        if (prefs.getBoolean("night_enabled", true)) {
            if (isNightTime(prefs.getString("night_start", "00:00"), prefs.getString("night_end", "08:30"))) {
                return;
            }
        }

        Bundle extras = sbn.getNotification().extras;
        String title = extras.getString(Notification.EXTRA_TITLE, "");
        CharSequence textSeq = extras.getCharSequence(Notification.EXTRA_TEXT);
        String text = textSeq != null ? textSeq.toString() : "";

        String fullMessage = (title + ". " + text).trim();
        if (fullMessage.length() <= 2) return;

        int maxRepeats = prefs.getInt("repeat_count", 10);
        startRepeating(fullMessage, maxRepeats, false);
    }

    private boolean isNightTime(String startStr, String endStr) {
        try {
            int startMin = parseMinutes(startStr);
            int endMin = parseMinutes(endStr);
            Calendar now = Calendar.getInstance();
            int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

            if (startMin <= endMin) {
                return nowMin >= startMin && nowMin < endMin;
            } else {
                return nowMin >= startMin || nowMin < endMin;
            }
        } catch (Exception e) {
            return false;
        }
    }

    private int parseMinutes(String time) {
        String[] parts = time.split(":");
        return Integer.parseInt(parts[0].trim()) * 60 + Integer.parseInt(parts[1].trim());
    }

    private void startRepeating(String message, int maxRepeats, boolean testMode) {
        stopSpeaking();
        isTestMode = testMode;
        currentRepeat = 0;

        if (!isTestMode && audioManager != null) {
            SharedPreferences prefs = getSharedPreferences("VoiceReaderPrefs", MODE_PRIVATE);
            int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int targetVol = prefs.getInt("tts_volume", (int) (maxVol * 0.8));

            previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0);
        }

        repeatTask = new Runnable() {
            @Override
            public void run() {
                if (currentRepeat < maxRepeats && tts != null) {
                    tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "MSG_ID");
                    currentRepeat++;
                    handler.postDelayed(this, 5000);
                } else {
                    stopSpeaking();
                }
            }
        };
        handler.post(repeatTask);
    }

    private void stopSpeaking() {
        if (repeatTask != null) {
            handler.removeCallbacks(repeatTask);
        }
        if (tts != null) {
            tts.stop();
        }
        if (!isTestMode && previousVolume != -1 && audioManager != null) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, previousVolume, 0);
            previousVolume = -1;
        }
        isTestMode = false;
    }

    @Override
    public void onDestroy() {
        stopSpeaking();
        if (tts != null) tts.shutdown();
        unregisterReceiver(stopReceiver);
        unregisterReceiver(testReceiver);
        unregisterReceiver(screenOnReceiver);
        super.onDestroy();
    }
}

package com.example.offlinecallchat;

import android.content.Context;
import android.content.Intent;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.io.File;
import java.util.ArrayList;

public class OfflineHebrewSttEngine {

    public interface SttCallback {
        void onStatus(String statusText);
        void onResult(String hebrewText);
        void onError(String errorMsg);
    }

    private final Context context;
    private SpeechRecognizer systemRecognizer;
    private volatile boolean isListening = false;
    private File modelDir;

    public OfflineHebrewSttEngine(Context context) {
        this.context = context;
        this.modelDir = new File(Environment.getExternalStorageDirectory(), "hebrew_stt");
        if (!modelDir.exists()) {
            modelDir.mkdirs();
        }
        initSystemRecognizerIfAvailable();
    }

    public boolean hasOfflineModelOnSdcard() {
        if (modelDir == null || !modelDir.exists()) return false;
        File[] files = modelDir.listFiles();
        return files != null && files.length > 0;
    }

    public String getModelFolderPath() {
        return modelDir.getAbsolutePath();
    }

    private void initSystemRecognizerIfAvailable() {
        try {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                systemRecognizer = SpeechRecognizer.createSpeechRecognizer(context);
            }
        } catch (Exception ignored) {
            systemRecognizer = null;
        }
    }

    public void startListening(final SttCallback callback) {
        if (isListening) return;

        // 1. אם מותקנת חבילת קול אופליין של אנדרואיד 4 במכשיר - נשתמש בה ישירות
        if (systemRecognizer != null) {
            isListening = true;
            systemRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {
                    callback.onStatus("מקשיב כעת (עברית אופליין)...");
                }
                @Override public void onBeginningOfSpeech() {
                    callback.onStatus("מזהה דיבור...");
                }
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {
                    callback.onStatus("מעבד טקסט...");
                }
                @Override public void onError(int error) {
                    isListening = false;
                    callback.onError("לא זוהה דיבור (קוד " + error + ")");
                }
                @Override public void onResults(Bundle results) {
                    isListening = false;
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        callback.onResult(matches.get(0));
                    } else {
                        callback.onError("לא נקלטו מילים");
                    }
                }
                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}
            });

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "he-IL");
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L);
            systemRecognizer.startListening(intent);
            return;
        }

        // 2. אם אין שירות מובנה במכשיר: בדיקה אם הועתק מאגר השפה העברית לתיקיית /sdcard/hebrew_stt
        if (!hasOfflineModelOnSdcard()) {
            callback.onError("חסר מאגר שפה בתיקייה: " + getModelFolderPath());
            return;
        }

        // הקלטה ישירה מהמיקרופון עם זיהוי דיבור ושקט אוטומטי
        isListening = true;
        callback.onStatus("מקליט מהמיקרופון...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                int sampleRate = 16000;
                int minBuf = AudioRecord.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                );
                if (minBuf <= 0) minBuf = 4096;

                AudioRecord recorder = null;
                try {
                    recorder = new AudioRecord(
                            MediaRecorder.AudioSource.MIC,
                            sampleRate,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            minBuf * 2
                    );
                    recorder.startRecording();
                    byte[] buf = new byte[minBuf];
                    long start = System.currentTimeMillis();
                    long lastVoice = start;
                    boolean spoke = false;

                    while (isListening) {
                        int read = recorder.read(buf, 0, buf.length);
                        if (read > 0) {
                            long sum = 0;
                            for (int i = 0; i < read - 1; i += 2) {
                                short s = (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8));
                                sum += Math.abs(s);
                            }
                            double avg = sum / (read / 2.0);
                            long now = System.currentTimeMillis();
                            if (avg > 850) {
                                spoke = true;
                                lastVoice = now;
                            }
                            if ((spoke && now - lastVoice > 2000) || (now - start > 10000)) {
                                isListening = false;
                            }
                        }
                    }
                    callback.onStatus("המאגר זוהה ב-" + getModelFolderPath() + " (ממתין לחיבור מנוע פיענוח)");
                } catch (Exception e) {
                    callback.onError("שגיאת מיקרופון: " + e.getMessage());
                } finally {
                    isListening = false;
                    if (recorder != null) {
                        try {
                            recorder.stop();
                            recorder.release();
                        } catch (Exception ignored) {}
                    }
                }
            }
        }).start();
    }

    public void stopListening() {
        isListening = false;
        if (systemRecognizer != null) {
            try {
                systemRecognizer.stopListening();
            } catch (Exception ignored) {}
        }
    }

    public void destroy() {
        isListening = false;
        if (systemRecognizer != null) {
            try {
                systemRecognizer.destroy();
            } catch (Exception ignored) {}
        }
    }
}

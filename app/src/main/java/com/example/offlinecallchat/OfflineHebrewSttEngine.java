package com.example.offlinecallchat;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Environment;

import java.io.ByteArrayOutputStream;
import java.io.File;

public class OfflineHebrewSttEngine {

    static {
        System.loadLibrary("espeakbridge");
    }

    public interface SttCallback {
        void onStatus(String statusText);
        void onResult(String hebrewText);
        void onError(String errorMsg);
    }

    private native boolean initWhisperNative(String modelPath);
    private native String transcribePcmNative(short[] pcmData);

    private volatile boolean isListening = false;
    private boolean isModelLoaded = false;
    private File modelDir;

    public OfflineHebrewSttEngine(Context context) {
        this.modelDir = new File(Environment.getExternalStorageDirectory(), "hebrew_stt");
        if (!modelDir.exists()) {
            modelDir.mkdirs();
        }
    }

    private File findModelFile() {
        if (modelDir == null || !modelDir.exists()) return null;
        File[] files = modelDir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            String lower = f.getName().toLowerCase();
            if (f.isFile() && (lower.endsWith(".bin") || lower.endsWith(".mp3")) && f.length() > 1000000) {
                return f;
            }
        }
        return null;
    }

    public String getModelFolderPath() {
        return modelDir.getAbsolutePath();
    }

    public void startListening(final SttCallback callback) {
        if (isListening) return;

        isListening = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                if (!isModelLoaded) {
                    File modelFile = findModelFile();
                    if (modelFile == null) {
                        isListening = false;
                        callback.onError("העתק את קובץ המודל לתיקייה: " + getModelFolderPath());
                        return;
                    }
                    callback.onStatus("טוען מודל עברית (" + modelFile.getName() + ")...");
                    isModelLoaded = initWhisperNative(modelFile.getAbsolutePath());
                    if (!isModelLoaded) {
                        isListening = false;
                        callback.onError("שגיאה בטעינת קובץ המודל");
                        return;
                    }
                }

                int sampleRate = 16000;
                int minBuf = AudioRecord.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                );
                if (minBuf <= 0) minBuf = 4096;

                AudioRecord recorder = null;
                ByteArrayOutputStream pcmOut = new ByteArrayOutputStream();

                try {
                    recorder = new AudioRecord(
                            MediaRecorder.AudioSource.MIC,
                            sampleRate,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            minBuf * 2
                    );
                    if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                        throw new Exception("לא ניתן לפתוח מיקרופון");
                    }

                    recorder.startRecording();
                    callback.onStatus("מקשיב (לחץ 'עצור' או המתן לשקט)...");

                    byte[] buf = new byte[minBuf];
                    long start = System.currentTimeMillis();
                    long lastVoice = start;
                    boolean spoke = false;

                    while (isListening) {
                        int read = recorder.read(buf, 0, buf.length);
                        if (read > 0) {
                            pcmOut.write(buf, 0, read);

                            long sum = 0;
                            for (int i = 0; i < read - 1; i += 2) {
                                short s = (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8));
                                sum += Math.abs(s);
                            }
                            double avg = sum / (read / 2.0);
                            long now = System.currentTimeMillis();

                            if (avg > 420) {
                                spoke = true;
                                lastVoice = now;
                            }

                            if ((spoke && now - lastVoice > 2500) || (now - start > 14000)) {
                                isListening = false;
                            }
                        }
                    }

                    byte[] rawBytes = pcmOut.toByteArray();
                    if (rawBytes.length < 6400) {
                        callback.onError("ההקלטה קצרה מדי");
                        return;
                    }

                    callback.onStatus("מפענח עברית אופליין...");
                    short[] samples = new short[rawBytes.length / 2];
                    for (int i = 0; i < samples.length; i++) {
                        samples[i] = (short) ((rawBytes[i * 2] & 0xFF) | (rawBytes[i * 2 + 1] << 8));
                    }

                    String text = transcribePcmNative(samples);
                    if (text != null) {
                        text = text.trim();
                    }

                    if (text != null && !text.isEmpty() && !text.startsWith("[")) {
                        callback.onResult(text);
                    } else {
                        callback.onError("לא זוהה דיבור ברור");
                    }

                } catch (Exception e) {
                    callback.onError("שגיאת זיהוי: " + e.getMessage());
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
    }

    public boolean isListening() {
        return isListening;
    }
}

package com.example.offlinecallchat;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class EspeakNative {

    static {
        System.loadLibrary("espeakbridge");
    }

    private int sampleRate = 22050;
    private boolean isInitialized = false;

    public native int init(String dataPath);
    public native short[] synthesizeHebrew(String text);

    public boolean setup(Context context) {
        File dataDir = new File(context.getFilesDir(), "espeak-ng-data");
        if (!dataDir.exists()) {
            copyAssetFolder(context.getAssets(), "espeak-ng-data", dataDir.getAbsolutePath());
        }
        int rate = init(context.getFilesDir().getAbsolutePath());
        if (rate > 0) {
            sampleRate = rate;
            isInitialized = true;
        }
        return isInitialized;
    }

    public void speak(String hebrewText, int streamType, Runnable onDone) {
        if (!isInitialized) return;

        final short[] pcmData = synthesizeHebrew(hebrewText);
        if (pcmData == null || pcmData.length == 0) {
            if (onDone != null) onDone.run();
            return;
        }

        int bufferSize = pcmData.length * 2;
        AudioTrack track = new AudioTrack(
                streamType,
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
                AudioTrack.MODE_STATIC
        );

        track.write(pcmData, 0, pcmData.length);
        track.play();

        // המתנה לסיום הניגון לפי אורך הדגימות
        long durationMs = (long) ((pcmData.length / (float) sampleRate) * 1000) + 150;
        try {
            Thread.sleep(durationMs);
        } catch (InterruptedException ignored) {}

        track.stop();
        track.release();

        if (onDone != null) onDone.run();
    }

    private void copyAssetFolder(AssetManager assetManager, String fromAssetPath, String toPath) {
        try {
            String[] files = assetManager.list(fromAssetPath);
            new File(toPath).mkdirs();
            if (files == null) return;
            for (String file : files) {
                if (file.contains(".")) {
                    copyAsset(assetManager, fromAssetPath + "/" + file, toPath + "/" + file);
                } else {
                    copyAssetFolder(assetManager, fromAssetPath + "/" + file, toPath + "/" + file);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void copyAsset(AssetManager assetManager, String fromAssetPath, String toPath) throws IOException {
        InputStream in = assetManager.open(fromAssetPath);
        new File(toPath).createNewFile();
        FileOutputStream out = new FileOutputStream(toPath);
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        in.close();
        out.flush();
        out.close();
    }
}

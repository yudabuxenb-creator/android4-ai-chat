package com.example.offlinecallchat;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.AudioFormat;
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
    public native void setRate(int rate);
    public native short[] synthesizeHebrew(String text);

    public boolean setup(Context context) {
        File dataDir = new File(context.getFilesDir(), "espeak-ng-data");
        File phontabFile = new File(dataDir, "phontab");

        if (dataDir.exists() && !phontabFile.isFile()) {
            deleteRecursive(dataDir);
        }

        if (!phontabFile.isFile()) {
            copyAssetFolder(context.getAssets(), "espeak-ng-data", dataDir.getAbsolutePath());
        }

        if (!phontabFile.isFile()) {
            return false;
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

        final short[] rawPcm = synthesizeHebrew(hebrewText);
        if (rawPcm == null || rawPcm.length == 0) {
            if (onDone != null) onDone.run();
            return;
        }

        // חידוד עיצורים (Pre-emphasis) לבהירות גבוהה יותר דרך מיקרופון וקו טלפון
        final short[] pcmData = enhanceConsonants(rawPcm);

        int minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        int bufferSize = Math.max(minBuffer * 2, pcmData.length * 2);

        AudioTrack track = new AudioTrack(
                streamType,
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
                AudioTrack.MODE_STREAM
        );

        track.play();
        track.write(pcmData, 0, pcmData.length);

        long durationMs = (long) ((pcmData.length / (float) sampleRate) * 1000) + 400;
        try {
            Thread.sleep(durationMs);
        } catch (InterruptedException ignored) {}

        track.stop();
        track.release();

        if (onDone != null) onDone.run();
    }

    private short[] enhanceConsonants(short[] input) {
        short[] output = new short[input.length];
        if (input.length == 0) return output;
        output[0] = input[0];
        for (int i = 1; i < input.length; i++) {
            int val = (int) (input[i] - 0.35f * input[i - 1]);
            if (val > 32767) val = 32767;
            if (val < -32768) val = -32768;
            output[i] = (short) val;
        }
        return output;
    }

    private void copyAssetFolder(AssetManager assetManager, String fromAssetPath, String toPath) {
        try {
            String[] children = assetManager.list(fromAssetPath);
            if (children != null && children.length > 0) {
                new File(toPath).mkdirs();
                for (String child : children) {
                    copyAssetFolder(assetManager, fromAssetPath + "/" + child, toPath + "/" + child);
                }
            } else {
                copyAsset(assetManager, fromAssetPath, toPath);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void copyAsset(AssetManager assetManager, String fromAssetPath, String toPath) throws IOException {
        File outFile = new File(toPath);
        if (outFile.getParentFile() != null) {
            outFile.getParentFile().mkdirs();
        }
        InputStream in = assetManager.open(fromAssetPath);
        FileOutputStream out = new FileOutputStream(outFile);
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        in.close();
        out.flush();
        out.close();
    }

    private void deleteRecursive(File fileOrDirectory) {
        if (fileOrDirectory.isDirectory()) {
            File[] children = fileOrDirectory.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        fileOrDirectory.delete();
    }
}

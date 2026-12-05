public void speak(String hebrewText, int streamType, Runnable onDone) {
        if (!isInitialized) return;

        final short[] pcmData = synthesizeHebrew(hebrewText);
        if (pcmData == null || pcmData.length == 0) {
            if (onDone != null) onDone.run();
            return;
        }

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

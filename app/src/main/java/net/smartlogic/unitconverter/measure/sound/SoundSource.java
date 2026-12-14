package net.smartlogic.unitconverter.measure.sound;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

/** Reads 125 ms blocks from the microphone and reports their weighted mean square. Nothing is stored. */
final class SoundSource {
    interface Listener {
        void onBlock(double meanSquare);

        void onUnavailable();
    }

    private static final int BLOCK = SoundMath.SAMPLE_RATE / 8;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context context;
    private final Listener listener;
    private volatile SoundMath.Weighting weighting = SoundMath.Weighting.A;
    private Thread thread;
    private volatile Object session;

    SoundSource(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    void setWeighting(SoundMath.Weighting next) {
        weighting = next;
    }

    /** The caller must already hold RECORD_AUDIO. */
    @SuppressLint("MissingPermission")
    void start() {
        if (session != null) return;
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        boolean raw = "true".equals(audio.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED));
        AudioRecord record;
        try {
            int minimum = AudioRecord.getMinBufferSize(SoundMath.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            record = new AudioRecord(raw ? MediaRecorder.AudioSource.UNPROCESSED
                    : MediaRecorder.AudioSource.VOICE_RECOGNITION, SoundMath.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minimum, BLOCK * 4));
            if (record.getState() != AudioRecord.STATE_INITIALIZED) {
                record.release();
                listener.onUnavailable();
                return;
            }
            record.startRecording();
            if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                record.release();
                listener.onUnavailable();
                return;
            }
        } catch (RuntimeException error) {
            listener.onUnavailable();
            return;
        }
        Object token = new Object();
        session = token;
        AudioRecord opened = record;
        thread = new Thread(() -> read(opened, token), "sound-meter");
        thread.start();
    }

    private void read(AudioRecord record, Object token) {
        short[] buffer = new short[BLOCK];
        SoundMath.Weighting current = null;
        SoundMath.Filter filter = null;
        try {
            while (session == token) {
                int read = record.read(buffer, 0, buffer.length);
                if (read <= 0) {
                    main.post(() -> {
                        if (session != token) return;
                        session = null;
                        listener.onUnavailable();
                    });
                    return;
                }
                if (current != weighting) {
                    current = weighting;
                    filter = new SoundMath.Filter(current);
                }
                double sum = 0;
                for (int i = 0; i < read; i++) {
                    double value = filter.process(buffer[i]);
                    sum += value * value;
                }
                double meanSquare = sum / read;
                main.post(() -> {
                    if (session == token) listener.onBlock(meanSquare);
                });
            }
        } finally {
            record.release();
        }
    }

    void stop() {
        session = null;
        if (thread == null) return;
        try {
            // Let the microphone be released before a quick restart.
            thread.join(300);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
        thread = null;
    }
}

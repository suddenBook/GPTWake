package com.desmond.gptwake;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * Optional "heard you" cue, given the moment a wake phrase is accepted and before the microphone
 * is handed to ChatGPT. Both the tone and the vibration are off by default (see {@link Prefs}).
 * The tone is synthesized (no asset) and ends in about 0.3 s, well before ChatGPT opens its
 * microphone, so ChatGPT does not pick it up.
 */
public final class WakeFeedback {
    private static final int RATE = 44100;
    /** Two short pulses, echoing the two notes of the tone. */
    private static final long[] PULSES = {0, 40, 70, 40};
    private static volatile short[] pcm;

    public static void onWakeAccepted(Context c) {
        if (Prefs.wakeSound(c)) playTone();
        if (Prefs.wakeVibrate(c)) vibrate(c);
    }

    /** False on devices without a vibrator (most tablets), where the option is hidden. */
    public static boolean canVibrate(Context c) {
        Vibrator v = vibrator(c);
        return v != null && v.hasVibrator();
    }

    private static Vibrator vibrator(Context c) {
        VibratorManager manager = c.getSystemService(VibratorManager.class);
        return manager == null ? null : manager.getDefaultVibrator();
    }

    private static void vibrate(Context c) {
        try {
            Vibrator v = vibrator(c);
            if (v == null || !v.hasVibrator()) return;
            VibrationEffect effect = VibrationEffect.createWaveform(PULSES, -1);
            // Notification usage: follows the phone's own rules, e.g. no vibration in silent mode.
            if (Build.VERSION.SDK_INT >= 33) {
                v.vibrate(effect,
                        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_NOTIFICATION));
            } else {
                v.vibrate(effect, new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION).build());
            }
            L.i("WAKE_VIBRATED");
        } catch (Throwable t) {
            L.e("WAKE_VIBRATE_FAIL", t);
        }
    }

    private static void playTone() {
        new Thread(() -> {
            AudioTrack track = null;
            try {
                short[] data = pcm();
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build())
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(data.length * 2)
                        .build();
                track.write(data, 0, data.length);
                track.play();
                Thread.sleep(data.length * 1000L / RATE + 50);
                L.i("WAKE_TONE_PLAYED");
            } catch (Throwable t) {
                L.e("WAKE_TONE_FAIL", t);
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Throwable ignored) { }
                    track.release();
                }
            }
        }, "wake-tone").start();
    }

    private static short[] pcm() {
        short[] cached = pcm;
        if (cached != null) return cached;
        // {frequency Hz, start s, length s}: E6 then A6, each with a 5 ms attack and soft decay.
        double[][] notes = {{1318.5, 0.0, 0.16}, {1760.0, 0.09, 0.22}};
        int total = (int) (RATE * 0.32);
        float[] mix = new float[total];
        for (double[] n : notes) {
            int start = (int) (n[1] * RATE);
            int len = (int) (n[2] * RATE);
            for (int i = 0; i < len && start + i < total; i++) {
                double t = i / (double) RATE;
                double env = Math.min(1.0, t / 0.005) * Math.exp(-t * 18);
                mix[start + i] += (float) (0.35 * env * (Math.sin(2 * Math.PI * n[0] * t)
                        + 0.25 * Math.sin(2 * Math.PI * 2 * n[0] * t)));
            }
        }
        short[] out = new short[total];
        for (int i = 0; i < total; i++) {
            out[i] = (short) Math.max(-32767, Math.min(32767, mix[i] * 32767 * 0.8));
        }
        pcm = out;
        return out;
    }

    private WakeFeedback() {}
}

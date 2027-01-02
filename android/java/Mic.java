package xyz.sdxrnx.bloodasr;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

/** The microphone. It is open only between `open` and `close`. */
final class Mic {
    interface Listener { void loud(float level); void sound(short[] some); void ended(); }

    private final Handler screen = new Handler(Looper.getMainLooper());
    private volatile boolean on;

    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED; }

    /** False if the microphone cannot be had. `sound` is called on another thread, the rest on the main one. */
    boolean open(Listener l) {
        int least = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord r;
        try { r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(least, 32000)); }
        catch (SecurityException | IllegalArgumentException e) { return false; }
        if (r.getState() != AudioRecord.STATE_INITIALIZED) { r.release(); return false; }
        r.startRecording();
        if (r.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { r.release(); return false; }
        on = true;
        new Thread(() -> {
            // the wave moves 16 times a second, the engine gets its sound 4 times a second
            short[] part = new short[1000], some = new short[4000];
            int at = 0;
            while (on) {
                int n = r.read(part, 0, part.length);
                if (n <= 0) break;
                double sum = 0;
                for (int i = 0; i < n; i++) sum += (double) part[i] * part[i];
                float level = (float) Math.min(1, Math.sqrt(Math.sqrt(sum / n) / 32768) * 2.2);
                screen.post(() -> { if (on) l.loud(level); });
                if (at + n > some.length) { l.sound(java.util.Arrays.copyOf(some, at)); at = 0; }
                System.arraycopy(part, 0, some, at, n);
                at += n;
            }
            l.sound(java.util.Arrays.copyOf(some, at));
            on = false;
            r.stop();
            r.release();
            screen.post(l::ended);
        }, "microphone").start();
        return true;
    }

    /** What was said until now still comes, and then `ended`. */
    void close() { on = false; }
}

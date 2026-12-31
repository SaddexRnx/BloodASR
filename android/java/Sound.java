package xyz.sdxrnx.bloodasr;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/** Recordings: reading any that the phone can play, and keeping them as plain sound to play again. */
final class Sound {
    interface Out { /** False to stop. */ boolean take(short[] some, int n) throws IOException; }

    private Sound() {}

    /** Reads the sound of a recording or a video as 16,000 samples a second. */
    static void read(Context c, Uri from, Out out) throws IOException {
        MediaExtractor in = new MediaExtractor();
        MediaCodec codec = null;
        try {
            in.setDataSource(c, from, null);
            MediaFormat kind = null;
            for (int i = 0; i < in.getTrackCount() && kind == null; i++) {
                MediaFormat f = in.getTrackFormat(i);
                if (f.getString(MediaFormat.KEY_MIME).startsWith("audio/")) { kind = f; in.selectTrack(i); }
            }
            if (kind == null) throw new IOException("no sound");
            codec = MediaCodec.createDecoderByType(kind.getString(MediaFormat.KEY_MIME));
            codec.configure(kind, null, null, 0);
            codec.start();
            MediaCodec.BufferInfo about = new MediaCodec.BufferInfo();
            Rate rate = new Rate(kind.getInteger(MediaFormat.KEY_SAMPLE_RATE), out);
            int channels = kind.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean floats = false, allIn = false;
            while (true) {
                if (!allIn) {
                    int i = codec.dequeueInputBuffer(5000);
                    if (i >= 0) {
                        int n = in.readSampleData(codec.getInputBuffer(i), 0);
                        allIn = n < 0;
                        codec.queueInputBuffer(i, 0, Math.max(n, 0), Math.max(in.getSampleTime(), 0), allIn ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                        in.advance();
                    }
                }
                int o = codec.dequeueOutputBuffer(about, 5000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat f = codec.getOutputFormat();
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    rate = new Rate(f.getInteger(MediaFormat.KEY_SAMPLE_RATE), out);
                    floats = f.containsKey(MediaFormat.KEY_PCM_ENCODING) && f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT;
                }
                if (o < 0) continue;
                ByteBuffer b = codec.getOutputBuffer(o).order(ByteOrder.nativeOrder());
                b.position(about.offset).limit(about.offset + about.size);
                float[] one = new float[about.size / (floats ? 4 : 2) / channels];
                ShortBuffer s = b.asShortBuffer();
                java.nio.FloatBuffer f = b.asFloatBuffer();
                for (int i = 0; i < one.length; i++) {
                    float sum = 0;
                    for (int k = 0; k < channels; k++) sum += floats ? f.get() * 32767 : s.get();
                    one[i] = sum / channels;
                }
                codec.releaseOutputBuffer(o, false);
                boolean over = (about.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                if (!rate.add(one, over) || over) return;
            }
        } catch (IllegalStateException | IllegalArgumentException | SecurityException | NullPointerException e) { throw new IOException(e); }
        finally { if (codec != null) codec.release(); in.release(); }
    }

    /** Brings sound to 16,000 samples a second. What is too high to be kept is taken out first. */
    private static final class Rate {
        private static final int STEPS = 256;
        private final double step;
        private final int reach;
        private final float[][] weights;
        private final Out out;
        private float[] have;
        private double at;

        Rate(int from, Out out) {
            this.out = out;
            step = from / 16000.0;
            double wide = Math.max(1, step);
            reach = (int) Math.ceil(12 * wide);
            weights = new float[STEPS + 1][2 * reach];
            for (int p = 0; p <= STEPS; p++) {
                double sum = 0;
                for (int i = 0; i < 2 * reach; i++) {
                    double x = (i - reach + 1 - (double) p / STEPS) / wide, y = Math.PI * x * 0.94;
                    double w = Math.abs(x) >= 12 ? 0 : (y == 0 ? 1 : Math.sin(y) / y) * (0.5 + 0.5 * Math.cos(Math.PI * x / 12));
                    weights[p][i] = (float) w;
                    sum += w;
                }
                for (int i = 0; i < 2 * reach; i++) weights[p][i] /= (float) sum;
            }
            have = new float[reach];
            at = reach;
        }

        boolean add(float[] more, boolean over) throws IOException {
            float[] all = java.util.Arrays.copyOf(have, have.length + more.length + (over ? reach : 0));
            System.arraycopy(more, 0, all, have.length, more.length);
            short[] made = new short[(int) (all.length / step) + 2];
            int n = 0;
            for (; at + reach < all.length; at += step) {
                int whole = (int) at;
                float[] w = weights[(int) Math.round((at - whole) * STEPS)];
                float sum = 0;
                for (int i = 0; i < w.length; i++) sum += w[i] * all[whole - reach + 1 + i];
                made[n++] = (short) Math.max(-32768, Math.min(32767, Math.round(sum)));
            }
            int done = Math.max(0, Math.min((int) at - reach, all.length));
            have = java.util.Arrays.copyOfRange(all, done, all.length);
            at -= done;
            return out.take(made, n);
        }
    }

    /** Plain sound in a WAV file. The size is filled in at the end. */
    static final class Keep {
        private final File file;
        private final BufferedOutputStream to;
        private int n;

        Keep(File file) throws IOException { this.file = file; to = new BufferedOutputStream(new FileOutputStream(file), 1 << 16); to.write(new byte[44]); }

        synchronized void add(short[] some, int count) throws IOException {
            for (int i = 0; i < count; i++) { to.write(some[i]); to.write(some[i] >> 8); }
            n += count;
        }

        synchronized void close() throws IOException {
            to.close();
            ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
            h.put("RIFF".getBytes()).putInt(36 + 2 * n).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1);
            h.putInt(16000).putInt(32000).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(2 * n);
            try (RandomAccessFile f = new RandomAccessFile(file, "rw")) { f.write(h.array()); }
        }
    }

    /** How loud a kept recording is in each of `parts` pieces, from 0 to 1. */
    static float[] shape(File file, int parts) {
        float[] all = new float[parts];
        try (RandomAccessFile f = new RandomAccessFile(file, "r")) {
            long size = f.length() - 44;
            byte[] some = new byte[2048];
            float top = 0.02f;
            for (int i = 0; i < parts; i++) {
                f.seek(44 + size * i / parts / 2 * 2);
                int n = Math.max(0, f.read(some)) / 2;
                double sum = 0;
                for (int k = 0; k < n; k++) { int v = (short) (some[2 * k] & 255 | some[2 * k + 1] << 8); sum += (double) v * v; }
                all[i] = n == 0 ? 0 : (float) Math.sqrt(Math.sqrt(sum / n) / 32768);
                top = Math.max(top, all[i]);
            }
            for (int i = 0; i < parts; i++) all[i] /= top;
        } catch (IOException e) { /* a flat line then */ }
        return all;
    }
}

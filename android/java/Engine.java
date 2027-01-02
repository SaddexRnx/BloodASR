package xyz.sdxrnx.bloodasr;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The engine, on a thread of its own so that nothing on the screen ever waits for it. It is written in Blood.
 * It serves one listener at a time: the keyboard or the app.
 */
final class Engine {
    static {
        // as many threads as there are quick cores: with the slow ones all would wait for the slowest
        try { android.system.Os.setenv("BLOOD_THREADS", "" + quickCores(), true); } catch (android.system.ErrnoException e) { /* it takes all cores then */ }
        System.loadLibrary(adds4() ? "bloodasr4" : "bloodasr");
    }

    /** Whether the processor adds four products at once, which is four times quicker. Phones since about 2018 do. */
    private static boolean adds4() {
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("/proc/cpuinfo"))) {
            for (String l; (l = r.readLine()) != null; ) if (l.startsWith("Features")) return (l + " ").contains(" asimddp ");
        } catch (java.io.IOException e) { /* the other one runs everywhere */ }
        return false;
    }

    private static int quickCores() {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < Runtime.getRuntime().availableProcessors(); i++) {
            try (java.util.Scanner s = new java.util.Scanner(new java.io.File("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq"))) { all.add(s.nextInt()); }
            catch (java.io.IOException | java.util.NoSuchElementException e) { /* not told */ }
        }
        if (all.isEmpty()) return Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        int most = java.util.Collections.max(all), n = 0;
        for (int f : all) if (f >= most * 0.7) n++;
        return Math.max(2, Math.min(4, n));
    }

    private static native int prepare(String folder, int size);
    private static native long open(String folder, int size);
    private static native void begin(long desk, boolean live, boolean tidy);
    private static native void words(long desk, byte[] told);
    /** what: 0 more will come, 1 the same from a microphone, 2 that was all. */
    private static native byte[] hear(long desk, short[] sound, int what);
    private static native byte[] which(long desk, String folder, short[] sound, String among, float least);
    private static native byte[] fit(long desk, short[] sound);

    /** What was heard so far. `open` may still change, except for its first `steady` letters. */
    interface Listener { void heard(List<Word> words, String open, int steady, boolean over); void failed(); }

    private static final Handler screen = new Handler(Looper.getMainLooper());
    private static final Handler own;
    static {
        HandlerThread t = new HandlerThread("engine", android.os.Process.THREAD_PRIORITY_DISPLAY);
        t.start();
        own = new Handler(t.getLooper());
    }
    private static final Map<String, Long> desks = new HashMap<>();
    /** The newest one is served, and older ones hear no more. */
    private static volatile Engine now;

    private final Context c;
    private final Listener listener;
    private final boolean live;
    private final List<String> among = new ArrayList<>();
    private final List<short[]> waiting = new ArrayList<>();
    private boolean atWork, last;

    // from here on for the engine's thread only
    private final List<Word> words = new ArrayList<>();
    private String language, open = "";
    private long desk;
    private int base;
    /** Samples that came, and those that the language in use has heard. What it missed is added to its times. */
    private long came, fed;
    /** The sound since the last pause, the words before it, and whether its language is still to be found out. */
    private final List<short[]> phrase = new ArrayList<>();
    private int phraseBase;
    private boolean deciding;
    private float asked;
    /** The last seconds. In the last two one notices that somebody went on in another language without a pause. */
    private short[] recent = new short[0];
    private static final int WINDOW = 32000, RECENT = 3 * WINDOW;
    private long looked, checked;

    /** Begins to listen: `live` to a microphone, otherwise to a recording. */
    Engine(Context context, boolean live, Listener listener) {
        c = context.getApplicationContext();
        this.live = live;
        this.listener = listener;
        now = this;
        String chosen = Languages.chosen(c);
        if (chosen.isEmpty() && Languages.finderIsHere(c)) among.addAll(Languages.here(c));
        language = chosen.isEmpty() ? c.getSharedPreferences("choice", 0).getString("last", "") : chosen;
        if (!Languages.here(c).contains(language)) language = Languages.here(c).isEmpty() ? "" : Languages.here(c).get(0);
        own.post(() -> {
            desk = desk(language);
            if (desk == 0) { fail(); return; }
            for (String l : among) desk(l);
            words(desk, Languages.mine(c).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            begin(desk, live, live && Languages.is(c, "tidy", true));
            deciding = among.size() > 1;
        });
    }

    static boolean prepareNow(String folder, int size) {
        FutureTask<Boolean> task = new FutureTask<>(() -> prepare(folder, size) != 0);
        own.post(task);
        try { return task.get(); } catch (Exception e) { return false; }
    }

    private long desk(String code) {
        Long d = desks.get(code);
        if (d == null) {
            java.io.File ready = new java.io.File(Languages.folder(c, code), "ready1");
            d = ready.exists() ? open(Languages.folder(c, code).getPath(), (int) ready.length()) : 0;
            if (d != 0) desks.put(code, d);
        }
        return d;
    }

    /** Takes in sound, 16,000 samples a second. */
    void sound(short[] some, boolean over) {
        synchronized (waiting) {
            waiting.add(some);
            last |= over;
            if (atWork) return;
            atWork = true;
        }
        own.post(this::work);
    }

    /** Whether all the sound handed in has been heard. */
    boolean caughtUp() { synchronized (waiting) { return !atWork; } }
    void leave() { if (now == this) now = null; }

    /** Everything that came while the engine was at work is heard in one go. */
    private void work() {
        short[] sound;
        boolean over;
        synchronized (waiting) {
            if (waiting.isEmpty() || now != this || desk == 0) { atWork = false; waiting.clear(); return; }
            sound = join(waiting);
            waiting.clear();
            over = last;
        }
        came += sound.length;
        try {
            boolean many = among.size() > 1;
            String before = open;
            if (many) phrase.add(sound);
            if (live) { List<short[]> two = new ArrayList<>(); two.add(recent); two.add(sound); recent = end(join(two), RECENT); }
            if (deciding) {
                if (!decide(over) && !over) { next(); return; }
                deciding = false;
                checked = came;
                asked = 0;
                sound = join(phrase);
            } else if (many && live && changed(sound, over)) { before = ""; sound = recent; phrase.clear(); phrase.add(sound); phraseBase = words.size(); checked = came; }
            if (!write(sound, over ? 2 : live ? 1 : 0)) { fail(); return; }
            // after a pause the next sentence may be in another language
            if (many && live && (over || open.isEmpty() && words.size() > phraseBase)) {
                putRight(true);
                phrase.clear();
                phraseBase = words.size();
                deciding = true;
            } else if (many && live && came - checked >= 11200 && (size(phrase) < 4 * 16000 || open.isEmpty())) {
                // a wrong start shows soon: a language that does not fit often finds no words at all
                checked = came;
                if (putRight(false)) before = "";
            } else if (many && size(phrase) > 20 * 16000) { short[] rest = end(join(phrase), 20 * 16000); phrase.clear(); phrase.add(rest); }
            int steady = same(before, open);
            List<Word> all = new ArrayList<>(words);
            String may = open;
            screen.post(() -> { if (now == this) listener.heard(all, may, steady, over); });
        } catch (JSONException e) { fail(); return; }
        next();
    }

    /** Gives sound to the language in use, and puts its answer in `words` and `open`. */
    private boolean write(short[] sound, int what) throws JSONException {
        fed += sound.length;
        double missed = (came - fed) / 16000.0;
        byte[] text = hear(desk, sound, what);
        if (text == null) return false;
        JSONObject heard = new JSONObject(new String(text, StandardCharsets.UTF_8));
        JSONArray more = heard.getJSONArray("words");
        if (more.length() > 0) {
            int from = base + heard.getInt("from");
            while (words.size() > from) words.remove(words.size() - 1);
            for (int i = 0; i < more.length(); i++) { JSONArray w = more.getJSONArray(i); words.add(new Word(w.getString(0), w.getDouble(1) + missed, w.getDouble(2) + missed)); }
        }
        open = heard.getString("open");
        return true;
    }

    /** Turns to another language if the last two seconds are surely in it. They are written once more then. */
    private boolean changed(short[] sound, boolean over) throws JSONException {
        // a shorter phrase is looked at as a whole, by `putRight`
        int size = Math.min(size(phrase), recent.length);
        if (size < 2 * WINDOW || came - looked < 11200 && !over) return false;
        looked = came;
        String[] said = ask(end(recent, WINDOW), 1.2f);
        if (said.length < 3 || said[2].equals(language) || Float.parseFloat(said[1]) < 0.9f) return false;
        // it may have begun earlier: back to where the sound was in another language
        int back = WINDOW;
        for (; back + 24000 <= size; back += 24000) {
            String[] then = ask(java.util.Arrays.copyOfRange(recent, recent.length - back - 24000, recent.length - back), 0.5f);
            if (then.length < 3 || !then[2].equals(said[2])) break;
        }
        recent = end(recent, back);
        double from = (came - back) / 16000.0;
        // the old language says its last words, up to there
        write(sound, 2);
        while (words.size() > base && (words.get(words.size() - 1).from + words.get(words.size() - 1).to) / 2 > from) words.remove(words.size() - 1);
        turnTo(said[2]);
        return true;
    }

    private void turnTo(String code) {
        language = code;
        c.getSharedPreferences("choice", 0).edit().putString("last", language).apply();
        desk = desk(language);
        words(desk, Languages.mine(c).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        begin(desk, live, live && Languages.is(c, "tidy", true));
        base = words.size();
        fed = 0;
    }

    /** Seconds of speech in the sound, and if there are at least that many: how sure, and which language. */
    private String[] ask(short[] sound, float least) {
        byte[] text = which(desk, Languages.folder(c).getPath(), sound, String.join(",", among), least);
        return text == null ? new String[] {"0", "0"} : new String(text, StandardCharsets.UTF_8).split(" ");
    }

    private void next() {
        synchronized (waiting) {
            atWork = !waiting.isEmpty();
            if (atWork) own.post(this::work);
        }
    }

    private void fail() { screen.post(() -> { if (now == this) { now = null; listener.failed(); } }); }

    /** Finds out in which language the phrase begins. False if there is not enough of it yet. */
    private boolean decide(boolean over) {
        short[] sound = join(phrase);
        String[] said = ask(sound, 0.25f);
        float seconds = Float.parseFloat(said[0]);
        if (said.length < 3) {
            // nobody speaks: only the last second is worth keeping
            if (seconds == 0 && live) { phrase.clear(); phrase.add(end(sound, 16000)); }
            return false;
        }
        // a short phrase is judged when no more of it comes
        boolean more = live && seconds < 1 && seconds > asked + 0.05f;
        asked = seconds;
        if (more && !over) return false;
        String best = best(said, sound, 0);
        if (!best.equals(language)) turnTo(best);
        return true;
    }

    /** Hears the phrase again to see if its language was right. If not, it is written in the right one: true then. */
    private boolean putRight(boolean whole) throws JSONException {
        short[] sound = join(phrase);
        if (sound.length > 10 * 16000) return false;
        String[] said = ask(sound, 0.25f);
        if (said.length < 3) return false;
        String best = best(said, sound, whole ? 1 : 2);
        if (best.equals(language)) return false;
        while (words.size() > phraseBase) words.remove(words.size() - 1);
        turnTo(best);
        write(sound, whole ? 2 : 1);
        return true;
    }

    /**
     * The language that fits the sound best. The finder alone is often wrong about a second of speech. So each
     * likely language writes it down too: one that does not fit finds few words, or is not sure of them.
     * Another one than now has to be better by `least`.
     */
    private String best(String[] said, short[] sound, double least) {
        String best = language;
        double most = Double.NEGATIVE_INFINITY;
        for (int i = 1; i + 1 < said.length && (i < 9 || said[i + 1].equals(language)); i += 2) {
            long d = desk(said[i + 1]);
            byte[] text = d == 0 ? null : fit(d, sound);
            if (text == null) continue;
            String[] f = new String(text, StandardCharsets.UTF_8).split(" ");
            double value = Double.parseDouble(f[1]) + 0.7 * Double.parseDouble(f[0]) + 2 * Math.log(Double.parseDouble(said[i]) + 0.001) + (said[i + 1].equals(language) ? least : 0);
            if (value > most) { most = value; best = said[i + 1]; }
        }
        return best;
    }

    private static int size(List<short[]> list) { int n = 0; for (short[] s : list) n += s.length; return n; }

    /** How many letters of the open words, in whole words, are the same as the last time. */
    private static int same(String old, String now) {
        int i = 0, whole = 0;
        while (i < old.length() && i < now.length() && old.charAt(i) == now.charAt(i)) if (now.charAt(i++) == ' ') whole = i;
        return i == now.length() && i == old.length() ? i : whole;
    }

    private static short[] end(short[] sound, int most) { return sound.length <= most ? sound : java.util.Arrays.copyOfRange(sound, sound.length - most, sound.length); }

    static short[] join(List<short[]> list) {
        int size = 0;
        for (short[] s : list) size += s.length;
        short[] all = new short[size];
        size = 0;
        for (short[] s : list) { System.arraycopy(s, 0, all, size, s.length); size += s.length; }
        return all;
    }

    /** A language that is taken off the phone is let go of. */
    static void forget(String code) { own.post(() -> desks.remove(code)); }
}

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
    /** what: 0 more will come, 1 the same from a microphone, 2 that was all. */
    private static native byte[] hear(long desk, short[] sound, int what);
    private static native byte[] which(long desk, String folder, short[] sound, String among, float least);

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
    /** While it is not known which language is spoken: the sound since then, and how much speech was asked about. */
    private List<short[]> held;
    private float asked;
    /** The last two seconds, to notice when somebody goes on in another language without a pause. */
    private short[] recent = new short[0];
    private static final int WINDOW = 32000;
    private long looked;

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
            begin(desk, live, live && Languages.is(c, "tidy", true));
            if (among.size() > 1) held = new ArrayList<>();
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
            if (held != null) {
                held.add(sound);
                if (!follow(over) && !over) { next(); return; }
                sound = join(held);
                held = null;
                asked = 0;
            }
            if (live) { List<short[]> two = new ArrayList<>(); two.add(recent); two.add(sound); recent = end(join(two), WINDOW); }
            String before = open;
            int had = words.size();
            if (changed(sound, over)) { before = ""; sound = recent; }
            if (!write(sound, over ? 2 : live ? 1 : 0)) { fail(); return; }
            int steady = same(before, open);
            // after a pause the next sentence may be in another language
            if (live && among.size() > 1 && words.size() > had && open.isEmpty() && !over) held = new ArrayList<>();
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
        if (!live || among.size() < 2 || recent.length < WINDOW || came - looked < 11200 && !over) return false;
        looked = came;
        String[] said = ask(recent, 1.2f);
        if (said.length < 3 || said[2].equals(language) || Float.parseFloat(said[1]) < 0.9f) return false;
        double from = (came - WINDOW) / 16000.0;
        // the old language says its last words; those from the last two seconds were not in it
        write(sound, 2);
        while (words.size() > base && (words.get(words.size() - 1).from + words.get(words.size() - 1).to) / 2 > from) words.remove(words.size() - 1);
        turnTo(said[2]);
        return true;
    }

    private void turnTo(String code) {
        language = code;
        c.getSharedPreferences("choice", 0).edit().putString("last", language).apply();
        desk = desk(language);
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

    /** Asks which language is in the held sound, and turns to it. False if it takes more speech to tell. */
    private boolean follow(boolean over) {
        short[] sound = join(held);
        String[] said = ask(sound, over ? 0 : live ? 1 : asked > 0 ? 3 : 1.5f);
        float seconds = Float.parseFloat(said[0]), share = Float.parseFloat(said[1]);
        if (said.length < 3) {
            // nobody speaks: only the last second is worth keeping
            if (seconds == 0 && live) { held.clear(); held.add(end(sound, 16000)); }
            return false;
        }
        // while somebody speaks the best guess is enough to begin with: `changed` puts it right
        if (!live && share < 0.9 && !over && seconds < 3) { asked = seconds; return false; }
        if (!said[2].equals(language) && share >= (live ? 0.6 : 0.7)) {
            // what was written stays; the other language begins with the sound that is held
            turnTo(said[2]);
            held.add(0, end(recent, 16000));
        }
        return true;
    }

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

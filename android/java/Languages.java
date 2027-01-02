package xyz.sdxrnx.bloodasr;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The languages: which there are, which are on this phone, and getting one. */
final class Languages {
    static final class Language {
        final String code, name, own, hash;
        final int size;
        Language(String code, String name, String own, int size, String hash) { this.code = code; this.name = name; this.own = own; this.size = size; this.hash = hash; }
    }

    interface Share { void of(float share); }

    /** What tells languages apart. */
    private static final Language FINDER = new Language("finder", "", "", 4443098, "fd4535843d26625a3267b5ca269e145007c62188da718672930bb409653e64bc");
    private static final String FROM = "https://bloodasr.sdxrnx.xyz/languages/";

    private Languages() {}

    static Language of(String code) {
        for (Language l : LanguageList.ALL) if (l.code.equals(code)) return l;
        return null;
    }

    static File folder(Context c) { return new File(c.getFilesDir(), "languages"); }
    static File folder(Context c, String code) { return new File(folder(c), code); }

    /** Written last, so a language is only used once all of it is there. */
    static File whole(Context c, String code) { return new File(folder(c, code), "whole"); }

    static List<String> here(Context c) {
        List<String> all = new ArrayList<>();
        for (Language l : LanguageList.ALL) if (whole(c, l.code).exists()) all.add(l.code);
        return all;
    }

    private static SharedPreferences choice(Context c) { return c.getSharedPreferences("choice", 0); }

    /** The one language in use, or "" for finding out by itself. */
    static String chosen(Context c) {
        List<String> here = here(c);
        String now = choice(c).getString("language", null);
        if (now == null) now = here.size() > 1 ? "" : Locale.getDefault().getLanguage();
        if (now.isEmpty()) { if (here.size() > 1) return now; } else if (here.contains(now)) return now;
        return here.isEmpty() ? "en" : here.get(0);
    }

    static void choose(Context c, String code) { choice(c).edit().putString("language", code).apply(); }
    static boolean is(Context c, String what, boolean usual) { return choice(c).getBoolean(what, usual); }
    static void set(Context c, String what, boolean on) { choice(c).edit().putBoolean(what, on).apply(); }

    /** Words somebody told the app, one in each line. */
    static String mine(Context c) { return choice(c).getString("mine", ""); }
    static void tell(Context c, String words) { choice(c).edit().putString("mine", words).apply(); }

    static String title(Context c) { String now = chosen(c); return now.isEmpty() ? "Automatic" : of(now).own; }

    /** Fetches a language and lays it out for use. Takes a while: not for the main thread. */
    static void get(Context c, String code, Share share) throws IOException {
        Language l = of(code);
        File folder = folder(c, code), small = new File(folder, "small");
        folder.mkdirs();
        try {
            fetch(l, small, share);
            if (!Engine.prepareNow(folder.getPath(), l.size)) throw new IOException("damaged");
            if (!whole(c, code).createNewFile() && !whole(c, code).exists()) throw new IOException("no room");
        } catch (IOException e) { remove(c, code); throw e; } finally { small.delete(); }
        File finder = new File(folder(c), "finder");
        if (here(c).size() > 1 && finder.length() != FINDER.size) fetch(FINDER, finder, s -> {});
    }

    static boolean finderIsHere(Context c) { return new File(folder(c), "finder").length() == FINDER.size; }

    static void remove(Context c, String code) {
        whole(c, code).delete();
        File[] files = folder(c, code).listFiles();
        if (files != null) for (File f : files) f.delete();
        folder(c, code).delete();
    }

    /** Not one byte may be different from what was published. */
    private static void fetch(Language l, File to, Share share) throws IOException {
        File part = new File(to.getPath() + ".part");
        HttpURLConnection line = (HttpURLConnection) new URL(FROM + l.code).openConnection();
        line.setConnectTimeout(20000);
        line.setReadTimeout(30000);
        try (InputStream in = line.getInputStream(); FileOutputStream out = new FileOutputStream(part)) {
            MessageDigest sum = MessageDigest.getInstance("SHA-256");
            byte[] some = new byte[1 << 16];
            int at = 0;
            for (int n; (n = in.read(some)) > 0; ) {
                at += n;
                if (at > l.size) break;
                out.write(some, 0, n);
                sum.update(some, 0, n);
                share.of((float) at / l.size);
            }
            StringBuilder hash = new StringBuilder();
            for (byte b : sum.digest()) hash.append(String.format("%02x", b));
            if (at != l.size || !hash.toString().equals(l.hash)) throw new IOException("not whole");
            if (!part.renameTo(to)) throw new IOException("no room");
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); } finally { line.disconnect(); part.delete(); }
    }
}

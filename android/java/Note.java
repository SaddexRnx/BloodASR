package xyz.sdxrnx.bloodasr;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A text that was written down. Each is a file of its own on this phone. */
final class Note {
    long when = System.currentTimeMillis();
    String title = "";
    double seconds;
    List<Word> words = new ArrayList<>();

    private static File file(Context c, long when) { return new File(new File(c.getFilesDir(), "notes"), when + ".json"); }

    /** The sound. The phone may clear it away when it needs the room. */
    File sound(Context c) { File f = new File(c.getCacheDir(), "sound"); f.mkdirs(); return new File(f, when + ".wav"); }

    String text() {
        StringBuilder out = new StringBuilder();
        for (List<Word> p : Word.paragraphs(words)) out.append(out.length() > 0 ? "\n\n" : "").append(Word.join(p));
        return out.toString();
    }

    String name() {
        if (!title.isEmpty()) return title;
        if (words.isEmpty()) return "";
        // only the first paragraph: the next one may be in another language
        List<Word> first = Word.paragraphs(words).get(0);
        String all = Word.join(first.subList(0, Math.min(first.size(), 7)));
        return all.length() > 40 ? all.substring(0, 40).trim() + "…" : all;
    }

    void save(Context c) {
        try {
            JSONArray all = new JSONArray();
            for (Word w : words) all.put(new JSONArray().put(w.text).put(w.from).put(w.to));
            String text = new JSONObject().put("title", title).put("seconds", seconds).put("words", all).toString();
            File f = file(c, when), part = new File(f.getPath() + ".part");
            f.getParentFile().mkdirs();
            try (FileOutputStream out = new FileOutputStream(part)) { out.write(text.getBytes(StandardCharsets.UTF_8)); }
            part.renameTo(f);
        } catch (IOException | JSONException e) { android.util.Log.w("BloodASR", "A text could not be kept", e); }
    }

    void delete(Context c) { file(c, when).delete(); sound(c).delete(); }

    /** All of them, the newest first. */
    static List<Note> all(Context c) {
        List<Note> all = new ArrayList<>();
        File[] files = new File(c.getFilesDir(), "notes").listFiles((d, n) -> n.endsWith(".json"));
        if (files != null) for (File f : files) {
            try {
                JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                Note n = new Note();
                n.when = Long.parseLong(f.getName().replace(".json", ""));
                n.title = o.getString("title");
                n.seconds = o.getDouble("seconds");
                JSONArray w = o.getJSONArray("words");
                for (int i = 0; i < w.length(); i++) { JSONArray x = w.getJSONArray(i); n.words.add(new Word(x.getString(0), x.getDouble(1), x.getDouble(2))); }
                all.add(n);
            } catch (IOException | JSONException | NumberFormatException e) { android.util.Log.w("BloodASR", "A text could not be read", e); }
        }
        all.sort((a, b) -> Long.compare(b.when, a.when));
        return all;
    }
}

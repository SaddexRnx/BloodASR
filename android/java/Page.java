package xyz.sdxrnx.bloodasr;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaPlayer;
import android.net.Uri;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** One text: while it is written, and after that to play, correct, copy and share. */
final class Page implements Mic.Listener, Engine.Listener {
    private final Home home;
    private final Look look;
    private final Note note;
    private LinearLayout all, tools, texts, controls;
    private TextView name, about, time;
    private FrameLayout bottom;
    private ScrollView scroll;
    private Wave wave;
    private ImageView play;

    private Mic mic;
    private Engine engine;
    private volatile Sound.Keep keep;
    private volatile boolean reading, gone;
    private volatile double read;
    private String open = "";
    private int steady, shown;
    private boolean live;
    private MediaPlayer player;
    private boolean editing;

    Page(Home home, Note note) { this.home = home; look = home.look; this.note = note; }

    View view() {
        all = look.column();
        LinearLayout top = look.row();
        top.addView(look.icon(R.drawable.back, "Back", look.ground, 22, home::onBackPressed), look.at(44, 44, 0, 0, 0, 0, 0));
        top.addView(new View(home), look.at(0.1f, 1, 1, 0, 0, 0, 0));
        tools = look.row();
        ImageView copy = look.icon(R.drawable.copy, "Copy", look.ground, 22, () -> {});
        copy.setOnClickListener(v -> { home.copy(note.text()); copy.setImageResource(R.drawable.done); copy.announceForAccessibility("Copied"); home.later.postDelayed(() -> copy.setImageResource(R.drawable.copy), 1400); });
        ImageView edit = look.icon(R.drawable.edit, "Correct the text", look.ground, 22, () -> {});
        edit.setOnClickListener(v -> { edit(); edit.setImageResource(editing ? R.drawable.done : R.drawable.edit); });
        tools.addView(copy, look.at(44, 44, 0, 0, 0, 0, 0));
        tools.addView(edit, look.at(44, 44, 0, 0, 0, 0, 0));
        tools.addView(look.icon(R.drawable.share, "Share", look.ground, 22, this::share), look.at(44, 44, 0, 0, 0, 0, 0));
        tools.addView(look.icon(R.drawable.drop, "Delete", look.ground, 22, this::delete), look.at(44, 44, 0, 0, 0, 0, 0));
        top.addView(tools);
        all.addView(top, look.at(-1, 44, 0, 10, 8, 10, 0));

        scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout in = look.column();
        name = look.text("", 28, look.bold, look.ink);
        about = look.text("", 15, look.regular, look.soft);
        texts = look.column();
        in.addView(name, look.at(-1, 0, 0, 20, 14, 20, 0));
        in.addView(about, look.at(-1, 0, 0, 20, 8, 20, 8));
        in.addView(texts, look.at(-1, 0, 0, 20, 0, 20, 28));
        scroll.addView(in);
        all.addView(scroll, look.at(-1, 0.1f, 1, 0, 0, 0, 0));
        bottom = new FrameLayout(home);
        all.addView(bottom, look.at(-1, 0, 0, 12, 0, 12, 12));
        return all;
    }

    private void head() {
        boolean busy = live || reading;
        tools.setVisibility(busy || note.words.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        name.setText(live ? "Listening" : note.name().isEmpty() ? "No words" : note.name());
        name.setLineSpacing(0, Word.goesLeft(name.getText()) ? 0.8f : 1);
        String length = note.seconds < 60 ? Math.round(note.seconds) + " seconds" : Look.minutes(note.seconds) + " minutes";
        about.setText(live ? note.words.isEmpty() && open.isEmpty() ? "Speak now" : Look.minutes(note.seconds) : reading ? "Writing it down" : note.words.isEmpty() ? "Nobody speaks in this recording" : length);
    }

    /** Puts the paragraphs on the screen. Those that say the same as before stay as they are. */
    private void show() {
        List<List<Word>> lists = Word.paragraphs(note.words);
        int n = 0;
        String sure = open.substring(0, Math.min(steady, shown)), may = open.substring(sure.length(), Math.max(sure.length(), Math.min(shown, open.length())));
        boolean rest = !(sure + may).trim().isEmpty(), alone = lists.isEmpty() || Word.ends(note.words.get(note.words.size() - 1).text);
        int count = lists.size() + (rest && alone ? 1 : 0);
        for (; n < count; n++) {
            List<Word> list = n < lists.size() ? lists.get(n) : new ArrayList<>();
            boolean open = rest && n == count - 1;
            Paragraph p;
            if (n < texts.getChildCount()) p = (Paragraph) texts.getChildAt(n);
            else texts.addView(p = new Paragraph(), look.at(-1, 0, 0, 0, 22, 0, 0));
            p.set(list, open ? sure : "", open ? may : "");
        }
        while (texts.getChildCount() > n) texts.removeViewAt(n);
        head();
        if (live) scroll.post(() -> scroll.smoothScrollTo(0, texts.getHeight() + look.dp(200)));
    }

    // Speaking

    void speak() {
        live = true;
        try { keep = new Sound.Keep(note.sound(home)); } catch (IOException e) { keep = null; }
        engine = new Engine(home, true, this);
        mic = new Mic();
        LinearLayout box = look.column();
        box.setPadding(look.dp(18), look.dp(18), look.dp(18), look.dp(16));
        box.setBackground(look.shape(look.panel, 28));
        wave = new Wave(home, look, 45);
        box.addView(wave, look.at(-1, 64, 0, 0, 0, 0, 0));
        controls = look.button("Done", R.drawable.done, look.strong, look.onStrong, this::done);
        box.addView(controls, look.at(-1, 60, 0, 0, 16, 0, 0));
        bottom.addView(box);
        show();
        if (!mic.open(this)) { mic = null; stopAll(); name.setText("No microphone"); about.setText("Another app is using it. Try again in a moment."); return; }
        home.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        home.later.postDelayed(this::showMore, 70);
    }

    private void done() {
        if (mic == null) return;
        mic.close();
        look.relabel(controls, "One moment", 0, look.strong);
        controls.setEnabled(false);
    }

    @Override public void loud(float level) { if (live) wave.add(level); }

    @Override public void sound(short[] some) {
        Engine e = engine;
        if (e == null || gone) return;
        note.seconds += some.length / 16000.0;
        Sound.Keep k = keep;
        try { if (k != null) k.add(some, some.length); } catch (IOException x) { keep = null; }
        e.sound(some, false);
        home.later.post(this::head);
    }

    @Override public void ended() { mic = null; if (engine != null) engine.sound(new short[0], true); }

    private void showMore() {
        if (!live || gone) return;
        if (shown < open.length()) {
            int at = open.indexOf(' ', shown + 1);
            shown = at < 0 ? open.length() : at;
            show();
        }
        home.later.postDelayed(this::showMore, 70);
    }

    // A recording

    void write(Uri file, String called) {
        note.title = called;
        reading = true;
        engine = new Engine(home, false, this);
        TextView part = look.text("", 15, look.medium, look.soft);
        look.place(part, Gravity.CENTER);
        part.setBackground(look.shape(look.panel, 28));
        bottom.addView(part, FrameLayout.LayoutParams.MATCH_PARENT, look.dp(60));
        time = part;
        part.setText("Reading the file");
        show();
        home.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Engine e = engine;
        new Thread(() -> {
            try {
                Sound.Keep k = keep = new Sound.Keep(note.sound(home));
                List<short[]> some = new ArrayList<>();
                // the first part is short, so the first words are there soon
                int[] size = {0, 15 * 16000};
                Sound.read(home, file, (x, n) -> {
                    k.add(x, n);
                    read += n / 16000.0;
                    some.add(java.util.Arrays.copyOf(x, n));
                    size[0] += n;
                    if (size[0] >= size[1]) {
                        e.sound(Engine.join(some), false);
                        some.clear();
                        size[0] = 0;
                        size[1] = 40 * 16000;
                        // the file waits for the engine, not the other way round: it would fill the memory
                        while (!e.caughtUp() && !gone) try { Thread.sleep(20); } catch (InterruptedException x2) { return false; }
                    }
                    return !gone;
                });
                note.seconds = read;
                if (!gone) e.sound(Engine.join(some), true);
            } catch (IOException x) {
                android.util.Log.w("BloodASR", "A file could not be read", x);
                home.later.post(() -> { if (gone) return; stopAll(); name.setText(called); about.setText("This phone cannot play this file, or it has no sound."); });
            }
        }, "file").start();
    }

    @Override public void heard(List<Word> words, String now, int same, boolean over) {
        shown = words.size() == note.words.size() ? Math.min(shown, same) : 0;
        note.words = words;
        steady = same;
        open = now;
        if (!live) shown = open.length();
        if (reading && time != null) time.setText(Look.minutes(read) + " written");
        if (!over) { show(); return; }
        stopAll();
        if (!words.isEmpty()) note.save(home);
        open();
    }

    @Override public void failed() { stopAll(); name.setText("The engine had to stop"); about.setText("Go back and try again."); }

    private void stopAll() {
        live = reading = false;
        open = "";
        if (engine != null) engine.leave();
        engine = null;
        if (mic != null) mic.close();
        mic = null;
        Sound.Keep k = keep;
        keep = null;
        try { if (k != null) k.close(); } catch (IOException e) { note.sound(home).delete(); }
        home.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        bottom.removeAllViews();
        head();
    }

    // Finished

    /** Shows a finished text, with its sound if the phone still has it. */
    void open() {
        show();
        bottom.removeAllViews();
        File sound = note.sound(home);
        LinearLayout box = look.column(), row = look.row();
        box.setPadding(look.dp(18), look.dp(18), look.dp(18), look.dp(14));
        box.setBackground(look.shape(look.panel, 28));
        time = look.text("0:00", 14, look.regular, look.soft);
        TextView subtitles = look.text("Subtitles", 14, look.bold, look.ink);
        look.place(subtitles, Gravity.CENTER_VERTICAL | Gravity.END);
        subtitles.setOnClickListener(v -> home.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE, note.name() + ".srt"), Home.SAVE));
        if (note.words.isEmpty() || !sound.exists() || sound.length() <= 44) return;
        try {
            player = new MediaPlayer();
            player.setDataSource(sound.getPath());
            player.prepare();
            player.setOnCompletionListener(p -> { p.seekTo(0); mark(); });
        } catch (IOException | IllegalStateException e) { player = null; return; }
        wave = new Wave(home, look, 48);
        wave.set(Sound.shape(sound, 48));
        wave.played(0);
        wave.setOnTouchListener((v, e) -> { if (e.getAction() != MotionEvent.ACTION_UP) { go(player.getDuration() / 1000.0 * Math.max(0, Math.min(1, e.getX() / v.getWidth()))); } return true; });
        box.addView(wave, look.at(-1, 44, 0, 0, 0, 0, 0));
        play = look.icon(R.drawable.play, "Play", look.strong, 30, () -> { if (player.isPlaying()) player.pause(); else player.start(); mark(); });
        play.setImageTintList(android.content.res.ColorStateList.valueOf(look.onStrong));
        row.addView(time, look.at(0.1f, 0, 1, 0, 0, 0, 0));
        row.addView(play, look.at(60, 60, 0, 0, 0, 0, 0));
        row.addView(subtitles, look.at(0.1f, 44, 1, 0, 0, 0, 0));
        box.addView(row, look.at(-1, 60, 0, 0, 12, 0, 0));
        bottom.addView(box);
    }

    private void go(double seconds) { player.seekTo((long) (seconds * 1000), MediaPlayer.SEEK_CLOSEST); mark(); }

    private final Runnable markAgain = this::mark;

    /** The word that is heard now is marked. */
    private void mark() {
        home.later.removeCallbacks(markAgain);
        if (player == null || gone) return;
        double at = player.getCurrentPosition() / 1000.0;
        boolean on = player.isPlaying();
        play.setImageResource(on ? R.drawable.pause : R.drawable.play);
        play.setContentDescription(on ? "Pause" : "Play");
        time.setText(Look.minutes(at));
        wave.played((float) (at / Math.max(0.1, player.getDuration() / 1000.0)));
        Word now = null;
        for (Word w : note.words) if (w.from <= at + 0.05) now = w;
        for (int i = 0; i < texts.getChildCount(); i++) if (texts.getChildAt(i) instanceof Paragraph) ((Paragraph) texts.getChildAt(i)).mark(on ? now : null);
        if (on) home.later.postDelayed(markAgain, 60);
    }

    /** The words of a changed paragraph share its time. */
    private void edit() {
        if (player != null && player.isPlaying()) { player.pause(); mark(); }
        List<List<Word>> lists = Word.paragraphs(note.words);
        if (!editing) {
            editing = true;
            texts.removeAllViews();
            for (List<Word> list : lists) {
                EditText e = new EditText(home);
                e.setText(Word.join(list));
                e.setTextSize(22);
                e.setTypeface(look.medium);
                e.setTextColor(look.ink);
                e.setLineSpacing(0, 1.25f);
                e.setPadding(look.dp(14), look.dp(12), look.dp(14), look.dp(12));
                e.setBackground(look.shape(look.panel, 18));
                e.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
                texts.addView(e, look.at(-1, 0, 0, -6, 14, -6, 0));
            }
            bottom.setVisibility(View.GONE);
            return;
        }
        editing = false;
        List<Word> now = new ArrayList<>();
        for (int n = 0; n < lists.size(); n++) {
            List<Word> old = lists.get(n);
            String text = ((EditText) texts.getChildAt(n)).getText().toString().replaceAll("\\s+", " ").trim();
            if (text.equals(Word.join(old))) { now.addAll(old); continue; }
            if (text.isEmpty()) continue;
            String[] words = text.split(" ");
            double from = old.get(0).from, each = (old.get(old.size() - 1).to - from) / words.length;
            for (int i = 0; i < words.length; i++) now.add(new Word(words[i], from + i * each, from + (i + 1) * each));
        }
        note.words = now;
        note.save(home);
        texts.removeAllViews();
        home.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(all.getWindowToken(), 0);
        bottom.setVisibility(View.VISIBLE);
        show();
    }

    private void share() { home.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, note.text()), null)); }

    private void delete() {
        new android.app.AlertDialog.Builder(home).setMessage("Delete this text and its sound?").setNegativeButton("Keep", null)
            .setPositiveButton("Delete", (d, w) -> { leave(); note.delete(home); home.onBackPressed(); }).show();
    }

    void saveTo(Uri file) {
        try (OutputStream out = home.getContentResolver().openOutputStream(file)) { out.write(Word.subtitles(note.words).getBytes(StandardCharsets.UTF_8)); }
        catch (IOException | RuntimeException e) { about.setText("The subtitles could not be saved there."); }
    }

    /** True if going back only ended something on this page. */
    boolean back() { if (!editing) return false; edit(); return true; }

    /** The app went out of sight: what was said so far is kept. */
    void pause() { if (live) done(); if (player != null && player.isPlaying()) { player.pause(); mark(); } }

    void leave() {
        // a recording that is stopped half way is not kept
        boolean half = live || reading;
        gone = true;
        if (half) stopAll();
        if (half) note.delete(home);
        if (player != null) player.release();
        player = null;
    }

    /** Text whose words can be touched. */
    private final class Paragraph extends TextView {
        private List<Word> words = new ArrayList<>();
        private final List<Integer> starts = new ArrayList<>();
        private Word marked;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Paragraph() {
            super(home);
            setTextSize(22);
            setTypeface(look.medium);
            setTextColor(look.ink);
            setLetterSpacing(-0.02f);
            setLineSpacing(0, 1.25f);
            setTextDirection(TEXT_DIRECTION_FIRST_STRONG);
        }

        void set(List<Word> list, String sure, String may) {
            SpannableStringBuilder b = new SpannableStringBuilder();
            starts.clear();
            for (Word w : list) {
                if (b.length() > 0) b.append(Word.gap(w.text));
                starts.add(b.length());
                b.append(w.text);
            }
            words = list;
            // Arabic letters bring their own room between the lines
            setLineSpacing(0, Word.goesLeft(b + sure + may) ? 0.86f : 1.25f);
            String rest = sure + may;
            if (!rest.isEmpty()) {
                if (b.length() > 0) b.append(Word.gap(rest));
                b.append(rest);
                b.setSpan(new ForegroundColorSpan(look.soft), b.length() - may.length(), b.length(), 0);
            }
            if (!rest.isEmpty() || !b.toString().contentEquals(getText())) setText(b);
        }

        void mark(Word w) {
            Word now = words.contains(w) ? w : null;
            if (now == marked) return;
            marked = now;
            SpannableStringBuilder b = new SpannableStringBuilder(getText().toString());
            if (now != null) { int i = starts.get(words.indexOf(now)); b.setSpan(new ForegroundColorSpan(look.markInk), i, i + now.text.length(), 0); }
            setText(b);
        }

        @Override protected void onDraw(Canvas g) {
            Layout l = getLayout();
            int i = marked == null ? -1 : words.indexOf(marked);
            if (l != null && i >= 0) {
                int from = starts.get(i), to = from + marked.text.length(), row = l.getLineForOffset(from);
                float a = l.getPrimaryHorizontal(from), b = l.getLineForOffset(to) == row ? l.getPrimaryHorizontal(to) : l.getLineRight(row);
                float base = l.getLineBaseline(row) + getPaddingTop(), pad = look.dp(3);
                paint.setColor(look.mark);
                g.drawRoundRect(Math.min(a, b) - pad, base - getTextSize() * 1.05f, Math.max(a, b) + pad, base + getTextSize() * 0.36f, look.dp(7), look.dp(7), paint);
            }
            super.onDraw(g);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (player == null || live || reading) return super.onTouchEvent(e);
            if (e.getAction() == MotionEvent.ACTION_UP) {
                int at = getOffsetForPosition(e.getX(), e.getY());
                for (int i = words.size() - 1; i >= 0; i--) if (starts.get(i) <= at) {
                    if (words.get(i) == marked) { player.pause(); mark(null); } else { player.seekTo((long) (Math.max(0, words.get(i).from - 0.05) * 1000), MediaPlayer.SEEK_CLOSEST); player.start(); }
                    Page.this.mark();
                    break;
                }
            }
            return true;
        }
    }
}

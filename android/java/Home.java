package xyz.sdxrnx.bloodasr;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** The app: first start, the texts so far, the languages, and one text (Page). */
public final class Home extends Activity {
    private static final int MICROPHONE = 1, FILE = 2;
    static final int SAVE = 3;

    Look look;
    final Handler later = new Handler();
    private FrameLayout root;
    /** Which screen is open, and what brings it up again. */
    private Runnable screen;
    private boolean atHome;
    private Page page;
    /** What waits until the microphone is allowed. */
    private Runnable then;
    /** The language that is being fetched, and how much of it is here. */
    private String fetching = "", trouble = "";
    private float share;
    private Uri shared;

    @Override protected void onCreate(Bundle old) {
        super.onCreate(old);
        look = new Look(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(look.ground);
        // the words are English, so they begin on the left, also on a phone in Arabic
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | (look.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        root.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom()); return i; });
        setContentView(root);
        if (Languages.is(this, "started", false)) list(); else start();
        if (old == null) take(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); take(i); }

    /** Another app sent a recording, or the keyboard asks for the languages. */
    private void take(Intent i) {
        if (i == null) return;
        if (i.getBooleanExtra("languages", false)) { languages(); return; }
        Uri file = Intent.ACTION_SEND.equals(i.getAction()) ? i.getParcelableExtra(Intent.EXTRA_STREAM) : Intent.ACTION_VIEW.equals(i.getAction()) ? i.getData() : null;
        if (file == null) return;
        shared = file;
        if (Languages.here(this).isEmpty()) languages(); else writeShared();
    }

    private void writeShared() { Uri f = shared; shared = null; leavePage(); page(new Note()).write(f, nameOf(f)); }

    @Override protected void onResume() { super.onResume(); if (page == null && screen != null) screen.run(); }
    @Override protected void onStop() { super.onStop(); if (page != null) page.pause(); }
    @Override protected void onDestroy() { leavePage(); super.onDestroy(); }

    @Override public void onBackPressed() {
        if (page != null && page.back()) return;
        if (atHome) { super.onBackPressed(); return; }
        leavePage();
        if (Languages.is(this, "started", false)) list(); else start();
    }

    private void leavePage() { if (page != null) page.leave(); page = null; }

    private void show(View v, Runnable again) {
        int at = again == screen || root.getChildCount() == 0 ? scroll(root) : 0;
        screen = again;
        root.removeAllViews();
        root.addView(v);
        if (at > 0) v.post(() -> { ScrollView s = scroller(v); if (s != null) s.scrollTo(0, at); });
    }

    private static int scroll(View v) { ScrollView s = scroller(v); return s == null ? 0 : s.getScrollY(); }
    private static ScrollView scroller(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) { ScrollView s = scroller(((android.view.ViewGroup) v).getChildAt(i)); if (s != null) return s; }
        return null;
    }

    // First start

    private final Runnable startAgain = this::start;

    private void start() {
        atHome = true;
        boolean words = !Languages.here(this).isEmpty(), mic = Mic.allowed(this), keys = keyboardOn();
        LinearLayout all = look.column();
        FrameLayout top = new FrameLayout(this);
        top.setBackgroundColor(Look.BUTTON);
        ImageView picture = new ImageView(this);
        picture.setImageResource(R.drawable.start);
        picture.setPadding(look.dp(28), 0, look.dp(28), 0);
        top.addView(picture);
        all.addView(top, look.at(-1, 0.1f, 1, 0, 0, 0, 0));
        all.addView(look.text("Speak in any app", 36, look.bold, look.ink), look.at(-1, 0, 0, 20, 30, 20, 0));
        TextView about = look.text("BloodASR writes what you say. Your voice stays on this phone.", 17, look.regular, look.soft);
        about.setLineSpacing(0, 1.25f);
        all.addView(about, look.at(-1, 0, 0, 20, 12, 20, 16));
        all.addView(step("Your language", words ? names() : "None yet", words, true));
        all.addView(step("Microphone", mic ? "Allowed" : "Off", mic, true));
        all.addView(step("Keyboard", keys ? "On" : "Off", keys, false));
        String next = !words ? "Get your language" : !mic ? "Allow the microphone" : !keys ? "Turn on the keyboard" : "Start";
        all.addView(look.button(next, 0, look.strong, look.onStrong, () -> {
            if (!words) languages();
            else if (!mic) withMicrophone(startAgain);
            else if (!keys) startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            else begin();
        }), look.at(-1, 64, 0, 20, 20, 20, 0));
        TextView no = look.text("Not now", 16, look.medium, look.ink);
        look.place(no, Gravity.CENTER);
        no.setVisibility(words && !(mic && keys) ? View.VISIBLE : View.INVISIBLE);
        no.setOnClickListener(v -> begin());
        all.addView(no, look.at(-1, 48, 0, 20, 4, 20, 12));
        show(all, startAgain);
    }

    private void begin() { Languages.set(this, "started", true); list(); }

    private View step(String what, String now, boolean done, boolean lined) {
        LinearLayout box = look.column(), row = look.row();
        row.addView(look.text(what, 17, look.medium, look.ink), look.at(0.1f, 0, 1, 0, 0, 12, 0));
        row.addView(look.text(now, 15, done ? look.regular : look.bold, done ? look.soft : look.red));
        box.addView(row, look.at(-1, 52, 0, 20, 0, 20, 0));
        if (lined) box.addView(line(), look.at(-1, 1, 0, 20, 0, 20, 0));
        return box;
    }

    private String names() {
        List<String> here = Languages.here(this);
        return here.size() > 2 ? here.size() + " languages" : Languages.of(here.get(0)).name + (here.size() > 1 ? ", " + Languages.of(here.get(1)).name : "");
    }

    private boolean keyboardOn() {
        for (InputMethodInfo i : getSystemService(InputMethodManager.class).getEnabledInputMethodList()) if (i.getPackageName().equals(getPackageName())) return true;
        return false;
    }

    View line() { View v = new View(this); v.setBackgroundColor(look.line); return v; }

    // The texts so far

    private final Runnable listAgain = this::list;

    private void list() {
        atHome = true;
        LinearLayout all = look.column(), top = look.row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        top.addView(logo, look.at(34, 30, 0, 0, 0, 7, 0));
        top.addView(look.text("BloodASR", 19, look.bold, look.ink), look.at(0.1f, 0, 1, 0, 0, 0, 0));
        TextView language = look.text(Languages.title(this), 15, look.medium, look.ink);
        look.place(language, Gravity.CENTER_VERTICAL);
        language.setPadding(look.dp(12), 0, look.dp(4), 0);
        language.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.down, 0);
        language.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(look.soft));
        language.setBackground(look.shape(look.ground, 22));
        language.setOnClickListener(v -> languages());
        top.addView(language, look.at(0, 44, 0, 0, 0, 0, 0));
        all.addView(top, look.at(-1, 48, 0, 20, 8, 12, 0));

        List<Note> notes = Note.all(this);
        LinearLayout texts = look.column();
        EditText find = new EditText(this);
        find.setHint("Search your texts");
        find.setHintTextColor(look.soft);
        find.setTextColor(look.ink);
        find.setTypeface(look.regular);
        find.setTextSize(16);
        find.setSingleLine();
        find.setPadding(look.dp(18), 0, look.dp(18), 0);
        find.setCompoundDrawablePadding(look.dp(10));
        find.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.find, 0, 0, 0);
        find.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(look.soft));
        find.setBackground(look.shape(look.panel, 25));
        find.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { fill(texts, notes, s.toString().trim().toLowerCase()); }
        });
        if (!notes.isEmpty()) all.addView(find, look.at(-1, 50, 0, 16, 14, 16, 0));
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.setFillViewport(true);
        s.addView(texts);
        fill(texts, notes, "");
        all.addView(s, look.at(-1, 0.1f, 1, 0, 6, 0, 0));

        LinearLayout bottom = look.row();
        bottom.addView(look.button("Open a file", 0, look.panel, look.ink, () -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"audio/*", "video/*", "application/ogg"}), FILE)), look.at(0.1f, 64, 1, 0, 0, 8, 0));
        bottom.addView(look.button("Speak", R.drawable.mic, Look.BUTTON, look.onStrong, () -> withLanguage(() -> withMicrophone(() -> page(new Note()).speak()))), look.at(0.1f, 64, 1.35f, 0, 0, 0, 0));
        all.addView(bottom, look.at(-1, 64, 0, 16, 12, 16, 16));
        all.setFocusableInTouchMode(true);
        show(all, listAgain);
    }

    private void fill(LinearLayout texts, List<Note> notes, String find) {
        texts.removeAllViews();
        String day = "";
        for (Note n : notes) {
            String said = Word.join(n.words);
            if (!find.isEmpty() && !(n.name() + " " + said).toLowerCase().contains(find)) continue;
            String of = dayOf(n.when);
            if (!of.equals(day)) texts.addView(look.text(of, 28, look.bold, look.ink), look.at(-1, 0, 0, 20, day.isEmpty() ? 20 : 30, 20, 4));
            else texts.addView(line(), look.at(-1, 1, 0, 20, 0, 20, 0));
            day = of;
            LinearLayout row = look.row(), two = look.column();
            TextView name = look.text(n.name(), 17, look.bold, look.ink), part = look.text(said.length() > 120 ? said.substring(0, 120) : said, 15, look.regular, look.soft);
            for (TextView t : new TextView[] {name, part}) { t.setSingleLine(); t.setEllipsize(android.text.TextUtils.TruncateAt.END); }
            two.addView(name);
            two.addView(part, look.at(-1, 0, 0, 0, 5, 0, 0));
            row.addView(two, look.at(0.1f, 0, 1, 0, 0, 14, 0));
            row.addView(look.text(Look.minutes(n.seconds), 14, look.regular, look.soft));
            row.setPadding(look.dp(20), look.dp(15), look.dp(20), look.dp(15));
            row.setBackground(look.shape(look.ground, 0));
            row.setOnClickListener(v -> page(n).open());
            texts.addView(row);
        }
        if (texts.getChildCount() > 0) return;
        if (!find.isEmpty()) { texts.addView(look.text("Nothing with these words", 17, look.regular, look.soft), look.at(-1, 0, 0, 20, 28, 20, 0)); return; }
        texts.addView(look.text("Press Speak and say something", 36, look.bold, look.ink), look.at(-1, 0, 0, 20, 34, 20, 0));
        TextView more = look.text("Or open a recording, a voice message or a video. You can also share one from another app to BloodASR.", 17, look.regular, look.soft);
        more.setLineSpacing(0, 1.25f);
        texts.addView(more, look.at(-1, 0, 0, 20, 16, 20, 0));
        if (!keyboardOn()) {
            TextView keys = look.text("Turn on the keyboard", 17, look.bold, look.ink);
            look.place(keys, Gravity.CENTER_VERTICAL);
            keys.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
            texts.addView(keys, look.at(-1, 56, 0, 20, 10, 20, 0));
        }
    }

    private static String dayOf(long when) {
        java.util.Calendar now = java.util.Calendar.getInstance(), then = java.util.Calendar.getInstance();
        then.setTimeInMillis(when);
        for (String s : new String[] {"Today", "Yesterday"}) {
            if (now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) && now.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR)) return s;
            now.add(java.util.Calendar.DAY_OF_YEAR, -1);
        }
        return DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(when));
    }

    Page page(Note n) {
        atHome = false;
        page = new Page(this, n);
        show(page.view(), null);
        return page;
    }

    // Languages

    private final Runnable languagesAgain = this::languages;

    private void languages() {
        atHome = false;
        leavePage();
        List<String> here = Languages.here(this);
        String chosen = Languages.chosen(this);
        LinearLayout all = look.column(), in = look.column();
        all.addView(look.icon(R.drawable.back, "Back", look.ground, 22, this::onBackPressed), look.at(44, 44, 0, 10, 8, 0, 0));
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.addView(in);
        all.addView(s, look.at(-1, 0.1f, 1, 0, 0, 0, 0));
        in.addView(look.text("Languages", 28, look.bold, look.ink), look.at(-1, 0, 0, 20, 14, 20, 12));
        if (!trouble.isEmpty()) in.addView(look.text(trouble, 16, look.medium, look.red), look.at(-1, 0, 0, 20, 8, 20, 8));

        in.addView(option("Automatic", here.size() > 1 ? "Finds out which of your languages you speak" : "Get two languages or more to use this", chosen.isEmpty(), here.size() > 1, on -> { Languages.choose(this, on ? "" : here.get(0)); languages(); }));
        if (!here.isEmpty()) in.addView(look.text("On this phone", 15, look.bold, look.ink), look.at(-1, 0, 0, 20, 26, 20, 4));
        for (Languages.Language l : LanguageList.ALL) if (here.contains(l.code)) {
            View row = language(l, l.name.equals(l.own) ? "" : l.name, l.code.equals(chosen) ? R.drawable.done : 0, "", () -> { Languages.choose(this, l.code); languages(); });
            row.setOnLongClickListener(v -> { drop(l); return true; });
            in.addView(row);
        }
        in.addView(look.text(LanguageList.ALL.length - here.size() + (here.isEmpty() ? " languages, about 30 MB each" : " more, about 30 MB each"), 15, look.bold, look.ink), look.at(-1, 0, 0, 20, 26, 20, 4));
        String mine = java.util.Locale.getDefault().getLanguage();
        for (int turn = 0; turn < 2; turn++) for (Languages.Language l : LanguageList.ALL) {
            // the phone's own language first
            if (here.contains(l.code) || l.code.equals(mine) != (turn == 0)) continue;
            in.addView(language(l, l.name.equals(l.own) ? "" : l.name, R.drawable.get, l.code.equals(fetching) ? share >= 1 ? "Making it ready" : Math.round(share * 100) + "%" : "", () -> get(l)));
        }
        in.addView(look.text("More", 15, look.bold, look.ink), look.at(-1, 0, 0, 20, 26, 20, 10));
        in.addView(option("Leave out “um”", "And write only “Thursday” for “Friday, no wait, Thursday”", Languages.is(this, "tidy", true), true, on -> Languages.set(this, "tidy", on)));
        int count = 0;
        for (String w : Languages.mine(this).split("\n")) if (!w.trim().isEmpty()) count++;
        in.addView(plain("Your words", count == 0 ? "Names and places that should be heard better" : count == 1 ? "1 word" : count + " words", this::words), look.at(-1, 0, 0, 0, 8, 0, 0));
        in.addView(option("Listen at once", "When you open the keyboard, without pressing Speak", Languages.is(this, "at once", false), true, on -> Languages.set(this, "at once", on)), look.at(-1, 0, 0, 0, 8, 0, 28));
        show(all, languagesAgain);
    }

    interface Turned { void to(boolean on); }

    /** A page for the words somebody wants to be heard better. */
    private void words() {
        android.widget.EditText box = new android.widget.EditText(this);
        box.setText(Languages.mine(this));
        box.setHint("One in each line");
        box.setMinLines(4);
        box.setMaxLines(10);
        box.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        box.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        android.widget.FrameLayout room = new android.widget.FrameLayout(this);
        room.setPadding(look.dp(20), look.dp(10), look.dp(20), 0);
        room.addView(box);
        new android.app.AlertDialog.Builder(this).setTitle("Your words").setView(room).setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> { Languages.tell(this, box.getText().toString()); languages(); }).show();
    }

    private View plain(String what, String about, Runnable go) {
        LinearLayout two = look.column();
        two.addView(look.text(what, 17, look.bold, look.ink));
        two.addView(look.text(about, 15, look.regular, look.soft), look.at(-1, 0, 0, 0, 5, 0, 0));
        two.setPadding(look.dp(18), look.dp(16), look.dp(14), look.dp(16));
        two.setBackground(look.shape(look.panel, 24));
        two.setOnClickListener(v -> go.run());
        LinearLayout out = look.column();
        out.addView(two, look.at(-1, 0, 0, 12, 0, 12, 0));
        return out;
    }

    private View option(String what, String about, boolean on, boolean can, Turned go) {
        LinearLayout box = look.row(), two = look.column();
        two.addView(look.text(what, 17, look.bold, look.ink));
        TextView t = look.text(about, 15, look.regular, look.soft);
        t.setLineSpacing(0, 1.2f);
        two.addView(t, look.at(-1, 0, 0, 0, 5, 0, 0));
        box.addView(two, look.at(0.1f, 0, 1, 0, 0, 16, 0));
        Switch s = new Switch(this);
        s.setChecked(on);
        s.setEnabled(can);
        s.setContentDescription(what);
        s.setOnCheckedChangeListener((v, now) -> go.to(now));
        box.addView(s);
        box.setPadding(look.dp(18), look.dp(16), look.dp(14), look.dp(16));
        box.setBackground(look.shape(look.panel, 24));
        box.setOnClickListener(v -> { if (can) s.toggle(); });
        LinearLayout out = look.column();
        out.addView(box, look.at(-1, 0, 0, 12, 0, 12, 0));
        return out;
    }

    private View language(Languages.Language l, String about, int picture, String now, Runnable go) {
        LinearLayout row = look.row(), two = look.column();
        two.addView(look.text(l.own, 17, look.medium, look.ink));
        if (!about.isEmpty()) two.addView(look.text(about, 14, look.regular, look.soft), look.at(-1, 0, 0, 0, 3, 0, 0));
        row.addView(two, look.at(0.1f, 0, 1, 0, 0, 12, 0));
        if (!now.isEmpty()) { TextView t = look.text(now, 15, look.bold, look.red); if (l.code.equals(fetching)) progress = t; row.addView(t); }
        else if (picture != 0) {
            ImageView i = new ImageView(this);
            i.setImageResource(picture);
            i.setImageTintList(android.content.res.ColorStateList.valueOf(look.ink));
            row.addView(i, look.at(24, 24, 0, 0, 0, 0, 0));
        }
        row.setPadding(look.dp(20), 0, look.dp(20), 0);
        row.setMinimumHeight(look.dp(62));
        row.setBackground(look.shape(look.ground, 0));
        row.setOnClickListener(v -> go.run());
        return row;
    }

    private TextView progress;

    private void get(Languages.Language l) {
        if (!fetching.isEmpty()) return;
        fetching = l.code;
        share = 0;
        trouble = "";
        languages();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String wrong = "";
            try { Languages.get(getApplicationContext(), l.code, s -> later.post(() -> { share = s; if (progress != null) progress.setText(s >= 1 ? "Making it ready" : Math.round(s * 100) + "%"); })); }
            catch (java.io.IOException e) { android.util.Log.w("BloodASR", "A language could not be fetched", e); wrong = l.name + " could not be fetched. Check the internet and try again."; }
            String told = wrong;
            later.post(() -> {
                fetching = "";
                progress = null;
                trouble = told;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                List<String> here = Languages.here(this);
                if (told.isEmpty()) Languages.choose(this, here.size() > 1 ? "" : l.code);
                if (page != null || isDestroyed()) return;
                if (shared != null && !here.isEmpty()) writeShared();
                else if (told.isEmpty() && !Languages.is(this, "started", false)) start();
                else if (screen == languagesAgain) languages();
            });
        }, "fetch").start();
    }

    private void drop(Languages.Language l) {
        new android.app.AlertDialog.Builder(this).setMessage("Remove " + l.name + " from this phone?").setNegativeButton("Keep", null)
            .setPositiveButton("Remove", (d, w) -> { Engine.forget(l.code); Languages.remove(this, l.code); languages(); }).show();
    }

    // What needs the phone's yes, and answers from other apps

    private void withLanguage(Runnable go) { if (Languages.here(this).isEmpty()) languages(); else go.run(); }

    private void withMicrophone(Runnable go) {
        if (Mic.allowed(this)) { go.run(); return; }
        then = go;
        requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, MICROPHONE);
    }

    @Override public void onRequestPermissionsResult(int what, String[] names, int[] said) {
        Runnable go = then;
        then = null;
        if (what != MICROPHONE || said.length == 0) return;
        if (said[0] == PackageManager.PERMISSION_GRANTED) { if (go != null) go.run(); return; }
        // Android does not ask a third time: only its settings can change it then
        if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    @Override protected void onActivityResult(int what, int how, Intent data) {
        if (how != RESULT_OK || data == null || data.getData() == null) return;
        if (what == FILE) { shared = data.getData(); if (Languages.here(this).isEmpty()) languages(); else writeShared(); }
        if (what == SAVE && page != null) page.saveTo(data.getData());
    }

    private String nameOf(Uri file) {
        try (Cursor q = getContentResolver().query(file, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) return q.getString(0).replaceFirst("\\.[A-Za-z0-9]{2,4}$", "");
        } catch (RuntimeException e) { /* it has no name then */ }
        return "Recording";
    }

    void copy(String text) { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("BloodASR", text)); }
}

package xyz.sdxrnx.bloodasr;

import android.content.Intent;
import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * The keyboard. Words that are sure go into the text box of the app that is open; those that may still
 * change wait on the keyboard.
 */
public final class Keyboard extends InputMethodService implements Mic.Listener, Engine.Listener {
    private final Handler later = new Handler();
    private Look look;
    private TextView language, status, may;
    private Wave wave;
    private LinearLayout speak;

    private Mic mic;
    private Engine engine;
    private long since;
    /** What this turn wrote into the text box, and the space that had to go before it. */
    private String put = "", before = "", open = "";
    /** Letters of the open words: how many are sure, and how many are shown. */
    private int steady, shown;

    @Override public View onCreateInputView() {
        look = new Look(this);
        LinearLayout all = look.column();
        all.setBackgroundColor(look.panel);
        all.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        LinearLayout top = look.row();
        language = look.text("", 15, look.bold, look.ink);
        look.place(language, Gravity.CENTER_VERTICAL);
        language.setPadding(look.dp(8), 0, look.dp(8), 0);
        language.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.down, 0);
        language.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(look.soft));
        language.setBackground(look.shape(look.panel, 22));
        language.setOnClickListener(v -> nextLanguage());
        status = look.text("", 14, look.regular, look.soft);
        top.addView(language, look.at(0, 44, 0, 0, 0, 0, 0));
        top.addView(new View(this), look.at(0.1f, 1, 1, 0, 0, 0, 0));
        top.addView(status, look.at(0, 0, 0, 0, 0, 8, 0));
        all.addView(top, look.at(-1, 44, 0, 16, 10, 16, 0));

        wave = new Wave(this, look, 49);
        all.addView(wave, look.at(-1, 84, 0, 22, 18, 22, 0));
        may = look.text("", 18, look.medium, look.soft);
        may.setSingleLine();
        may.setEllipsize(TextUtils.TruncateAt.START);
        look.place(may, Gravity.CENTER);
        all.addView(may, look.at(-1, 30, 0, 22, 10, 22, 0));

        LinearLayout keys = look.row();
        ImageView back = look.icon(R.drawable.keys, "Back to your other keyboard", look.key, 30, this::otherKeyboard);
        back.setOnLongClickListener(v -> { choose(); return true; });
        speak = look.button("Speak", R.drawable.mic, Look.BUTTON, look.onStrong, this::toggle);
        ImageView erase = look.icon(R.drawable.erase, "Delete the last word", look.key, 30, this::erase);
        erase.setOnLongClickListener(v -> { eraseMore(v); return true; });
        keys.addView(back, look.at(60, 60, 0, 0, 0, 8, 0));
        keys.addView(speak, look.at(0.1f, 60, 1, 0, 0, 0, 0));
        keys.addView(erase, look.at(60, 60, 0, 8, 0, 0, 0));
        all.addView(keys, look.at(-1, 60, 0, 16, 16, 16, 16));

        // the bar at the bottom of the screen belongs to the phone
        getWindow().getWindow().setNavigationBarColor(look.panel);
        getWindow().getWindow().getDecorView().setSystemUiVisibility(look.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        all.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(0, 0, 0, i.getSystemWindowInsetBottom()); return i; });
        rest();
        return all;
    }

    @Override public void onStartInputView(EditorInfo box, boolean again) {
        super.onStartInputView(box, again);
        if (mic == null && engine == null) rest();
        if (!again && mic == null && engine == null && Languages.is(this, "at once", false) && ready()) toggle();
    }

    @Override public void onFinishInputView(boolean over) {
        super.onFinishInputView(over);
        leave();
    }

    @Override public void onDestroy() { leave(); super.onDestroy(); }
    @Override public void onConfigurationChanged(Configuration now) { leave(); super.onConfigurationChanged(now); }
    @Override public boolean onEvaluateFullscreenMode() { return false; }

    private boolean ready() { return Mic.allowed(this) && !Languages.here(this).isEmpty(); }

    private void rest() {
        if (look == null) return;
        language.setText(Languages.title(this));
        language.setEnabled(true);
        status.setText(ready() ? "On this phone" : "");
        may.setText(ready() ? "" : Languages.here(this).isEmpty() ? "First, get your language" : "First, allow the microphone");
        look.relabel(speak, ready() ? "Speak" : "Open BloodASR", ready() ? R.drawable.mic : 0, Look.BUTTON);
        speak.setEnabled(true);
        wave.clear();
    }

    private void toggle() {
        speak.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (mic != null) { mic.close(); look.relabel(speak, "One moment", 0, look.strong); speak.setEnabled(false); return; }
        if (!ready()) { startActivity(new Intent(this, Home.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
        InputConnection box = getCurrentInputConnection();
        if (box == null) return;
        CharSequence left = box.getTextBeforeCursor(1, 0);
        before = left == null || left.length() == 0 || Character.isWhitespace(left.charAt(0)) ? "" : " ";
        put = open = "";
        steady = shown = 0;
        engine = new Engine(this, true, this);
        mic = new Mic();
        if (!mic.open(this)) { leave(); may.setText("Another app is using the microphone"); return; }
        since = System.currentTimeMillis();
        wave.clear();
        language.setEnabled(false);
        may.setText("Speak now");
        look.relabel(speak, "Done", R.drawable.done, look.strong);
        getWindow().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        later.postDelayed(this::showMore, 70);
    }

    @Override public void loud(float level) { wave.add(level); status.setText(Look.minutes((System.currentTimeMillis() - since) / 1000.0)); }
    @Override public void sound(short[] some) { Engine e = engine; if (e != null) e.sound(some, false); }
    @Override public void ended() { mic = null; if (engine != null) engine.sound(new short[0], true); }

    @Override public void heard(List<Word> words, String now, int same, boolean over) {
        String all = Word.join(words);
        steady = same;
        shown = all.equals(put) ? Math.min(shown, same) : 0;
        open = now;
        write(all);
        if (over) { leave(); rest(); }
    }

    @Override public void failed() { leave(); rest(); may.setText("The engine had to stop. Try again"); }

    /** Makes the text box say what was heard: `all` for good, and after it the open words that are sure. */
    private void write(String all) {
        InputConnection box = getCurrentInputConnection();
        if (box == null) return;
        String sure = open.substring(0, Math.min(steady, shown)).trim();
        box.beginBatchEdit();
        if (!all.equals(put)) {
            box.setComposingText("", 1);
            // a word that was written may be taken back, such as one said twice
            int same = 0;
            while (same < put.length() && same < all.length() && put.charAt(same) == all.charAt(same)) same++;
            if (put.length() > same) box.deleteSurroundingText(put.length() - same, 0);
            box.commitText((put.isEmpty() ? before : "") + all.substring(same), 1);
            put = all;
        }
        String gap = sure.isEmpty() ? "" : put.isEmpty() ? before : Word.gap(sure);
        box.setComposingText(gap + sure, 1);
        box.endBatchEdit();
        String rest = open.substring(Math.min(steady, shown), Math.max(Math.min(steady, shown), Math.min(shown, open.length()))).trim();
        if (!rest.isEmpty() || !put.isEmpty() || !sure.isEmpty()) may.setText(rest);
    }

    /** New words come a few at a time. They are shown one after the other, which is easier to read. */
    private void showMore() {
        if (engine == null) return;
        if (shown < open.length()) {
            int at = open.indexOf(' ', shown + 1);
            shown = at < 0 ? open.length() : at;
            write(put);
        }
        later.postDelayed(this::showMore, 70);
    }

    private void leave() {
        later.removeCallbacksAndMessages(null);
        if (mic != null) mic.close();
        mic = null;
        if (engine != null) {
            engine.leave();
            engine = null;
            InputConnection box = getCurrentInputConnection();
            if (box != null) box.finishComposingText();
        }
        open = "";
        if (getWindow() != null) getWindow().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void nextLanguage() {
        List<String> all = new ArrayList<>(Languages.here(this));
        if (all.size() < 2) { startActivity(new Intent(this, Home.class).putExtra("languages", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
        all.add(0, "");
        Languages.choose(this, all.get((all.indexOf(Languages.chosen(this)) + 1) % all.size()));
        rest();
    }

    private void erase() {
        InputConnection box = getCurrentInputConnection();
        if (box == null || engine != null) return;
        if (!TextUtils.isEmpty(box.getSelectedText(0))) { box.commitText("", 1); return; }
        CharSequence left = box.getTextBeforeCursor(64, 0);
        if (left == null || left.length() == 0) return;
        int at = left.length();
        while (at > 0 && Character.isWhitespace(left.charAt(at - 1))) at--;
        while (at > 0 && !Character.isWhitespace(left.charAt(at - 1))) at--;
        box.deleteSurroundingText(left.length() - at, 0);
    }

    private void eraseMore(View key) { if (key.isPressed()) { erase(); later.postDelayed(() -> eraseMore(key), 180); } }

    private void otherKeyboard() { leave(); if (!switchToPreviousInputMethod() && !switchToNextInputMethod(false)) choose(); }
    private void choose() { getSystemService(InputMethodManager.class).showInputMethodPicker(); }
}

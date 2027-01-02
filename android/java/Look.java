package xyz.sdxrnx.bloodasr;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colours, letters and the few shapes that everything on the screen is made of. */
final class Look {
    final Context c;
    final boolean dark;
    final int ground, ink, soft, panel, key, line, rest, red, strong, onStrong, mark, markInk;
    final Typeface regular, medium, bold;

    Look(Context c) {
        this.c = c;
        dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ground = dark ? 0xff15181c : 0xffffffff;
        ink = dark ? 0xfff4f6f8 : 0xff15181c;
        soft = dark ? 0xffa4adb6 : 0xff5f6770;
        panel = dark ? 0xff0b0d0f : 0xfff1f3f5;
        key = dark ? 0xff22262b : 0xffffffff;
        line = dark ? 0xff2d3238 : 0xffe6e9ec;
        rest = dark ? 0xff4a5159 : 0xffb9c0c7;
        red = dark ? 0xffff4058 : 0xffd4142f;
        strong = dark ? 0xff3a4047 : 0xff15181c;
        onStrong = 0xffffffff;
        mark = dark ? 0xff4a1a22 : 0xfffde7ea;
        markInk = dark ? 0xffffa3ae : 0xffb80f27;
        regular = face(400);
        medium = face(500);
        bold = face(600);
    }

    /** The red of buttons: white has to be readable on it, also in the dark. */
    static final int BUTTON = 0xffd4142f;

    private Typeface face(int weight) { return new Typeface.Builder(c.getAssets(), "onest.ttf").setFontVariationSettings("'wght' " + weight).build(); }

    int dp(float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    TextView text(CharSequence s, float size, Typeface face, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTypeface(face);
        t.setTextColor(color);
        t.setLetterSpacing(size >= 24 ? -0.04f : size >= 17 ? -0.015f : 0);
        t.setIncludeFontPadding(false);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        // Arabic names stand on the left too, in line with the others
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return t;
    }

    /** Where the text stands in its place, whichever way it is written. */
    void place(TextView t, int where) { t.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY); t.setGravity(where); }

    RippleDrawable shape(int color, float corner) {
        GradientDrawable g = new GradientDrawable(), all = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(corner));
        all.setColor(-1);
        all.setCornerRadius(dp(corner));
        return new RippleDrawable(ColorStateList.valueOf(color == BUTTON || color == strong ? 0x33ffffff : dark ? 0x33ffffff : 0x1f15181c), g, all);
    }

    /** A button with a picture only; `says` is read aloud to those who cannot see it. */
    ImageView icon(int picture, String says, int back, float corner, Runnable go) {
        ImageView i = new ImageView(c);
        i.setImageResource(picture);
        i.setImageTintList(ColorStateList.valueOf(ink));
        i.setScaleType(ImageView.ScaleType.CENTER);
        i.setBackground(shape(back, corner));
        i.setContentDescription(says);
        i.setOnClickListener(v -> go.run());
        return i;
    }

    /** A wide button, with a picture before its word or 0 for none. */
    LinearLayout button(String word, int picture, int back, int color, Runnable go) {
        LinearLayout b = row();
        b.setGravity(Gravity.CENTER);
        b.setBackground(shape(back, 32));
        b.setOnClickListener(v -> go.run());
        ImageView i = new ImageView(c);
        i.setImageTintList(ColorStateList.valueOf(color));
        i.setPadding(0, 0, dp(9), 0);
        TextView t = text("", 18, bold, color);
        b.addView(i, dp(33), dp(24));
        b.addView(t);
        relabel(b, word, picture, back);
        return b;
    }

    void relabel(LinearLayout b, String word, int picture, int back) {
        ImageView i = (ImageView) b.getChildAt(0);
        i.setVisibility(picture == 0 ? View.GONE : View.VISIBLE);
        if (picture != 0) i.setImageResource(picture);
        ((TextView) b.getChildAt(1)).setText(word);
        b.setContentDescription(word);
        b.setBackground(shape(back, 32));
    }

    LinearLayout row() { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    LinearLayout column() { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }

    /** Place in a row or column: width and height in dp, 0 for as big as needed, -1 for all there is. */
    LinearLayout.LayoutParams at(float w, float h, float share, float left, float top, float right, float bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size(w), size(h), share);
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return p;
    }

    private int size(float n) { return n == 0 ? LayoutParams.WRAP_CONTENT : n < 0 ? LayoutParams.MATCH_PARENT : dp(n); }

    static String minutes(double s) { return String.format(java.util.Locale.ROOT, "%d:%02d", (int) s / 60, (int) s % 60); }
}

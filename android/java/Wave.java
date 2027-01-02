package xyz.sdxrnx.bloodasr;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** The voice as a row of bars. New sound enters on the right. For a recording, the part already played is red. */
final class Wave extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Look look;
    private final float[] levels;
    private float played = 1;

    Wave(Context c, Look look, int bars) {
        super(c);
        this.look = look;
        levels = new float[bars];
        java.util.Arrays.fill(levels, -1);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void add(float level) { System.arraycopy(levels, 1, levels, 0, levels.length - 1); levels[levels.length - 1] = level; invalidate(); }
    void clear() { java.util.Arrays.fill(levels, -1); invalidate(); }
    void set(float[] all) { System.arraycopy(all, 0, levels, 0, levels.length); invalidate(); }
    void played(float share) { played = share; invalidate(); }

    @Override protected void onDraw(Canvas g) {
        float wide = look.dp(3), step = (getWidth() - wide) / (levels.length - 1), middle = getHeight() / 2f;
        for (int i = 0; i < levels.length; i++) {
            // -1 is where nothing was heard yet
            float tall = Math.max(wide, levels[i] * getHeight());
            paint.setColor(levels[i] < 0 || (i + 0.5f) / levels.length > played ? look.rest : look.red);
            g.drawRoundRect(i * step, middle - tall / 2, i * step + wide, middle + tall / 2, wide / 2, wide / 2, paint);
        }
    }
}

package xyz.sdxrnx.bloodasr;

import java.util.ArrayList;
import java.util.List;

/** A word, and when it was said, in seconds. */
final class Word {
    final String text;
    final double from, to;

    Word(String text, double from, double to) { this.text = text; this.from = from; this.to = to; }

    static boolean ends(String w) { return !w.isEmpty() && ".?!…。？！؟۔।։။።".indexOf(w.charAt(w.length() - 1)) >= 0; }

    /** Whether text is written from right to left. */
    static boolean goesLeft(CharSequence text) {
        int left = 0, all = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x590 && c <= 0x8ff) left++;
            if (Character.isLetter(c)) all++;
        }
        return left * 2 > all;
    }

    /** Chinese and Japanese have no spaces between words. */
    static String gap(String near) {
        for (int i = 0; i < near.length(); i++) {
            char c = near.charAt(i);
            if (Character.isLetter(c)) return c >= 0x3040 && c <= 0x30ff || c >= 0x4e00 && c <= 0x9fff ? "" : " ";
        }
        return " ";
    }

    static String join(List<Word> words) {
        StringBuilder out = new StringBuilder();
        for (Word w : words) {
            if (out.length() > 0) out.append(gap(w.text));
            out.append(w.text);
        }
        return out.toString();
    }

    /** A new paragraph begins after a pause, where the writing changes its direction, or once one is long. */
    static List<List<Word>> paragraphs(List<Word> words) {
        List<List<Word>> all = new ArrayList<>();
        int size = 0;
        Word before = null;
        for (Word w : words) {
            boolean turns = before != null && ends(before.text) && hasLetter(w.text) && goesLeft(w.text) != goesLeft(before.text);
            if (before == null || turns || w.from - before.to > 1.4 || size > 220 && ends(before.text)) { all.add(new ArrayList<>()); size = 0; }
            all.get(all.size() - 1).add(w);
            size += w.text.length() + 1;
            before = w;
        }
        return all;
    }

    private static boolean hasLetter(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return true;
        return false;
    }

    /** Subtitles: at most two lines and six seconds each. */
    static String subtitles(List<Word> words) {
        List<List<Word>> cues = new ArrayList<>();
        for (Word w : words) {
            List<Word> c = cues.isEmpty() ? null : cues.get(cues.size() - 1);
            int size = c == null ? 0 : join(c).length() + 1 + w.text.length();
            Word last = c == null ? null : c.get(c.size() - 1);
            if (c == null || size > 80 || w.to - c.get(0).from > 6 || w.from - last.to > 0.9 || ends(last.text) && size > 40) cues.add(c = new ArrayList<>());
            c.add(w);
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < cues.size(); i++) {
            List<Word> c = cues.get(i);
            double from = c.get(0).from;
            out.append(i + 1).append('\n').append(time(from)).append(" --> ").append(time(Math.max(c.get(c.size() - 1).to, from + 0.8))).append('\n').append(join(c)).append("\n\n");
        }
        return out.toString();
    }

    private static String time(double seconds) {
        long ms = Math.round(Math.max(0, seconds) * 1000);
        return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d,%03d", ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, ms % 1000);
    }
}

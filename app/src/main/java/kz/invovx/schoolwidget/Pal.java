package kz.invovx.schoolwidget;

import android.content.Context;

/** Colours. One accent colour the user picks, everything else is calm graphite. */
public final class Pal {
    private Pal() {}

    public static final int BG = 0xFF101115;
    public static final int SURF = 0xFF1A1B21;
    public static final int SURF2 = 0xFF24252D;
    public static final int LINE = 0xFF2E3039;
    public static final int TEXT = 0xFFF3F4F6;
    public static final int SUB = 0xFF9CA3AF;
    public static final int DIM = 0xFF6B7280;
    public static final int AMBER = 0xFFFBBF77;
    public static final int GOOD = 0xFF86EFAC;
    public static final int BAD = 0xFFFCA5A5;

    public static final int[] ACCENTS = {
            0xFFA5B4FC, // лаванда
            0xFF7DD3FC, // небо
            0xFF6EE7B7, // мята
            0xFFBEF264, // лайм
            0xFFFDBA74, // персик
            0xFFF9A8D4, // роза
            0xFFE5E7EB, // белый
    };
    public static final String[] NAMES = {"Лаванда", "Небо", "Мята", "Лайм", "Персик", "Роза", "Белый"};

    public static int accent(Context c) {
        int i = Store.accentIndex(c);
        if (i < 0 || i >= ACCENTS.length) i = 0;
        return ACCENTS[i];
    }

    /** Same colour, see-through: for soft backgrounds behind accent text. */
    public static int soft(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}

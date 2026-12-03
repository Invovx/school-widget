package kz.invovx.schoolwidget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

/** Small view builders so screens read like a layout, not like plumbing. */
public final class Ui {
    public final Context c;
    public int accent;

    public Ui(Context c) {
        this.c = c;
        this.accent = Pal.accent(c);
    }

    public int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    public GradientDrawable round(int color, float r, int stroke) {
        GradientDrawable g = round(color, r);
        g.setStroke(dp(1), stroke);
        return g;
    }

    public Drawable ripple(Drawable bg) {
        return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), bg, null);
    }

    public TextView text(String s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (weight == 1) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (weight == 2) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return t;
    }

    public TextView one(String s, float sp, int color, int weight) {
        TextView t = text(s, sp, color, weight);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    public LinearLayout v() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public LinearLayout h() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public LinearLayout.LayoutParams top(int w, int h, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(topDp);
        return p;
    }

    public LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, -2, w);
    }

    public LinearLayout card() {
        LinearLayout l = v();
        l.setPadding(dp(18), dp(16), dp(18), dp(16));
        l.setBackground(round(Pal.SURF, 22));
        return l;
    }

    public TextView section(String s) {
        TextView t = text(s.toUpperCase(), 12, Pal.DIM, 2);
        t.setLetterSpacing(0.1f);
        t.setPadding(dp(6), dp(26), 0, dp(10));
        return t;
    }

    public TextView pill(String s, int fg, int bg) {
        TextView t = one(s, 12, fg, 2);
        t.setLetterSpacing(0.06f);
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        t.setBackground(round(bg, 20));
        return t;
    }

    /** Primary (accent) or secondary (graphite) button. */
    public TextView button(String s, boolean primary) {
        TextView t = one(s, 15, primary ? Pal.BG : Pal.TEXT, 1);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(14), dp(16), dp(14));
        t.setBackground(ripple(round(primary ? accent : Pal.SURF2, 16)));
        t.setClickable(true);
        return t;
    }

    public TextView chip(String s, boolean on) {
        TextView t = one(s, 14, on ? Pal.BG : Pal.SUB, 1);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(4), dp(9), dp(4), dp(9));
        t.setBackground(ripple(round(on ? accent : Pal.SURF, 14)));
        t.setClickable(true);
        return t;
    }

    public ProgressBar progress(int color) {
        ProgressBar p = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        GradientDrawable track = round(0x22FFFFFF, 4);
        GradientDrawable fill = round(color, 4);
        ClipDrawable clip = new ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{track, clip});
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        p.setProgressDrawable(ld);
        p.setMax(1000);
        return p;
    }

    public Switch toggle(String s, boolean on) {
        Switch w = new Switch(c);
        w.setText(s);
        w.setTextColor(Pal.TEXT);
        w.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        w.setChecked(on);
        w.setPadding(0, dp(8), 0, dp(8));
        int[][] st = {{android.R.attr.state_checked}, {}};
        w.setThumbTintList(new ColorStateList(st, new int[]{accent, 0xFFB0B3BA}));
        w.setTrackTintList(new ColorStateList(st, new int[]{Pal.soft(accent, 0x66), 0xFF3A3C45}));
        return w;
    }

    public EditText input(String hint, String value, boolean multi) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(Pal.TEXT);
        e.setHintTextColor(Pal.DIM);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setBackground(round(Pal.SURF2, 14));
        int type = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        if (multi) type |= android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        e.setInputType(type);
        return e;
    }

    public View gap(int dpH) {
        View s = new View(c);
        s.setLayoutParams(new LinearLayout.LayoutParams(1, dp(dpH)));
        return s;
    }

    public TextView emojiBox(String emoji, float size, int box) {
        TextView t = text(emoji.isEmpty() ? "📚" : emoji, size, Pal.TEXT, 0);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(Pal.SURF2, box / 3f));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(box), dp(box)));
        return t;
    }
}

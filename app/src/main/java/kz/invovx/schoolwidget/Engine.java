package kz.invovx.schoolwidget;

import android.content.Context;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/** Works out what is happening right now and what comes next. */
public final class Engine {
    private Engine() {}

    public static final int NOW = 0, BREAK = 1, NEXT = 2, DONE = 3, EMPTY = 4;

    public static final int GREEN = 0xFF7EE0A1;
    public static final int AMBER = 0xFFF5C26B;
    public static final int BLUE = 0xFF8AB4F8;
    public static final int GREY = 0xFF9AA0A6;

    private static final String[] SHORT = {"", "ВС", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ"};
    private static final String[] FULL = {"", "в воскресенье", "в понедельник", "во вторник",
            "в среду", "в четверг", "в пятницу", "в субботу"};

    public static class State {
        public int mode = EMPTY;
        public Item main;
        public String label = "РАСПИСАНИЕ";
        public String countPrefix = "";
        public String timeText = "";
        public String bottom = "";
        public String upLabel = "ДАЛЬШЕ";
        public long targetMs = 0;      // countdown target, 0 = no countdown
        public boolean showChrono = false;
        public int progress = -1;      // -1 = hidden
        public int accent = Pal.SUB;
        public List<Item> upcoming = new ArrayList<>();
    }

    public static List<Item> items(Map<Integer, List<Item>> week, int dow, boolean vacation) {
        List<Item> src = week.get(dow);
        List<Item> out = new ArrayList<>();
        if (src == null) return out;
        for (Item it : src) {
            if (vacation && it.isSchool()) continue;
            out.add(it);
        }
        return out;
    }

    private static List<Item> after(List<Item> l, Item ref, int max) {
        List<Item> out = new ArrayList<>();
        int i = l.indexOf(ref);
        for (int j = i + 1; j < l.size() && out.size() < max; j++) out.add(l.get(j));
        return out;
    }

    public static long midnight(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static State compute(Context ctx, long now) {
        Map<Integer, List<Item>> week = Store.week(ctx);
        boolean vac = Store.vacation(ctx);

        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(midnight(now));
        long mid = c.getTimeInMillis();
        int dow = c.get(Calendar.DAY_OF_WEEK);
        List<Item> today = items(week, dow, vac);
        double nm = (now - mid) / 60000.0;

        State s = new State();
        Item cur = null, next = null, prev = null;
        for (Item it : today) {
            if (it.start <= nm && nm < it.end && cur == null) cur = it;
            if (it.end <= nm) prev = it;
            if (it.start > nm && next == null) next = it;
        }

        if (cur != null) {
            s.mode = NOW;
            s.main = cur;
            s.label = "● СЕЙЧАС" + (cur.kind == Item.LESSON ? " · " + cur.no + " УРОК" : "");
            s.countPrefix = "осталось ";
            s.targetMs = mid + cur.end * 60000L;
            s.showChrono = true;
            s.progress = clamp((int) ((nm - cur.start) * 100 / Math.max(1, cur.end - cur.start)));
            s.accent = Pal.accent(ctx);
            s.upcoming = after(today, cur, 2);
        } else if (next != null) {
            s.main = next;
            s.targetMs = mid + next.start * 60000L;
            s.showChrono = true;
            if (prev != null && prev.isSchool() && next.isSchool() && next.start - prev.end <= 25) {
                s.mode = BREAK;
                s.label = "☕ ПЕРЕМЕНА" + (next.kind == Item.LESSON ? " · ДАЛЕЕ " + next.no + " УРОК" : "");
                s.countPrefix = "начнётся через ";
                s.progress = clamp((int) ((nm - prev.end) * 100 / Math.max(1, next.start - prev.end)));
                s.accent = Pal.AMBER;
            } else {
                s.mode = NEXT;
                s.label = "СЛЕДУЮЩЕЕ" + (next.kind == Item.LESSON ? " · " + next.no + " УРОК" : "");
                s.countPrefix = "через ";
                s.accent = Pal.accent(ctx);
            }
            s.upcoming = after(today, next, 2);
        } else {
            for (int d = 1; d <= 7; d++) {
                Calendar n = (Calendar) c.clone();
                n.add(Calendar.DAY_OF_MONTH, d);
                int ndow = n.get(Calendar.DAY_OF_WEEK);
                List<Item> l = items(week, ndow, vac);
                if (l.isEmpty()) continue;
                Item first = l.get(0);
                s.mode = DONE;
                s.main = first;
                s.label = today.isEmpty() ? "СВОБОДНЫЙ ДЕНЬ 🌿" : "НА СЕГОДНЯ ВСЁ ✓";
                s.countPrefix = (d == 1 ? "завтра" : FULL[ndow]) + " в " + Item.hm(first.start);
                s.upLabel = (d == 1 ? "ЗАВТРА" : SHORT[ndow]);
                s.upcoming = after(l, first, 2);
                s.accent = Pal.SUB;
                // only count down live when it's less than 12 hours away
                long target = n.getTimeInMillis() + first.start * 60000L;
                if (target - now < 12 * 3600_000L) {
                    s.targetMs = target;
                    s.showChrono = true;
                    s.countPrefix = "через ";
                }
                break;
            }
        }

        if (s.main != null) {
            s.timeText = Item.hm(s.main.start) + "–" + Item.hm(s.main.end);
            if ((s.mode == NOW || s.mode == BREAK) && s.main.isSchool()) {
                StringBuilder b = new StringBuilder();
                for (Item it : today) {
                    if (!it.isSchool()) continue;
                    if (b.length() > 0) b.append(' ');
                    if (it.end <= nm) b.append('●');
                    else if (it.start <= nm) b.append('━');
                    else b.append('○');
                }
                s.bottom = b.toString();
            }
            if (s.main.isSchool()) {
                String hw = Store.homework(ctx, s.main.title);
                if (!hw.isEmpty()) s.bottom = "📝 " + hw;
            }
        }
        return s;
    }

    /** Does this list contain PE or training (need sport clothes)? */
    public static String kit(List<Item> l) {
        List<String> what = new ArrayList<>();
        for (Item it : l) {
            String t = it.title.toLowerCase();
            if ((t.contains("физ") && t.contains("культ")) || t.contains("трениров")) {
                if (!what.contains(it.title)) what.add(it.title.toLowerCase());
            }
        }
        if (what.isEmpty()) return "";
        return android.text.TextUtils.join(" и ", what);
    }

    private static final String[] IN = {"", "в вс", "в пн", "во вт", "в ср", "в чт", "в пт", "в сб"};

    /** When is the next lesson of this subject: "сегодня", "завтра", "в пн". */
    public static String nextLesson(Context ctx, String subject) {
        Map<Integer, List<Item>> week = Store.week(ctx);
        long now = System.currentTimeMillis();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(midnight(now));
        double nm = (now - c.getTimeInMillis()) / 60000.0;
        for (int d = 0; d <= 7; d++) {
            Calendar n = (Calendar) c.clone();
            n.add(Calendar.DAY_OF_MONTH, d);
            int dow = n.get(Calendar.DAY_OF_WEEK);
            List<Item> l = week.get(dow);
            if (l == null) continue;
            for (Item it : l) {
                if (it.kind != Item.LESSON || !it.title.equals(subject)) continue;
                if (d == 0 && it.start <= nm) continue;
                if (d == 0) return "сегодня";
                if (d == 1) return "завтра";
                return IN[dow];
            }
        }
        return "";
    }

    /** Sort weight for nextLesson(): today=0, tomorrow=1 ... none=99. */
    public static int nextLessonDays(Context ctx, String subject) {
        Map<Integer, List<Item>> week = Store.week(ctx);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(midnight(System.currentTimeMillis()));
        for (int d = 0; d <= 7; d++) {
            Calendar n = (Calendar) c.clone();
            n.add(Calendar.DAY_OF_MONTH, d);
            List<Item> l = week.get(n.get(Calendar.DAY_OF_WEEK));
            if (l == null) continue;
            for (Item it : l) if (it.kind == Item.LESSON && it.title.equals(subject)) return d;
        }
        return 99;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(100, v));
    }

    /** "1 ч 05 мин" / "23 мин" / "45 сек" for the app screen. */
    public static String left(long ms) {
        if (ms < 0) ms = 0;
        long sec = ms / 1000;
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        if (h > 0) return h + " ч " + String.format(java.util.Locale.US, "%02d", m) + " мин";
        return String.format(java.util.Locale.US, "%d:%02d", m, s);
    }
}

package kz.invovx.schoolwidget;

import android.app.Activity;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int T_TODAY = 0, T_SCHOOL = 1, T_ACTS = 2, T_STUDY = 3, T_SETTINGS = 4;
    private static final String[] NAV = {"Сегодня", "Школа", "Занятия", "Учёба", "Настройки"};
    private static final int[] NAV_ICON = {R.drawable.ic_today, R.drawable.ic_school,
            R.drawable.ic_activity, R.drawable.ic_study, R.drawable.ic_settings};

    private static final String[] DAY_SHORT = {"", "Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"};
    private static final String[] DAY_NAME = {"", "Воскресенье", "Понедельник", "Вторник",
            "Среда", "Четверг", "Пятница", "Суббота"};
    private static final int[] WEEK = {Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY};
    private static final String[] MONTHS = {"января", "февраля", "марта", "апреля", "мая", "июня",
            "июля", "августа", "сентября", "октября", "ноября", "декабря"};

    private Ui u;
    private int tab = T_TODAY;
    private int schoolDow, actDow, studySeg;
    private FrameLayout content;
    private LinearLayout nav;

    // live views
    private TextView liveCount, focusTime, focusLabel;
    private ProgressBar liveProg, focusProg;
    private String liveKey = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tick();
            handler.postDelayed(this, 1000);
        }
    };

    // ================================================================ lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        schoolDow = today == Calendar.SUNDAY ? Calendar.MONDAY : today;
        actDow = today;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Pal.BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);

        if (Store.remind(this) || Store.remindSchool(this) || Store.evening(this)) askNotifPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        show(tab);
        handler.post(ticker);
        WidgetProvider.updateAll(this);
        Reminders.schedule(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    @Override
    public void onBackPressed() {
        if (tab != T_TODAY) show(T_TODAY);
        else super.onBackPressed();
    }

    private void show(int t) {
        tab = t;
        u = new Ui(this);
        liveCount = null;
        liveProg = null;
        focusTime = null;
        focusProg = null;
        focusLabel = null;
        content.removeAllViews();

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = u.v();
        col.setPadding(u.dp(18), u.dp(26), u.dp(18), u.dp(28));
        sv.addView(col);
        content.addView(sv);

        switch (t) {
            case T_TODAY: today(col); break;
            case T_SCHOOL: school(col); break;
            case T_ACTS: activities(col); break;
            case T_STUDY: study(col); break;
            default: settings(col); break;
        }
        renderNav();
    }

    private void refresh() {
        show(tab);
        WidgetProvider.updateAll(this);
        Reminders.schedule(this);
    }

    // ================================================================ navigation

    private void renderNav() {
        nav.removeAllViews();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Pal.SURF);
        nav.setBackground(bg);
        nav.setPadding(u.dp(6), u.dp(8), u.dp(6), u.dp(10));
        for (int i = 0; i < NAV.length; i++) {
            final int idx = i;
            boolean on = i == tab;
            LinearLayout it = u.v();
            it.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView ic = new ImageView(this);
            ic.setImageResource(NAV_ICON[i]);
            ic.setColorFilter(on ? u.accent : Pal.DIM, PorterDuff.Mode.SRC_IN);
            ic.setPadding(u.dp(18), u.dp(5), u.dp(18), u.dp(5));
            if (on) ic.setBackground(u.round(Pal.soft(u.accent, 0x2E), 16));
            it.addView(ic, new LinearLayout.LayoutParams(u.dp(60), u.dp(32)));
            TextView l = u.one(NAV[i], 11, on ? Pal.TEXT : Pal.DIM, on ? 1 : 0);
            l.setPadding(0, u.dp(4), 0, 0);
            it.addView(l);
            it.setOnClickListener(v -> show(idx));
            nav.addView(it, u.weight(1));
        }
    }

    private void header(LinearLayout col, String title, String sub) {
        col.addView(u.text(title, 30, Pal.TEXT, 2));
        if (sub != null) {
            TextView s = u.text(sub, 14, Pal.SUB, 0);
            s.setPadding(0, u.dp(2), 0, 0);
            col.addView(s);
        }
    }

    // ================================================================ TODAY

    private void today(LinearLayout col) {
        Calendar c = Calendar.getInstance();
        header(col, "Сегодня", DAY_NAME[c.get(Calendar.DAY_OF_WEEK)] + ", "
                + c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)]
                + (Store.vacation(this) ? " · каникулы" : ""));

        long now = System.currentTimeMillis();
        Engine.State s = Engine.compute(this, now);
        liveKey = key(s);

        // ---- now card
        LinearLayout card = u.card();
        card.setPadding(u.dp(20), u.dp(18), u.dp(20), u.dp(20));
        LinearLayout.LayoutParams cp = u.top(-1, -2, 18);
        col.addView(card, cp);

        LinearLayout pillRow = u.h();
        pillRow.addView(u.pill(s.label, s.accent, Pal.soft(s.accent, 0x24)));
        card.addView(pillRow);

        if (s.main == null) {
            card.addView(u.text("Расписание пустое", 22, Pal.TEXT, 2), u.top(-2, -2, 14));
            card.addView(u.text("Добавь уроки во вкладке «Школа»", 14, Pal.SUB, 0));
        } else {
            Item m = s.main;
            LinearLayout row = u.h();
            row.addView(u.emojiBox(m.emoji, 26, 54));
            LinearLayout tc = u.v();
            tc.setPadding(u.dp(14), 0, 0, 0);
            tc.addView(u.text(m.title, 21, Pal.TEXT, 2));
            String sub = m.kind == Item.ACTIVITY ? m.sub() : m.sub().replace(" · ", "  ·  ");
            tc.addView(u.one(sub, 13, Pal.SUB, 0));
            row.addView(tc, u.weight(1));
            card.addView(row, u.top(-1, -2, 16));

            card.addView(u.text(Item.hm(m.start) + " – " + Item.hm(m.end), 34, Pal.TEXT, 2), u.top(-2, -2, 16));
            liveCount = u.text("", 16, s.accent, 1);
            card.addView(liveCount);
            if (s.progress >= 0) {
                liveProg = u.progress(s.accent);
                card.addView(liveProg, u.top(-1, u.dp(6), 14));
            }
            if (m.isSchool()) {
                String hw = Store.homework(this, m.title);
                TextView hwv = u.text(hw.isEmpty() ? "＋ Записать ДЗ" : "📝  " + hw, 14,
                        hw.isEmpty() ? Pal.DIM : Pal.AMBER, 0);
                hwv.setPadding(u.dp(14), u.dp(10), u.dp(14), u.dp(10));
                hwv.setBackground(u.ripple(u.round(Pal.SURF2, 14)));
                final String subj = m.title;
                hwv.setOnClickListener(v -> homeworkSheet(subj));
                card.addView(hwv, u.top(-1, -2, 16));
            }
        }
        tick();

        // ---- the day
        boolean tomorrow = s.mode == Engine.DONE;
        List<Item> list;
        String dayTitle;
        int dow;
        if (tomorrow) {
            Calendar n = Calendar.getInstance();
            n.add(Calendar.DAY_OF_MONTH, 1);
            dow = n.get(Calendar.DAY_OF_WEEK);
            dayTitle = "Завтра · " + DAY_NAME[dow];
        } else {
            dow = c.get(Calendar.DAY_OF_WEEK);
            dayTitle = "План на день";
        }
        list = Engine.items(Store.week(this), dow, Store.vacation(this));

        String kit = Engine.kit(list);
        if (!kit.isEmpty()) {
            LinearLayout k = u.h();
            k.setPadding(u.dp(16), u.dp(14), u.dp(16), u.dp(14));
            k.setBackground(u.round(Pal.soft(Pal.AMBER, 0x1C), 18));
            k.addView(u.text("👟", 20, Pal.TEXT, 0));
            TextView kt = u.text((tomorrow ? "Завтра " : "Сегодня ") + kit + " — не забудь форму", 14, Pal.AMBER, 1);
            kt.setPadding(u.dp(12), 0, 0, 0);
            k.addView(kt, u.weight(1));
            col.addView(k, u.top(-1, -2, 12));
        }

        col.addView(u.section(dayTitle));
        if (list.isEmpty()) {
            col.addView(empty("Свободный день 🌿"));
        } else {
            double nm = (now - Engine.midnight(now)) / 60000.0;
            for (Item it : list) {
                boolean past = !tomorrow && it.end <= nm;
                boolean cur = !tomorrow && it.start <= nm && nm < it.end;
                col.addView(timelineRow(it, past, cur), u.top(-1, -2, 6));
            }
        }
    }

    private String key(Engine.State s) {
        return s.mode + ":" + (s.main == null ? "-" : s.main.start + s.main.title);
    }

    private View timelineRow(Item it, boolean past, boolean cur) {
        LinearLayout row = u.h();
        row.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12));
        row.setBackground(cur ? u.round(Pal.SURF, 18, Pal.soft(u.accent, 0x99)) : u.round(Pal.SURF, 18));
        if (past) row.setAlpha(0.4f);

        LinearLayout tc = u.v();
        tc.addView(u.text(Item.hm(it.start), 14, cur ? u.accent : Pal.TEXT, 1));
        tc.addView(u.text(Item.hm(it.end), 12, Pal.DIM, 0));
        row.addView(tc, new LinearLayout.LayoutParams(u.dp(54), -2));

        View bar = new View(this);
        bar.setBackground(u.round(it.isSchool() ? Pal.soft(u.accent, cur ? 0xFF : 0x55) : Pal.soft(Pal.AMBER, 0x88), 2));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(u.dp(3), u.dp(34));
        bp.setMargins(0, 0, u.dp(12), 0);
        row.addView(bar, bp);

        LinearLayout mc = u.v();
        mc.addView(u.one(it.head(), 16, Pal.TEXT, 1));
        String sub;
        if (it.kind == Item.ACTIVITY) sub = "занятие" + (it.room.isEmpty() ? "" : " · " + it.room);
        else if (it.kind == Item.CLASSHOUR) sub = "классный час";
        else sub = it.no + " урок" + (it.room.isEmpty() ? "" : " · каб. " + it.room);
        if (it.isSchool()) {
            String hw = Store.homework(this, it.title);
            if (!hw.isEmpty()) sub += "  ·  📝 есть ДЗ";
        }
        mc.addView(u.one(sub, 12, Pal.SUB, 0));
        row.addView(mc, u.weight(1));
        if (it.isSchool() && it.kind == Item.LESSON) {
            final String subj = it.title;
            row.setOnClickListener(v -> homeworkSheet(subj));
        }
        return row;
    }

    private TextView empty(String s) {
        TextView e = u.text(s, 15, Pal.SUB, 0);
        e.setGravity(Gravity.CENTER);
        e.setPadding(0, u.dp(28), 0, u.dp(28));
        e.setBackground(u.round(Pal.SURF, 18));
        return e;
    }

    // ================================================================ tick

    private void tick() {
        long now = System.currentTimeMillis();
        if (tab == T_TODAY && liveCount != null) {
            Engine.State s = Engine.compute(this, now);
            if (!key(s).equals(liveKey)) {
                show(T_TODAY);
                return;
            }
            if (s.showChrono && s.targetMs > now) liveCount.setText(s.countPrefix + Engine.left(s.targetMs - now));
            else liveCount.setText(s.countPrefix);
            if (liveProg != null && s.main != null) {
                long mid = Engine.midnight(now);
                double nm = (now - mid) / 60000.0;
                double from, to;
                if (s.mode == Engine.NOW) {
                    from = s.main.start;
                    to = s.main.end;
                } else {
                    from = Math.max(0, nm - 1);
                    to = s.main.start;
                    // break: from end of previous lesson
                    for (Item it : Engine.items(Store.week(this), Calendar.getInstance().get(Calendar.DAY_OF_WEEK), Store.vacation(this))) {
                        if (it.end <= nm) from = it.end;
                    }
                }
                int p = (int) ((nm - from) * 1000 / Math.max(0.01, to - from));
                liveProg.setProgress(Math.max(0, Math.min(1000, p)));
            }
        }
        if (tab == T_STUDY && studySeg == 2 && focusTime != null) {
            int mode = Store.focusMode(this);
            long end = Store.focusEnd(this);
            if (mode != 0 && now >= end + 2000) {
                if (mode == 1) Store.focusDone(this, Store.focusLen(this));
                Reminders.stopFocus(this);
                show(T_STUDY);
                return;
            }
            if (mode == 0) return;
            long left = Math.max(0, end - now);
            long sec = left / 1000;
            focusTime.setText(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60));
            int total = (mode == 1 ? Store.focusLen(this) : 5) * 60000;
            if (focusProg != null) focusProg.setProgress((int) ((total - left) * 1000L / Math.max(1, total)));
        }
    }

    // ================================================================ SCHOOL

    private void school(LinearLayout col) {
        header(col, "Школа", "Уроки, звонки и кабинеты");
        col.addView(dayChips(schoolDow, false, d -> {
            schoolDow = d;
            show(T_SCHOOL);
        }), u.top(-1, -2, 18));

        List<Item> all = Store.week(this).get(schoolDow);
        List<Item> l = new ArrayList<>();
        for (Item it : all) if (it.isSchool()) l.add(it);

        if (l.isEmpty()) {
            col.addView(u.section(DAY_NAME[schoolDow]));
            col.addView(empty("Уроков нет"));
        } else {
            int lessons = 0;
            for (Item it : l) if (it.kind == Item.LESSON) lessons++;
            col.addView(u.section(DAY_NAME[schoolDow] + " · " + lessons + " " + Reminders.lessonsWord(lessons)
                    + " · " + Item.hm(l.get(0).start) + "–" + Item.hm(l.get(l.size() - 1).end)));
            Item prev = null;
            for (Item it : l) {
                if (prev != null && it.start > prev.end) {
                    int br = it.start - prev.end;
                    TextView t = u.text((br >= 10 ? "☕ большая перемена " : "перемена ") + br + " мин", 12,
                            br >= 10 ? Pal.AMBER : Pal.DIM, 0);
                    t.setPadding(u.dp(72), u.dp(4), 0, u.dp(4));
                    col.addView(t);
                } else if (prev != null) {
                    col.addView(u.gap(6));
                }
                final int idx = all.indexOf(it);
                View row = editRow(it);
                row.setOnClickListener(v -> editSheet(schoolDow, idx, false));
                col.addView(row);
                prev = it;
            }
        }
        TextView add = u.button("＋  Добавить урок", true);
        add.setOnClickListener(v -> editSheet(schoolDow, -1, false));
        col.addView(add, u.top(-1, -2, 16));

        TextView hint = u.text("Нажми на урок, чтобы изменить время, кабинет, эмодзи или удалить его. "
                + "Если на неделю поставили каникулы — включи их в настройках.", 13, Pal.DIM, 0);
        hint.setPadding(u.dp(6), u.dp(14), u.dp(6), 0);
        col.addView(hint);
    }

    private View editRow(Item it) {
        LinearLayout row = u.h();
        row.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12));
        row.setBackground(u.ripple(u.round(Pal.SURF, 18)));

        LinearLayout tc = u.v();
        tc.addView(u.text(Item.hm(it.start), 14, Pal.TEXT, 1));
        tc.addView(u.text(Item.hm(it.end), 12, Pal.DIM, 0));
        row.addView(tc, new LinearLayout.LayoutParams(u.dp(58), -2));

        TextView em = u.emojiBox(it.emoji, 18, 38);
        row.addView(em);

        LinearLayout mc = u.v();
        mc.setPadding(u.dp(12), 0, 0, 0);
        mc.addView(u.one(it.title, 16, Pal.TEXT, 1));
        String sub;
        if (it.kind == Item.ACTIVITY) sub = it.room.isEmpty() ? "занятие" : it.room;
        else if (it.kind == Item.CLASSHOUR) sub = "классный час" + (it.room.isEmpty() ? "" : " · каб. " + it.room);
        else sub = it.no + " урок" + (it.room.isEmpty() ? "" : " · каб. " + it.room);
        sub += " · " + (it.end - it.start) + " мин";
        mc.addView(u.one(sub, 12, Pal.SUB, 0));
        row.addView(mc, u.weight(1));
        return row;
    }

    interface DayPick {
        void pick(int dow);
    }

    private View dayChips(int sel, boolean sunday, DayPick cb) {
        LinearLayout r = u.h();
        int today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        for (int d : WEEK) {
            if (!sunday && d == Calendar.SUNDAY) continue;
            final int dd = d;
            TextView t = u.chip(DAY_SHORT[d], d == sel);
            if (d == today && d != sel) t.setTextColor(u.accent);
            t.setOnClickListener(v -> cb.pick(dd));
            LinearLayout.LayoutParams p = u.weight(1);
            p.setMargins(u.dp(2), 0, u.dp(2), 0);
            r.addView(t, p);
        }
        return r;
    }

    // ================================================================ ACTIVITIES

    private void activities(LinearLayout col) {
        Map<Integer, List<Item>> w = Store.week(this);
        int count = 0, minutes = 0;
        for (List<Item> l : w.values()) {
            for (Item it : l) {
                if (it.kind == Item.ACTIVITY) {
                    count++;
                    minutes += it.end - it.start;
                }
            }
        }
        header(col, "Занятия", "Кружки, секции, репетиторы");

        LinearLayout stats = u.h();
        stats.addView(stat(String.valueOf(count), "занятий в неделю"), u.weight(1));
        View g = new View(this);
        stats.addView(g, new LinearLayout.LayoutParams(u.dp(10), 1));
        stats.addView(stat(minutes / 60 + " ч " + (minutes % 60 > 0 ? minutes % 60 + " м" : ""), "в неделю всего"), u.weight(1));
        col.addView(stats, u.top(-1, -2, 18));

        col.addView(dayChips(actDow, true, d -> {
            actDow = d;
            show(T_ACTS);
        }), u.top(-1, -2, 14));

        List<Item> all = w.get(actDow);
        col.addView(u.section(DAY_NAME[actDow]));
        boolean anyAct = false;
        for (Item it : all) {
            if (it.kind != Item.ACTIVITY) continue;
            anyAct = true;
            final int idx = all.indexOf(it);
            View row = editRow(it);
            row.setOnClickListener(v -> editSheet(actDow, idx, true));
            col.addView(row, u.top(-1, -2, 6));
        }
        if (!anyAct) col.addView(empty("В этот день занятий нет"));

        TextView add = u.button("＋  Добавить занятие", true);
        add.setOnClickListener(v -> editSheet(actDow, -1, true));
        col.addView(add, u.top(-1, -2, 16));
    }

    private View stat(String big, String small) {
        LinearLayout c = u.card();
        c.addView(u.one(big, 24, u.accent, 2));
        c.addView(u.one(small, 12, Pal.SUB, 0));
        return c;
    }

    // ================================================================ STUDY

    private void study(LinearLayout col) {
        header(col, "Учёба", null);
        String[] segs = {"Домашка", "Оценки", "Фокус"};
        LinearLayout seg = u.h();
        seg.setPadding(u.dp(4), u.dp(4), u.dp(4), u.dp(4));
        seg.setBackground(u.round(Pal.SURF, 16));
        for (int i = 0; i < segs.length; i++) {
            final int idx = i;
            TextView t = u.one(segs[i], 14, i == studySeg ? Pal.TEXT : Pal.SUB, 1);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, u.dp(9), 0, u.dp(9));
            if (i == studySeg) t.setBackground(u.round(Pal.SURF2, 12));
            t.setOnClickListener(v -> {
                studySeg = idx;
                show(T_STUDY);
            });
            seg.addView(t, u.weight(1));
        }
        col.addView(seg, u.top(-1, -2, 16));

        if (studySeg == 0) homeworkList(col);
        else if (studySeg == 1) gradesList(col);
        else focus(col);
    }

    private void homeworkList(LinearLayout col) {
        List<String> subs = Store.subjects(this);
        List<String> with = new ArrayList<>(), without = new ArrayList<>();
        for (String s : subs) (Store.homework(this, s).isEmpty() ? without : with).add(s);
        Collections.sort(with, (a, b) -> Engine.nextLessonDays(this, a) - Engine.nextLessonDays(this, b));

        col.addView(u.section(with.isEmpty() ? "Заданий нет — красавчик" : "Задано · " + with.size()));
        for (String s : with) col.addView(hwRow(s, true), u.top(-1, -2, 6));
        col.addView(u.section("Остальные предметы"));
        for (String s : without) col.addView(hwRow(s, false), u.top(-1, -2, 6));
    }

    private View hwRow(String subject, boolean has) {
        LinearLayout row = u.h();
        row.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12));
        row.setBackground(u.ripple(u.round(Pal.SURF, 18)));
        row.addView(u.emojiBox(Defaults.emoji(subject), 18, 38));
        LinearLayout mc = u.v();
        mc.setPadding(u.dp(12), 0, u.dp(8), 0);
        mc.addView(u.one(subject, 16, Pal.TEXT, 1));
        if (has) {
            TextView hw = u.text(Store.homework(this, subject), 13, Pal.AMBER, 0);
            hw.setMaxLines(3);
            mc.addView(hw);
        } else {
            mc.addView(u.one("нет задания", 12, Pal.DIM, 0));
        }
        row.addView(mc, u.weight(1));
        String when = Engine.nextLesson(this, subject);
        if (!when.isEmpty()) row.addView(u.pill(when, has ? u.accent : Pal.SUB, has ? Pal.soft(u.accent, 0x22) : Pal.SURF2));
        row.setOnClickListener(v -> homeworkSheet(subject));
        return row;
    }

    private int gradeColor(double avg) {
        if (avg <= 0) return Pal.DIM;
        if (avg >= 4.5) return Pal.GOOD;
        if (avg >= 3.5) return u.accent;
        return Pal.AMBER;
    }

    private void gradesList(LinearLayout col) {
        List<String> subs = Store.subjects(this);
        List<Integer> all = new ArrayList<>();
        for (String s : subs) all.addAll(Store.grades(this, s));
        double avg = Store.avg(all);

        LinearLayout top = u.card();
        top.setPadding(u.dp(20), u.dp(18), u.dp(20), u.dp(18));
        top.addView(u.text("Средний балл", 13, Pal.SUB, 0));
        top.addView(u.text(avg > 0 ? String.format(Locale.US, "%.2f", avg) : "—", 40, gradeColor(avg), 2));
        top.addView(u.text(all.isEmpty() ? "Нажми на предмет и поставь первую оценку"
                : all.size() + " оценок по " + subs.size() + " предметам", 13, Pal.DIM, 0));
        col.addView(top, u.top(-1, -2, 16));

        col.addView(u.section("Предметы"));
        for (String s : subs) {
            List<Integer> g = Store.grades(this, s);
            double a = Store.avg(g);
            LinearLayout row = u.h();
            row.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12));
            row.setBackground(u.ripple(u.round(Pal.SURF, 18)));
            row.addView(u.emojiBox(Defaults.emoji(s), 18, 38));
            LinearLayout mc = u.v();
            mc.setPadding(u.dp(12), 0, u.dp(8), 0);
            mc.addView(u.one(s, 16, Pal.TEXT, 1));
            StringBuilder last = new StringBuilder();
            for (int i = Math.max(0, g.size() - 10); i < g.size(); i++) last.append(g.get(i)).append("  ");
            mc.addView(u.one(g.isEmpty() ? "нет оценок" : last.toString().trim(), 13, g.isEmpty() ? Pal.DIM : Pal.SUB, 0));
            row.addView(mc, u.weight(1));
            TextView av = u.text(a > 0 ? String.format(Locale.US, "%.1f", a) : "—", 20, gradeColor(a), 2);
            row.addView(av);
            row.setOnClickListener(v -> gradeSheet(s));
            col.addView(row, u.top(-1, -2, 6));
        }
    }

    private void focus(LinearLayout col) {
        int mode = Store.focusMode(this);
        LinearLayout card = u.card();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(u.dp(20), u.dp(26), u.dp(20), u.dp(24));
        col.addView(card, u.top(-1, -2, 16));

        focusLabel = u.pill(mode == 1 ? "ФОКУС" : mode == 2 ? "ПЕРЕРЫВ" : "ГОТОВ",
                mode == 2 ? Pal.AMBER : u.accent, Pal.soft(mode == 2 ? Pal.AMBER : u.accent, 0x24));
        card.addView(focusLabel);
        int len = Store.focusLen(this);
        focusTime = u.text(mode == 0 ? String.format(Locale.US, "%02d:00", len) : "", 64, Pal.TEXT, 2);
        focusTime.setGravity(Gravity.CENTER);
        card.addView(focusTime, u.top(-2, -2, 10));
        focusProg = u.progress(mode == 2 ? Pal.AMBER : u.accent);
        card.addView(focusProg, u.top(-1, u.dp(6), 6));

        if (mode == 0) {
            LinearLayout lens = u.h();
            int[] opts = {15, 25, 45, 60};
            for (int o : opts) {
                final int oo = o;
                TextView t = u.chip(o + " мин", o == len);
                t.setOnClickListener(v -> {
                    Store.setFocusLen(this, oo);
                    show(T_STUDY);
                });
                LinearLayout.LayoutParams p = u.weight(1);
                p.setMargins(u.dp(3), 0, u.dp(3), 0);
                lens.addView(t, p);
            }
            card.addView(lens, u.top(-1, -2, 20));
            TextView go = u.button("Начать фокус", true);
            go.setOnClickListener(v -> {
                askNotifPermission();
                Reminders.startFocus(this, 1, Store.focusLen(this));
                show(T_STUDY);
            });
            card.addView(go, u.top(-1, -2, 14));
            TextView rest = u.button("Перерыв 5 минут", false);
            rest.setOnClickListener(v -> {
                Reminders.startFocus(this, 2, 5);
                show(T_STUDY);
            });
            card.addView(rest, u.top(-1, -2, 8));
        } else {
            TextView stop = u.button("Остановить", false);
            stop.setOnClickListener(v -> {
                Reminders.stopFocus(this);
                show(T_STUDY);
            });
            card.addView(stop, u.top(-1, -2, 20));
            TextView note = u.text("Можно закрыть приложение — когда время выйдет, придёт уведомление.", 12, Pal.DIM, 0);
            note.setGravity(Gravity.CENTER);
            card.addView(note, u.top(-1, -2, 10));
        }

        LinearLayout stats = u.h();
        stats.addView(stat(String.valueOf(Store.focusCount(this)), "сессий сегодня"), u.weight(1));
        stats.addView(new View(this), new LinearLayout.LayoutParams(u.dp(10), 1));
        int fm = Store.focusMinutesToday(this);
        stats.addView(stat(fm / 60 > 0 ? fm / 60 + " ч " + fm % 60 + " м" : fm + " мин", "учёбы сегодня"), u.weight(1));
        col.addView(stats, u.top(-1, -2, 12));

        TextView how = u.text("Как работает: ставишь таймер, убираешь телефон и занимаешься без отвлечений. "
                + "После сессии — короткий перерыв. 3–4 сессии подряд дают больше, чем час «вполглаза».", 13, Pal.DIM, 0);
        how.setPadding(u.dp(6), u.dp(16), u.dp(6), 0);
        col.addView(how);
        tick();
    }

    // ================================================================ SETTINGS

    private void settings(LinearLayout col) {
        header(col, "Настройки", null);

        col.addView(u.section("Цвет"));
        LinearLayout colors = u.card();
        LinearLayout dots = u.h();
        int sel = Store.accentIndex(this);
        for (int i = 0; i < Pal.ACCENTS.length; i++) {
            final int idx = i;
            FrameLayout f = new FrameLayout(this);
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Pal.ACCENTS[i]);
            if (i == sel) g.setStroke(u.dp(3), Pal.TEXT);
            dot.setBackground(g);
            f.addView(dot, new FrameLayout.LayoutParams(u.dp(34), u.dp(34), Gravity.CENTER));
            f.setOnClickListener(v -> {
                Store.setAccentIndex(this, idx);
                refresh();
            });
            dots.addView(f, new LinearLayout.LayoutParams(0, u.dp(42), 1));
        }
        colors.addView(dots);
        colors.addView(u.text(Pal.NAMES[Math.max(0, Math.min(sel, Pal.NAMES.length - 1))] + " — красится приложение и виджеты",
                13, Pal.SUB, 0), u.top(-2, -2, 8));
        col.addView(colors);

        col.addView(u.section("Виджет"));
        LinearLayout wc = u.card();
        wc.addView(u.text("Фон", 13, Pal.SUB, 0));
        LinearLayout bgRow = u.h();
        boolean glass = Store.glass(this);
        TextView dark = u.chip("Тёмный", !glass);
        TextView gl = u.chip("Полупрозрачный", glass);
        dark.setOnClickListener(v -> {
            Store.setGlass(this, false);
            refresh();
        });
        gl.setOnClickListener(v -> {
            Store.setGlass(this, true);
            refresh();
        });
        LinearLayout.LayoutParams p1 = u.weight(1);
        p1.setMargins(0, 0, u.dp(4), 0);
        LinearLayout.LayoutParams p2 = u.weight(1);
        p2.setMargins(u.dp(4), 0, 0, 0);
        bgRow.addView(dark, p1);
        bgRow.addView(gl, p2);
        wc.addView(bgRow, u.top(-1, -2, 8));
        TextView addBig = u.button("Добавить большой виджет 4×2", false);
        addBig.setOnClickListener(v -> pin(WidgetProvider.class));
        wc.addView(addBig, u.top(-1, -2, 14));
        TextView addSmall = u.button("Добавить маленький виджет 2×1", false);
        addSmall.setOnClickListener(v -> pin(SmallWidgetProvider.class));
        wc.addView(addSmall, u.top(-1, -2, 8));
        col.addView(wc);

        col.addView(u.section("Режим"));
        LinearLayout mc = u.card();
        Switch vac = u.toggle("Каникулы", Store.vacation(this));
        vac.setOnCheckedChangeListener((b, on) -> {
            Store.setVacation(this, on);
            WidgetProvider.updateAll(this);
            Reminders.schedule(this);
        });
        mc.addView(vac);
        mc.addView(u.text("Школьные уроки прячутся, остаются только твои занятия", 12, Pal.DIM, 0));
        col.addView(mc);

        col.addView(u.section("Уведомления"));
        LinearLayout nc = u.card();
        Switch r1 = u.toggle("Перед занятиями", Store.remind(this));
        r1.setOnCheckedChangeListener((b, on) -> {
            Store.setRemind(this, on);
            if (on) askNotifPermission();
            Reminders.schedule(this);
        });
        nc.addView(r1);
        Switch r2 = u.toggle("Перед первым уроком", Store.remindSchool(this));
        r2.setOnCheckedChangeListener((b, on) -> {
            Store.setRemindSchool(this, on);
            if (on) askNotifPermission();
            Reminders.schedule(this);
        });
        nc.addView(r2);
        nc.addView(u.text("Напоминать за", 13, Pal.SUB, 0), u.top(-2, -2, 8));
        LinearLayout mins = u.h();
        int cur = Store.remindMin(this);
        for (int o : new int[]{5, 10, 15, 30, 60}) {
            final int oo = o;
            TextView t = u.chip(o + "", o == cur);
            t.setOnClickListener(v -> {
                Store.setRemindMin(this, oo);
                refresh();
            });
            LinearLayout.LayoutParams p = u.weight(1);
            p.setMargins(u.dp(2), 0, u.dp(2), 0);
            mins.addView(t, p);
        }
        nc.addView(mins, u.top(-1, -2, 6));
        nc.addView(u.text("минут", 12, Pal.DIM, 0), u.top(-2, -2, 4));

        Switch r3 = u.toggle("Вечером — план на завтра", Store.evening(this));
        r3.setOnCheckedChangeListener((b, on) -> {
            Store.setEvening(this, on);
            if (on) askNotifPermission();
            Reminders.schedule(this);
        });
        nc.addView(r3, u.top(-1, -2, 10));
        TextView eveTime = u.button("Время: " + Item.hm(Store.eveningMin(this)), false);
        eveTime.setOnClickListener(v -> {
            int em = Store.eveningMin(this);
            new TimePickerDialog(this, (tp, hh, mm) -> {
                Store.setEveningMin(this, hh * 60 + mm);
                refresh();
            }, em / 60, em % 60, true).show();
        });
        nc.addView(eveTime, u.top(-1, -2, 6));
        nc.addView(u.text("Сколько уроков, по каким предметам есть ДЗ и нужна ли форма", 12, Pal.DIM, 0), u.top(-2, -2, 6));
        col.addView(nc);

        col.addView(u.section("Чтобы виджет не засыпал"));
        LinearLayout bc = u.card();
        bc.addView(u.text("На Xiaomi система может «заморозить» виджет. Сделай один раз:\n"
                + "1. «Работа в фоне» → Без ограничений\n"
                + "2. «Настройки приложения» → Автозапуск ВКЛ\n"
                + "3. В недавних приложениях опусти карточку вниз → замочек", 13, Pal.SUB, 0));
        TextView bat = u.button("Работа в фоне", false);
        bat.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                openAppSettings();
            }
        });
        bc.addView(bat, u.top(-1, -2, 12));
        TextView app = u.button("Настройки приложения", false);
        app.setOnClickListener(v -> openAppSettings());
        bc.addView(app, u.top(-1, -2, 8));
        col.addView(bc);

        col.addView(u.section("Данные"));
        LinearLayout dc = u.card();
        TextView reset = u.button("Вернуть исходное расписание", false);
        reset.setOnClickListener(v -> confirm("Все изменения в расписании пропадут. ДЗ и оценки останутся.", "Сбросить", () -> {
            Store.resetWeek(this);
            refresh();
        }));
        dc.addView(reset);
        TextView clr = u.button("Очистить все оценки", false);
        clr.setTextColor(Pal.BAD);
        clr.setOnClickListener(v -> confirm("Удалить все оценки по всем предметам?", "Удалить", () -> {
            Store.clearGrades(this);
            refresh();
        }));
        dc.addView(clr, u.top(-1, -2, 8));
        col.addView(dc);

        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        TextView vv = u.text("Расписание " + ver, 12, Pal.DIM, 0);
        vv.setGravity(Gravity.CENTER);
        vv.setPadding(0, u.dp(24), 0, 0);
        col.addView(vv, u.lp(-1, -2));
    }

    // ================================================================ sheets

    private Dialog sheet(String title, View body) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = u.v();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Pal.SURF);
        float r = u.dp(26);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(bg);
        box.setPadding(u.dp(20), u.dp(10), u.dp(20), u.dp(24));

        View grip = new View(this);
        grip.setBackground(u.round(Pal.LINE, 3));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(u.dp(40), u.dp(4));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        gp.bottomMargin = u.dp(14);
        box.addView(grip, gp);
        box.addView(u.text(title, 22, Pal.TEXT, 2));
        box.addView(body, u.top(-1, -2, 14));

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        d.setContentView(sv);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        d.show();
        return d;
    }

    private void confirm(String msg, String yes, Runnable action) {
        LinearLayout b = u.v();
        b.addView(u.text(msg, 15, Pal.SUB, 0));
        LinearLayout r = u.h();
        TextView no = u.button("Отмена", false);
        TextView ok = u.button(yes, true);
        LinearLayout.LayoutParams p1 = u.weight(1);
        p1.setMargins(0, 0, u.dp(5), 0);
        LinearLayout.LayoutParams p2 = u.weight(1);
        p2.setMargins(u.dp(5), 0, 0, 0);
        r.addView(no, p1);
        r.addView(ok, p2);
        b.addView(r, u.top(-1, -2, 18));
        Dialog d = sheet("Точно?", b);
        no.setOnClickListener(v -> d.dismiss());
        ok.setOnClickListener(v -> {
            d.dismiss();
            action.run();
        });
    }

    private void homeworkSheet(String subject) {
        LinearLayout b = u.v();
        String when = Engine.nextLesson(this, subject);
        if (!when.isEmpty()) b.addView(u.text("Следующий урок — " + when, 13, Pal.SUB, 0));
        EditText hw = u.input("Что задали? Например: упр. 45, параграф 12", Store.homework(this, subject), true);
        hw.setMinLines(3);
        hw.setGravity(Gravity.TOP | Gravity.START);
        b.addView(hw, u.top(-1, -2, 10));
        LinearLayout r = u.h();
        TextView done = u.button("Сделал ✓", false);
        TextView save = u.button("Сохранить", true);
        LinearLayout.LayoutParams p1 = u.weight(1);
        p1.setMargins(0, 0, u.dp(5), 0);
        LinearLayout.LayoutParams p2 = u.weight(1);
        p2.setMargins(u.dp(5), 0, 0, 0);
        r.addView(done, p1);
        r.addView(save, p2);
        b.addView(r, u.top(-1, -2, 14));
        Dialog d = sheet("📝 " + subject, b);
        done.setOnClickListener(v -> {
            Store.setHomework(this, subject, "");
            d.dismiss();
            toast("Красавчик 💪");
            refresh();
        });
        save.setOnClickListener(v -> {
            Store.setHomework(this, subject, hw.getText().toString());
            d.dismiss();
            refresh();
        });
    }

    private void gradeSheet(String subject) {
        LinearLayout b = u.v();
        List<Integer> g = Store.grades(this, subject);
        double a = Store.avg(g);
        b.addView(u.text(a > 0 ? String.format(Locale.US, "Средний %.2f · %d оценок", a, g.size()) : "Оценок пока нет",
                14, gradeColor(a), 1));

        if (!g.isEmpty()) {
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout gr = u.h();
            for (int x : g) {
                TextView t = u.text(String.valueOf(x), 16, gradeColor(x), 2);
                t.setGravity(Gravity.CENTER);
                t.setBackground(u.round(Pal.SURF2, 10));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(u.dp(36), u.dp(36));
                p.setMargins(0, 0, u.dp(6), 0);
                gr.addView(t, p);
            }
            hs.addView(gr);
            b.addView(hs, u.top(-1, -2, 12));
        }

        b.addView(u.text("Поставить оценку", 13, Pal.SUB, 0), u.top(-2, -2, 18));
        LinearLayout r = u.h();
        final Dialog[] holder = new Dialog[1];
        for (int x = 2; x <= 5; x++) {
            final int xx = x;
            TextView t = u.text(String.valueOf(x), 24, gradeColor(x), 2);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, u.dp(12), 0, u.dp(12));
            t.setBackground(u.ripple(u.round(Pal.SURF2, 16)));
            t.setOnClickListener(v -> {
                Store.addGrade(this, subject, xx);
                if (holder[0] != null) holder[0].dismiss();
                refresh();
                gradeSheet(subject);
            });
            LinearLayout.LayoutParams p = u.weight(1);
            p.setMargins(u.dp(3), 0, u.dp(3), 0);
            r.addView(t, p);
        }
        b.addView(r, u.top(-1, -2, 8));
        if (!g.isEmpty()) {
            TextView undo = u.button("Убрать последнюю", false);
            undo.setOnClickListener(v -> {
                Store.removeLastGrade(this, subject);
                if (holder[0] != null) holder[0].dismiss();
                refresh();
                gradeSheet(subject);
            });
            b.addView(undo, u.top(-1, -2, 14));
        }
        holder[0] = sheet(Defaults.emoji(subject) + " " + subject, b);
    }

    /** Add / edit one block. activity=true opens the "занятие" editor. */
    private void editSheet(int dow, int index, boolean activity) {
        final Map<Integer, List<Item>> week = Store.week(this);
        final List<Item> l = week.get(dow);
        final Item old = index >= 0 ? l.get(index) : null;
        final int[] kind = {old != null ? old.kind : (activity ? Item.ACTIVITY : Item.LESSON)};

        LinearLayout b = u.v();

        if (!activity) {
            LinearLayout kr = u.h();
            String[] kn = {"Урок", "Классный час"};
            final TextView[] kt = new TextView[2];
            for (int k = 0; k < 2; k++) {
                final int kk = k;
                kt[k] = u.chip(kn[k], kind[0] == k);
                LinearLayout.LayoutParams p = u.weight(1);
                p.setMargins(k == 0 ? 0 : u.dp(4), 0, k == 0 ? u.dp(4) : 0, 0);
                kr.addView(kt[k], p);
            }
            for (int k = 0; k < 2; k++) {
                final int kk = k;
                kt[k].setOnClickListener(v -> {
                    kind[0] = kk;
                    for (int j = 0; j < 2; j++) {
                        kt[j].setBackground(u.ripple(u.round(j == kk ? u.accent : Pal.SURF, 14)));
                        kt[j].setTextColor(j == kk ? Pal.BG : Pal.SUB);
                    }
                });
            }
            b.addView(kr);
        }

        final EditText title = u.input(activity ? "Название, например Английский" : "Предмет, например Алгебра",
                old != null ? old.title : "", false);
        b.addView(title, u.top(-1, -2, 10));
        LinearLayout r2 = u.h();
        final EditText room = u.input(activity ? "Место" : "Кабинет", old != null ? old.room : "", false);
        final EditText emoji = u.input("Эмодзи", old != null ? old.emoji : "", false);
        LinearLayout.LayoutParams rp = u.weight(2);
        rp.setMargins(0, 0, u.dp(5), 0);
        LinearLayout.LayoutParams ep = u.weight(1);
        ep.setMargins(u.dp(5), 0, 0, 0);
        r2.addView(room, rp);
        r2.addView(emoji, ep);
        b.addView(r2, u.top(-1, -2, 8));

        final int[] st = {old != null ? old.start : (activity ? 15 * 60 : 8 * 60)};
        final int[] en = {old != null ? old.end : (activity ? 16 * 60 : 8 * 60 + 40)};
        LinearLayout times = u.h();
        final TextView bs = u.button("с " + Item.hm(st[0]), false);
        final TextView be = u.button("до " + Item.hm(en[0]), false);
        LinearLayout.LayoutParams h1 = u.weight(1);
        h1.setMargins(0, 0, u.dp(5), 0);
        LinearLayout.LayoutParams h2 = u.weight(1);
        h2.setMargins(u.dp(5), 0, 0, 0);
        times.addView(bs, h1);
        times.addView(be, h2);
        b.addView(times, u.top(-1, -2, 10));
        bs.setOnClickListener(v -> new TimePickerDialog(this, (tp, hh, mm) -> {
            int dur = Math.max(5, en[0] - st[0]);
            st[0] = hh * 60 + mm;
            en[0] = st[0] + dur;
            bs.setText("с " + Item.hm(st[0]));
            be.setText("до " + Item.hm(en[0]));
        }, st[0] / 60, st[0] % 60, true).show());
        be.setOnClickListener(v -> new TimePickerDialog(this, (tp, hh, mm) -> {
            en[0] = hh * 60 + mm;
            be.setText("до " + Item.hm(en[0]));
        }, en[0] / 60, en[0] % 60, true).show());

        if (!activity) {
            final String[][] bells = dow == Calendar.MONDAY ? Defaults.BELLS_MON : Defaults.BELLS;
            b.addView(u.text("Или по звонку", 13, Pal.SUB, 0), u.top(-2, -2, 12));
            LinearLayout br = u.h();
            for (int i = 0; i < bells.length; i++) {
                final int ii = i;
                TextView t = u.chip(String.valueOf(i + 1), false);
                t.setOnClickListener(v -> {
                    st[0] = Item.parse(bells[ii][0]);
                    en[0] = Item.parse(bells[ii][1]);
                    bs.setText("с " + Item.hm(st[0]));
                    be.setText("до " + Item.hm(en[0]));
                });
                LinearLayout.LayoutParams p = u.weight(1);
                p.setMargins(u.dp(2), 0, u.dp(2), 0);
                br.addView(t, p);
            }
            b.addView(br, u.top(-1, -2, 6));
        }

        // new item: pick several days at once
        final boolean[] days = new boolean[8];
        days[dow] = true;
        if (old == null) {
            b.addView(u.text("В какие дни", 13, Pal.SUB, 0), u.top(-2, -2, 12));
            LinearLayout dr = u.h();
            for (int d : WEEK) {
                if (!activity && d == Calendar.SUNDAY) continue;
                final int dd = d;
                final TextView t = u.chip(DAY_SHORT[d], days[d]);
                t.setOnClickListener(v -> {
                    days[dd] = !days[dd];
                    t.setBackground(u.ripple(u.round(days[dd] ? u.accent : Pal.SURF, 14)));
                    t.setTextColor(days[dd] ? Pal.BG : Pal.SUB);
                });
                LinearLayout.LayoutParams p = u.weight(1);
                p.setMargins(u.dp(2), 0, u.dp(2), 0);
                dr.addView(t, p);
            }
            b.addView(dr, u.top(-1, -2, 6));
        }

        final EditText hw = activity ? null
                : u.input("ДЗ по предмету (необязательно)", old != null ? Store.homework(this, old.title) : "", true);
        if (hw != null) b.addView(hw, u.top(-1, -2, 12));

        LinearLayout act = u.h();
        TextView save = u.button("Сохранить", true);
        if (old != null) {
            TextView del = u.button("Удалить", false);
            del.setTextColor(Pal.BAD);
            LinearLayout.LayoutParams p1 = u.weight(1);
            p1.setMargins(0, 0, u.dp(5), 0);
            LinearLayout.LayoutParams p2 = u.weight(1.4f);
            p2.setMargins(u.dp(5), 0, 0, 0);
            act.addView(del, p1);
            act.addView(save, p2);
            del.setOnClickListener(v -> confirm("Удалить «" + old.title + "» из дня " + DAY_NAME[dow].toLowerCase() + "?",
                    "Удалить", () -> {
                        Dialog top = openSheet;
                        if (top != null) top.dismiss();
                        l.remove(index);
                        Store.number(l);
                        Store.saveWeek(this, week);
                        refresh();
                    }));
        } else {
            act.addView(save, u.weight(1));
        }
        b.addView(act, u.top(-1, -2, 18));

        String head = old != null ? "Изменить" : (activity ? "Новое занятие" : "Новый урок");
        final Dialog d = sheet(head, b);
        openSheet = d;
        save.setOnClickListener(v -> {
            String t = title.getText().toString().trim();
            if (t.isEmpty()) {
                toast("Напиши название");
                return;
            }
            if (en[0] <= st[0]) {
                toast("Конец должен быть позже начала");
                return;
            }
            String em = emoji.getText().toString().trim();
            if (em.isEmpty()) em = Defaults.emoji(t);
            String rm = room.getText().toString().trim();
            if (old != null) {
                l.set(index, new Item(st[0], en[0], t, em, rm, kind[0]));
                Store.number(l);
            } else {
                boolean any = false;
                for (int dd = 1; dd <= 7; dd++) {
                    if (!days[dd]) continue;
                    any = true;
                    List<Item> dl = week.get(dd);
                    dl.add(new Item(st[0], en[0], t, em, rm, kind[0]));
                    Store.number(dl);
                }
                if (!any) {
                    toast("Выбери хотя бы один день");
                    return;
                }
            }
            Store.saveWeek(this, week);
            if (hw != null && kind[0] == Item.LESSON) Store.setHomework(this, t, hw.getText().toString());
            d.dismiss();
            refresh();
        });
    }

    private Dialog openSheet;

    // ================================================================ misc

    private void pin(Class<?> cls) {
        try {
            AppWidgetManager m = getSystemService(AppWidgetManager.class);
            if (m != null && m.isRequestPinAppWidgetSupported()) {
                m.requestPinAppWidget(new ComponentName(this, cls), null, null);
                return;
            }
        } catch (Exception ignored) {
        }
        toast("Зажми пустое место на рабочем столе → Виджеты → Расписание");
    }

    private void openAppSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) {
        }
    }

    private void askNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}

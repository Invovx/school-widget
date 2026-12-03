package kz.invovx.schoolwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int BG = 0xFF0F1012;
    private static final int CARD = 0xFF1A1B1F;
    private static final int CARD2 = 0xFF24262B;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int SUB = 0xFF9AA0A6;

    private static final String[] TAB = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};
    private static final int[] TAB_DOW = {Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY};
    private static final String[] DAY_NAME = {"", "Воскресенье", "Понедельник", "Вторник",
            "Среда", "Четверг", "Пятница", "Суббота"};

    private int selDow;
    private LinearLayout tabs, list;
    private TextView nowLabel, nowTitle, nowTime, nowCount, nowBottom;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refreshNow();
            handler.postDelayed(this, 1000);
        }
    };

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        selDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(22), dp(18), dp(40));
        sv.addView(root);

        TextView h = text("Расписание", 28, TEXT, true);
        root.addView(h);
        Calendar c = Calendar.getInstance();
        TextView date = text(DAY_NAME[c.get(Calendar.DAY_OF_WEEK)] + ", "
                + c.get(Calendar.DAY_OF_MONTH) + " " + month(c.get(Calendar.MONTH)), 14, SUB, false);
        root.addView(date);

        root.addView(nowCard());

        root.addView(section("Неделя"));
        tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(tabs);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        Button add = button("+ Добавить в этот день");
        add.setOnClickListener(v -> editDialog(-1));
        root.addView(add, lp(-1, -2, 8));

        root.addView(section("Настройки"));
        root.addView(settingsCard());

        root.addView(section("Чтобы виджет не засыпал (Redmi)"));
        root.addView(helpCard());

        setContentView(sv);

        if (Store.remind(this) || Store.remindSchool(this)) askNotifPermission();
        renderTabs();
        renderList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(ticker);
        WidgetProvider.updateAll(this);
        Reminders.schedule(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    // ------------------------------------------------------------------ "now" card

    private View nowCard() {
        LinearLayout card = card();
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        nowLabel = text("", 12, Engine.GREEN, true);
        nowLabel.setLetterSpacing(0.08f);
        nowTitle = text("", 22, TEXT, true);
        nowTime = text("", 30, TEXT, true);
        nowCount = text("", 16, Engine.GREEN, true);
        nowBottom = text("", 13, SUB, false);
        card.addView(nowLabel);
        card.addView(nowTitle, lp(-2, -2, 6));
        card.addView(nowTime, lp(-2, -2, 2));
        card.addView(nowCount);
        card.addView(nowBottom, lp(-2, -2, 6));
        card.setOnClickListener(v -> {
            Engine.State s = Engine.compute(this, System.currentTimeMillis());
            if (s.main != null && s.main.isSchool()) homeworkDialog(s.main.title);
        });
        LinearLayout.LayoutParams p = lp(-1, -2, 18);
        card.setLayoutParams(p);
        return card;
    }

    private void refreshNow() {
        long now = System.currentTimeMillis();
        Engine.State s = Engine.compute(this, now);
        nowLabel.setText(s.label);
        nowLabel.setTextColor(s.accent);
        nowCount.setTextColor(s.accent);
        if (s.main == null) {
            nowTitle.setText("Расписание пустое");
            nowTime.setText("");
            nowCount.setText("");
            nowBottom.setText("");
            return;
        }
        nowTitle.setText(s.main.head());
        nowTime.setText(s.timeText);
        if (s.showChrono && s.targetMs > now) {
            nowCount.setText(s.countPrefix + Engine.left(s.targetMs - now));
        } else {
            nowCount.setText(s.countPrefix);
        }
        StringBuilder b = new StringBuilder();
        if (!s.bottom.isEmpty()) b.append(s.bottom);
        if (!s.upcoming.isEmpty()) {
            if (b.length() > 0) b.append("\n");
            b.append("Дальше: ").append(s.upcoming.get(0).head()).append(" · ").append(s.upcoming.get(0).sub());
        }
        if (s.main.isSchool() && Store.homework(this, s.main.title).isEmpty()) {
            if (b.length() > 0) b.append("\n");
            b.append("Нажми, чтобы записать ДЗ");
        }
        nowBottom.setText(b.toString());
    }

    // ------------------------------------------------------------------ week list

    private void renderTabs() {
        tabs.removeAllViews();
        for (int i = 0; i < TAB.length; i++) {
            final int dow = TAB_DOW[i];
            TextView t = text(TAB[i], 14, dow == selDow ? 0xFF0F1012 : TEXT, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(9), 0, dp(9));
            t.setBackground(round(dow == selDow ? 0xFFE8E8EA : CARD, 12));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(dp(2), 0, dp(2), 0);
            t.setOnClickListener(v -> {
                selDow = dow;
                renderTabs();
                renderList();
            });
            tabs.addView(t, p);
        }
    }

    private void renderList() {
        list.removeAllViews();
        Map<Integer, List<Item>> week = Store.week(this);
        List<Item> l = week.get(selDow);
        if (l == null || l.isEmpty()) {
            TextView e = text("В этот день ничего нет 🌿", 15, SUB, false);
            e.setPadding(dp(4), dp(18), 0, dp(10));
            list.addView(e);
            return;
        }
        boolean vac = Store.vacation(this);
        Item prev = null;
        for (int i = 0; i < l.size(); i++) {
            Item it = l.get(i);
            if (prev != null && it.start - prev.end > 0 && prev.isSchool() && it.isSchool()) {
                TextView br = text("перемена " + (it.start - prev.end) + " мин", 11, SUB, false);
                br.setPadding(dp(64), dp(2), 0, dp(2));
                list.addView(br);
            }
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setBackground(round(CARD, 16));
            if (vac && it.isSchool()) row.setAlpha(0.4f);

            TextView time = text(Item.hm(it.start) + "\n" + Item.hm(it.end), 13, SUB, true);
            time.setWidth(dp(50));
            row.addView(time);

            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.addView(text(it.head(), 16, TEXT, true));
            String sub;
            if (it.kind == Item.ACTIVITY) sub = "занятие" + (it.room.isEmpty() ? "" : " · " + it.room);
            else if (it.kind == Item.CLASSHOUR) sub = "классный час" + (it.room.isEmpty() ? "" : " · каб. " + it.room);
            else sub = it.no + " урок" + (it.room.isEmpty() ? "" : " · каб. " + it.room);
            mid.addView(text(sub, 12, SUB, false));
            if (it.isSchool()) {
                String hw = Store.homework(this, it.title);
                if (!hw.isEmpty()) {
                    TextView hwv = text("📝 " + hw, 12, Engine.AMBER, false);
                    mid.addView(hwv, lp(-2, -2, 3));
                }
            }
            row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));

            row.setOnClickListener(v -> editDialog(idx));
            list.addView(row, lp(-1, -2, 6));
            prev = it;
        }
    }

    // ------------------------------------------------------------------ edit dialog

    private void editDialog(final int index) {
        final Map<Integer, List<Item>> week = Store.week(this);
        final List<Item> l = week.get(selDow);
        final Item old = index >= 0 ? l.get(index) : null;

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(20), dp(10), dp(20), 0);

        final RadioGroup kind = new RadioGroup(this);
        kind.setOrientation(RadioGroup.HORIZONTAL);
        String[] kinds = {"Урок", "Кл. час", "Занятие"};
        for (int k = 0; k < 3; k++) {
            RadioButton r = new RadioButton(this);
            r.setText(kinds[k]);
            r.setId(1000 + k);
            kind.addView(r);
        }
        kind.check(1000 + (old != null ? old.kind : Item.ACTIVITY));
        f.addView(kind);

        final EditText title = input("Название (например, Алгебра)", old != null ? old.title : "");
        final EditText emoji = input("Эмодзи (необязательно)", old != null ? old.emoji : "");
        final EditText room = input("Кабинет / место", old != null ? old.room : "");
        f.addView(title);
        f.addView(emoji);
        f.addView(room);

        final int[] st = {old != null ? old.start : 15 * 60};
        final int[] en = {old != null ? old.end : 16 * 60};
        LinearLayout times = new LinearLayout(this);
        times.setOrientation(LinearLayout.HORIZONTAL);
        final Button bs = button("Начало " + Item.hm(st[0]));
        final Button be = button("Конец " + Item.hm(en[0]));
        bs.setOnClickListener(v -> new TimePickerDialog(this, (tp, hh, mm) -> {
            int dur = en[0] - st[0];
            st[0] = hh * 60 + mm;
            if (en[0] <= st[0]) en[0] = st[0] + Math.max(dur, 40);
            bs.setText("Начало " + Item.hm(st[0]));
            be.setText("Конец " + Item.hm(en[0]));
        }, st[0] / 60, st[0] % 60, true).show());
        be.setOnClickListener(v -> new TimePickerDialog(this, (tp, hh, mm) -> {
            en[0] = hh * 60 + mm;
            be.setText("Конец " + Item.hm(en[0]));
        }, en[0] / 60, en[0] % 60, true).show());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1);
        half.setMargins(0, dp(8), dp(4), 0);
        times.addView(bs, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, -2, 1);
        half2.setMargins(dp(4), dp(8), 0, 0);
        times.addView(be, half2);
        f.addView(times);

        final EditText hw = input("ДЗ по этому предмету", old != null ? Store.homework(this, old.title) : "");
        hw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        f.addView(hw);

        AlertDialog.Builder ab = new AlertDialog.Builder(this)
                .setTitle(old != null ? "Изменить" : "Добавить — " + DAY_NAME[selDow])
                .setView(wrap(f))
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String t = title.getText().toString().trim();
                    if (t.isEmpty()) {
                        toast("Напиши название");
                        return;
                    }
                    if (en[0] <= st[0]) {
                        toast("Конец должен быть позже начала");
                        return;
                    }
                    int k = kind.getCheckedRadioButtonId() - 1000;
                    if (k < 0 || k > 2) k = Item.ACTIVITY;
                    String em = emoji.getText().toString().trim();
                    if (em.isEmpty()) em = Defaults.emoji(t);
                    Item n = new Item(st[0], en[0], t, em, room.getText().toString().trim(), k);
                    if (old != null) l.set(index, n);
                    else l.add(n);
                    Store.number(l);
                    Store.saveWeek(this, week);
                    if (k != Item.ACTIVITY) Store.setHomework(this, t, hw.getText().toString());
                    changed();
                });
        if (old != null) {
            ab.setNeutralButton("Удалить", (d, w) -> new AlertDialog.Builder(this)
                    .setMessage("Удалить «" + old.title + "» из " + DAY_NAME[selDow].toLowerCase() + "?")
                    .setNegativeButton("Нет", null)
                    .setPositiveButton("Удалить", (d2, w2) -> {
                        l.remove(index);
                        Store.number(l);
                        Store.saveWeek(this, week);
                        changed();
                    }).show());
        }
        ab.show();
    }

    private void homeworkDialog(final String subject) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(20), dp(10), dp(20), 0);
        final EditText hw = input("Что задали?", Store.homework(this, subject));
        hw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        f.addView(hw);
        new AlertDialog.Builder(this)
                .setTitle("📝 ДЗ — " + subject)
                .setView(f)
                .setNegativeButton("Отмена", null)
                .setNeutralButton("Сделал ✓", (d, w) -> {
                    Store.setHomework(this, subject, "");
                    changed();
                })
                .setPositiveButton("Сохранить", (d, w) -> {
                    Store.setHomework(this, subject, hw.getText().toString());
                    changed();
                })
                .show();
    }

    private void changed() {
        renderList();
        refreshNow();
        WidgetProvider.updateAll(this);
        Reminders.schedule(this);
    }

    // ------------------------------------------------------------------ settings

    private View settingsCard() {
        LinearLayout card = card();

        Switch vac = sw("Каникулы — показывать только мои занятия", Store.vacation(this));
        vac.setOnCheckedChangeListener((b, on) -> {
            Store.setVacation(this, on);
            changed();
        });
        card.addView(vac);

        Switch rem = sw("Напоминать перед занятиями (англ., тренировка…)", Store.remind(this));
        rem.setOnCheckedChangeListener((b, on) -> {
            Store.setRemind(this, on);
            if (on) askNotifPermission();
            Reminders.schedule(this);
        });
        card.addView(rem, lp(-1, -2, 10));

        Switch remS = sw("Напоминать перед первым уроком", Store.remindSchool(this));
        remS.setOnCheckedChangeListener((b, on) -> {
            Store.setRemindSchool(this, on);
            if (on) askNotifPermission();
            Reminders.schedule(this);
        });
        card.addView(remS, lp(-1, -2, 10));

        final int[] opts = {5, 10, 15, 20, 30, 60};
        final Button mins = button("Напоминать за " + Store.remindMin(this) + " мин");
        mins.setOnClickListener(v -> {
            int cur = Store.remindMin(this);
            int nx = opts[0];
            for (int i = 0; i < opts.length; i++) {
                if (opts[i] == cur) {
                    nx = opts[(i + 1) % opts.length];
                    break;
                }
            }
            Store.setRemindMin(this, nx);
            mins.setText("Напоминать за " + nx + " мин");
            Reminders.schedule(this);
        });
        card.addView(mins, lp(-1, -2, 12));

        Button pin = button("Добавить виджет на экран");
        pin.setOnClickListener(v -> pinWidget());
        card.addView(pin, lp(-1, -2, 8));

        Button reset = button("Вернуть исходное расписание");
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("Все твои изменения в расписании пропадут. ДЗ останется. Сбросить?")
                .setNegativeButton("Нет", null)
                .setPositiveButton("Сбросить", (d, w) -> {
                    Store.resetWeek(this);
                    changed();
                }).show());
        card.addView(reset, lp(-1, -2, 8));
        return card;
    }

    private View helpCard() {
        LinearLayout card = card();
        card.addView(text("Xiaomi любит усыплять приложения, и тогда виджет может застыть. "
                + "Сделай один раз:\n\n"
                + "1. Кнопка ниже → «Без ограничений» / разрешить работу в фоне.\n"
                + "2. Настройки приложения → Автозапуск — включить.\n"
                + "3. В «Недавних» потяни карточку приложения вниз и нажми замочек.", 13, SUB, false));
        Button bat = button("Разрешить работу в фоне");
        bat.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                openAppSettings();
            }
        });
        card.addView(bat, lp(-1, -2, 12));
        Button app = button("Настройки приложения (автозапуск)");
        app.setOnClickListener(v -> openAppSettings());
        card.addView(app, lp(-1, -2, 8));
        return card;
    }

    private void openAppSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) {
        }
    }

    private void pinWidget() {
        try {
            AppWidgetManager m = getSystemService(AppWidgetManager.class);
            if (m != null && m.isRequestPinAppWidgetSupported()) {
                m.requestPinAppWidget(new ComponentName(this, WidgetProvider.class), null, null);
                return;
            }
        } catch (Exception ignored) {
        }
        toast("Зажми пустое место на рабочем столе → Виджеты → Расписание");
    }

    private void askNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
    }

    // ------------------------------------------------------------------ ui helpers

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private LinearLayout.LayoutParams lp(int w, int h, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(topDp);
        return p;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return t;
    }

    private TextView section(String s) {
        TextView t = text(s.toUpperCase(), 12, SUB, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(4), dp(26), 0, dp(10));
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(round(CARD, 20));
        return c;
    }

    private Button button(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setBackground(round(CARD2, 14));
        b.setStateListAnimator(null);
        return b;
    }

    private Switch sw(String s, boolean on) {
        Switch w = new Switch(this);
        w.setText(s);
        w.setTextColor(TEXT);
        w.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        w.setChecked(on);
        return w;
    }

    private EditText input(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setSingleLine(false);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return e;
    }

    private View wrap(View v) {
        ScrollView s = new ScrollView(this);
        s.addView(v, new ViewGroup.LayoutParams(-1, -2));
        return s;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private static String month(int m) {
        String[] n = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля",
                "августа", "сентября", "октября", "ноября", "декабря"};
        return n[m];
    }
}

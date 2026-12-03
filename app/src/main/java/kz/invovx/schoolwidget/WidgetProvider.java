package kz.invovx.schoolwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/** Big 4×2 widget. Also owns the once-a-minute refresh for every widget of the app. */
public class WidgetProvider extends AppWidgetProvider {
    public static final String ACTION_TICK = "kz.invovx.schoolwidget.TICK";
    public static final String ACTION_REMIND = "kz.invovx.schoolwidget.REMIND";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx);
    }

    @Override
    public void onEnabled(Context ctx) {
        updateAll(ctx);
    }

    @Override
    public void onDisabled(Context ctx) {
        updateAll(ctx);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (ACTION_REMIND.equals(a)) {
            Reminders.fire(ctx, intent);
            Reminders.schedule(ctx);
            return;
        }
        if (ACTION_TICK.equals(a)
                || Intent.ACTION_TIME_CHANGED.equals(a)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(a)
                || Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            updateAll(ctx);
            if (!ACTION_TICK.equals(a)) Reminders.schedule(ctx);
        }
    }

    private static PendingIntent tickIntent(Context ctx) {
        Intent i = new Intent(ctx, WidgetProvider.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(ctx, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent openApp(Context ctx) {
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] big = mgr.getAppWidgetIds(new ComponentName(ctx, WidgetProvider.class));
        int[] small = mgr.getAppWidgetIds(new ComponentName(ctx, SmallWidgetProvider.class));
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        boolean any = (big != null && big.length > 0) || (small != null && small.length > 0);
        if (!any) {
            if (am != null) am.cancel(tickIntent(ctx));
            return;
        }

        long now = System.currentTimeMillis();
        Engine.State s = Engine.compute(ctx, now);
        if (big != null && big.length > 0) mgr.updateAppWidget(big, buildBig(ctx, s, now));
        if (small != null && small.length > 0) mgr.updateAppWidget(small, buildSmall(ctx, s, now));

        long next = (now / 60000L + 1) * 60000L + 300;
        if (am == null) return;
        PendingIntent pi = tickIntent(ctx);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.set(AlarmManager.RTC, next, pi);
            } else {
                am.setExact(AlarmManager.RTC, next, pi);
            }
        } catch (SecurityException e) {
            am.set(AlarmManager.RTC, next, pi);
        }
    }

    // ---------------------------------------------------------------- shared bits

    private static void common(Context ctx, RemoteViews v, Engine.State s, long now) {
        boolean glass = Store.glass(ctx);
        v.setInt(R.id.root, "setBackgroundResource", glass ? R.drawable.bg_widget_glass : R.drawable.bg_widget);
        v.setOnClickPendingIntent(R.id.root, openApp(ctx));

        v.setTextViewText(R.id.label, s.label);
        v.setTextColor(R.id.label, s.accent);
        v.setTextColor(R.id.countLabel, s.accent);
        v.setTextColor(R.id.chrono, s.accent);

        if (s.main == null) {
            v.setTextViewText(R.id.emoji, "📭");
            v.setTextViewText(R.id.title, "Расписание пустое");
            v.setTextViewText(R.id.countLabel, "добавь уроки в приложении");
            v.setViewVisibility(R.id.chrono, View.GONE);
            v.setViewVisibility(R.id.progress, View.GONE);
            return;
        }
        Item m = s.main;
        v.setTextViewText(R.id.emoji, m.emoji.isEmpty() ? "📚" : m.emoji);
        v.setTextViewText(R.id.title, m.title);
        v.setTextViewText(R.id.countLabel, s.countPrefix);

        if (s.showChrono && s.targetMs > now) {
            long base = SystemClock.elapsedRealtime() + (s.targetMs - now);
            v.setChronometerCountDown(R.id.chrono, true);
            v.setChronometer(R.id.chrono, base, null, true);
            v.setViewVisibility(R.id.chrono, View.VISIBLE);
        } else {
            v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime(), null, false);
            v.setViewVisibility(R.id.chrono, View.GONE);
        }

        if (s.progress >= 0) {
            v.setProgressBar(R.id.progress, 100, s.progress, false);
            if (Build.VERSION.SDK_INT >= 31) {
                v.setColorStateList(R.id.progress, "setProgressTintList", ColorStateList.valueOf(s.accent));
            }
            v.setViewVisibility(R.id.progress, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.progress, View.GONE);
        }
    }

    // ---------------------------------------------------------------- big widget

    private static RemoteViews buildBig(Context ctx, Engine.State s, long now) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget);
        common(ctx, v, s, now);

        if (s.main == null) {
            v.setViewVisibility(R.id.chip, View.GONE);
            v.setTextViewText(R.id.time, "—");
            v.setViewVisibility(R.id.bottom, View.GONE);
            v.setTextViewText(R.id.n1t, "");
            v.setTextViewText(R.id.n1s, "");
            v.setTextViewText(R.id.n2t, "");
            v.setTextViewText(R.id.n2s, "");
            return v;
        }

        String chip = s.main.chip();
        v.setTextViewText(R.id.chip, chip);
        v.setViewVisibility(R.id.chip, chip.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.time, s.timeText);

        v.setTextViewText(R.id.bottom, s.bottom);
        v.setViewVisibility(R.id.bottom, s.bottom.isEmpty() ? View.GONE : View.VISIBLE);

        v.setTextViewText(R.id.upLabel, s.upLabel);
        List<Item> up = s.upcoming;
        if (up.isEmpty()) {
            v.setTextViewText(R.id.n1t, "Больше ничего 🎉");
            v.setTextViewText(R.id.n1s, "свободное время");
            v.setTextViewText(R.id.n2t, "");
            v.setTextViewText(R.id.n2s, "");
        } else {
            v.setTextViewText(R.id.n1t, up.get(0).head());
            v.setTextViewText(R.id.n1s, up.get(0).sub());
            if (up.size() > 1) {
                v.setTextViewText(R.id.n2t, up.get(1).head());
                v.setTextViewText(R.id.n2s, up.get(1).sub());
            } else {
                v.setTextViewText(R.id.n2t, "");
                v.setTextViewText(R.id.n2s, "");
            }
        }
        return v;
    }

    // ---------------------------------------------------------------- small widget

    private static RemoteViews buildSmall(Context ctx, Engine.State s, long now) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_small);
        common(ctx, v, s, now);
        return v;
    }
}

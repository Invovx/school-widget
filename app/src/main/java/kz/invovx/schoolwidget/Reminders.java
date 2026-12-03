package kz.invovx.schoolwidget;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/** Notifications: before activities, before first lesson, evening plan, focus timer. */
public final class Reminders {
    private Reminders() {}

    private static final String CHANNEL = "reminders";
    private static final int RC_NEXT = 1;
    private static final int RC_FOCUS = 3;

    private static PendingIntent pending(Context ctx, int rc, String kind, String title, String text, int extra) {
        Intent i = new Intent(ctx, WidgetProvider.class).setAction(WidgetProvider.ACTION_REMIND);
        i.putExtra("kind", kind);
        i.putExtra("title", title);
        i.putExtra("text", text);
        i.putExtra("extra", extra);
        return PendingIntent.getBroadcast(ctx, rc, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void setAlarm(Context ctx, long at, PendingIntent pi) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** Finds the next reminder of any kind and sets one alarm for it. */
    public static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(pending(ctx, RC_NEXT, "", "", "", 0));

        boolean acts = Store.remind(ctx);
        boolean school = Store.remindSchool(ctx);
        boolean evening = Store.evening(ctx);
        if (!acts && !school && !evening) return;

        int before = Store.remindMin(ctx);
        int eveMin = Store.eveningMin(ctx);
        boolean vac = Store.vacation(ctx);
        Map<Integer, List<Item>> week = Store.week(ctx);
        long now = System.currentTimeMillis();
        long mid = Engine.midnight(now);

        long bestAt = Long.MAX_VALUE;
        String bestTitle = null, bestText = null;

        for (int d = 0; d <= 7; d++) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(mid);
            c.add(Calendar.DAY_OF_MONTH, d);
            long dayStart = c.getTimeInMillis();
            List<Item> l = Engine.items(week, c.get(Calendar.DAY_OF_WEEK), vac);

            boolean firstSchoolSeen = false;
            for (Item it : l) {
                boolean want;
                if (it.kind == Item.ACTIVITY) {
                    want = acts;
                } else {
                    want = school && !firstSchoolSeen;
                    firstSchoolSeen = true;
                }
                if (!want) continue;
                long at = dayStart + (it.start - before) * 60000L;
                if (at <= now + 1000 || at >= bestAt) continue;
                bestAt = at;
                bestTitle = "Через " + before + " мин — " + it.head();
                bestText = Item.hm(it.start) + "–" + Item.hm(it.end)
                        + (it.room.isEmpty() ? "" : (it.isSchool() ? " · каб. " : " · ") + it.room);
            }

            if (evening) {
                long at = dayStart + eveMin * 60000L;
                if (at > now + 1000 && at < bestAt) {
                    Calendar t = (Calendar) c.clone();
                    t.add(Calendar.DAY_OF_MONTH, 1);
                    List<Item> tl = Engine.items(week, t.get(Calendar.DAY_OF_WEEK), vac);
                    String plan = plan(ctx, tl);
                    if (plan != null) {
                        bestAt = at;
                        bestTitle = "План на завтра";
                        bestText = plan;
                    }
                }
            }
            if (bestAt != Long.MAX_VALUE) break;
        }
        if (bestTitle != null) setAlarm(ctx, bestAt, pending(ctx, RC_NEXT, "next", bestTitle, bestText, 0));
    }

    /** "7 уроков с 08:00 · ДЗ: алгебра, физика · возьми форму". */
    private static String plan(Context ctx, List<Item> l) {
        if (l.isEmpty()) return null;
        int lessons = 0;
        int firstSchool = -1;
        List<String> hw = new ArrayList<>();
        List<String> acts = new ArrayList<>();
        for (Item it : l) {
            if (it.isSchool()) {
                if (it.kind == Item.LESSON) lessons++;
                if (firstSchool < 0) firstSchool = it.start;
                if (it.kind == Item.LESSON && !Store.homework(ctx, it.title).isEmpty()
                        && !hw.contains(it.title)) hw.add(it.title);
            } else {
                acts.add(it.title.toLowerCase() + " " + Item.hm(it.start));
            }
        }
        List<String> parts = new ArrayList<>();
        if (lessons > 0) parts.add(lessons + " " + lessonsWord(lessons) + " с " + Item.hm(firstSchool));
        if (!acts.isEmpty()) parts.add(TextUtils.join(", ", acts));
        if (!hw.isEmpty()) parts.add("ДЗ: " + TextUtils.join(", ", hw));
        String kit = Engine.kit(l);
        if (!kit.isEmpty()) parts.add("возьми форму 👟");
        return TextUtils.join(" · ", parts);
    }

    public static String lessonsWord(int n) {
        int a = n % 100, b = n % 10;
        if (a >= 11 && a <= 14) return "уроков";
        if (b == 1) return "урок";
        if (b >= 2 && b <= 4) return "урока";
        return "уроков";
    }

    // ---------------------------------------------------------------- focus timer
    public static void startFocus(Context ctx, int mode, int minutes) {
        long end = System.currentTimeMillis() + minutes * 60000L;
        Store.setFocus(ctx, mode, end);
        String title = mode == 1 ? "Фокус-сессия готова ✓" : "Перерыв закончился";
        String text = mode == 1 ? minutes + " минут учёбы. Отдохни 5 минут." : "Можно продолжать.";
        setAlarm(ctx, end, pending(ctx, RC_FOCUS, mode == 1 ? "focus" : "rest", title, text, minutes));
    }

    public static void stopFocus(Context ctx) {
        Store.setFocus(ctx, 0, 0);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pending(ctx, RC_FOCUS, "", "", "", 0));
    }

    // ---------------------------------------------------------------- fire
    public static void fire(Context ctx, Intent intent) {
        String kind = intent.getStringExtra("kind");
        if ("focus".equals(kind)) {
            Store.focusDone(ctx, intent.getIntExtra("extra", 0));
        } else if ("rest".equals(kind)) {
            Store.setFocus(ctx, 0, 0);
        }
        if (Build.VERSION.SDK_INT >= 33
                && ctx.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Напоминания",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Занятия, первый урок, план на завтра, таймер");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String text = intent.getStringExtra("text");
        Notification n = new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(Pal.accent(ctx))
                .setContentTitle(intent.getStringExtra("title"))
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        nm.notify((int) (System.currentTimeMillis() / 1000 % 100000), n);
    }
}

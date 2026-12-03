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

import java.util.Calendar;
import java.util.List;
import java.util.Map;

/** "Через 10 минут — Английский" notifications. */
public final class Reminders {
    private Reminders() {}

    private static final String CHANNEL = "reminders";

    private static PendingIntent pending(Context ctx, String title, String text) {
        Intent i = new Intent(ctx, WidgetProvider.class).setAction(WidgetProvider.ACTION_REMIND);
        i.putExtra("title", title);
        i.putExtra("text", text);
        return PendingIntent.getBroadcast(ctx, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(pending(ctx, "", ""));
        boolean acts = Store.remind(ctx);
        boolean school = Store.remindSchool(ctx);
        if (!acts && !school) return;

        int before = Store.remindMin(ctx);
        boolean vac = Store.vacation(ctx);
        Map<Integer, List<Item>> week = Store.week(ctx);
        long now = System.currentTimeMillis();
        long mid = Engine.midnight(now);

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
                    // for school only remind before the first lesson of the day
                    want = school && !firstSchoolSeen;
                    firstSchoolSeen = true;
                }
                if (!want) continue;
                long at = dayStart + (it.start - before) * 60000L;
                if (at <= now + 1000) continue;
                String title = "Через " + before + " мин — " + it.head();
                String text = Item.hm(it.start) + "–" + Item.hm(it.end)
                        + (it.room.isEmpty() ? "" : (it.isSchool() ? " · каб. " : " · ") + it.room);
                PendingIntent pi = pending(ctx, title, text);
                try {
                    if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                    } else {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                    }
                } catch (SecurityException e) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                }
                return;
            }
        }
    }

    public static void fire(Context ctx, Intent intent) {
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
            ch.setDescription("Напоминания перед занятиями");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(intent.getStringExtra("title"))
                .setContentText(intent.getStringExtra("text"))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        nm.notify((int) (System.currentTimeMillis() / 1000 % 100000), n);
    }
}

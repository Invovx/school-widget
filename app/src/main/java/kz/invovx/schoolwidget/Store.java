package kz.invovx.schoolwidget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything the user can change, kept in SharedPreferences. */
public final class Store {
    private Store() {}

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("data", Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- week
    public static Map<Integer, List<Item>> week(Context c) {
        Map<Integer, List<Item>> w = null;
        String js = p(c).getString("week", null);
        if (js != null) {
            try {
                JSONObject o = new JSONObject(js);
                w = new HashMap<>();
                for (int d = Calendar.SUNDAY; d <= Calendar.SATURDAY; d++) {
                    List<Item> l = new ArrayList<>();
                    JSONArray a = o.optJSONArray(String.valueOf(d));
                    if (a != null) {
                        for (int i = 0; i < a.length(); i++) l.add(Item.fromJson(a.getJSONObject(i)));
                    }
                    w.put(d, l);
                }
            } catch (Exception e) {
                w = null;
            }
        }
        if (w == null) w = Defaults.week();
        for (List<Item> l : w.values()) number(l);
        return w;
    }

    public static void saveWeek(Context c, Map<Integer, List<Item>> w) {
        try {
            JSONObject o = new JSONObject();
            for (Map.Entry<Integer, List<Item>> e : w.entrySet()) {
                JSONArray a = new JSONArray();
                for (Item it : e.getValue()) a.put(it.toJson());
                o.put(String.valueOf(e.getKey()), a);
            }
            p(c).edit().putString("week", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static void resetWeek(Context c) {
        p(c).edit().remove("week").apply();
    }

    public static void number(List<Item> l) {
        Collections.sort(l);
        int n = 0;
        for (Item it : l) {
            if (it.kind == Item.LESSON) it.no = ++n;
            else it.no = 0;
        }
    }

    /** All school subjects, in the order they first appear Mon→Sat. */
    public static List<String> subjects(Context c) {
        Map<Integer, List<Item>> w = week(c);
        Set<String> s = new LinkedHashSet<>();
        int[] order = {Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
                Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY};
        for (int d : order) {
            List<Item> l = w.get(d);
            if (l == null) continue;
            for (Item it : l) if (it.kind == Item.LESSON) s.add(it.title);
        }
        return new ArrayList<>(s);
    }

    // ---------------------------------------------------------------- homework
    public static String homework(Context c, String title) {
        return p(c).getString("hw:" + title, "");
    }

    public static void setHomework(Context c, String title, String text) {
        SharedPreferences.Editor e = p(c).edit();
        if (text == null || text.trim().isEmpty()) e.remove("hw:" + title);
        else e.putString("hw:" + title, text.trim());
        e.apply();
    }

    // ---------------------------------------------------------------- grades
    public static List<Integer> grades(Context c, String subject) {
        List<Integer> out = new ArrayList<>();
        String s = p(c).getString("gr:" + subject, "");
        if (s.isEmpty()) return out;
        for (String x : s.split(",")) {
            try {
                out.add(Integer.parseInt(x.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    private static void saveGrades(Context c, String subject, List<Integer> g) {
        StringBuilder b = new StringBuilder();
        for (int x : g) {
            if (b.length() > 0) b.append(',');
            b.append(x);
        }
        p(c).edit().putString("gr:" + subject, b.toString()).apply();
    }

    public static void addGrade(Context c, String subject, int g) {
        List<Integer> l = grades(c, subject);
        l.add(g);
        saveGrades(c, subject, l);
    }

    public static void removeLastGrade(Context c, String subject) {
        List<Integer> l = grades(c, subject);
        if (!l.isEmpty()) l.remove(l.size() - 1);
        saveGrades(c, subject, l);
    }

    public static void clearGrades(Context c) {
        SharedPreferences.Editor e = p(c).edit();
        for (String k : p(c).getAll().keySet()) if (k.startsWith("gr:")) e.remove(k);
        e.apply();
    }

    public static double avg(List<Integer> g) {
        if (g.isEmpty()) return 0;
        double s = 0;
        for (int x : g) s += x;
        return s / g.size();
    }

    // ---------------------------------------------------------------- focus timer
    public static long focusEnd(Context c) {
        return p(c).getLong("focusEnd", 0);
    }

    public static int focusMode(Context c) {
        return p(c).getInt("focusMode", 0); // 0 off, 1 focus, 2 rest
    }

    public static void setFocus(Context c, int mode, long end) {
        p(c).edit().putInt("focusMode", mode).putLong("focusEnd", end).apply();
    }

    public static int focusLen(Context c) {
        return p(c).getInt("focusLen", 25);
    }

    public static void setFocusLen(Context c, int v) {
        p(c).edit().putInt("focusLen", v).apply();
    }

    private static String today() {
        Calendar k = Calendar.getInstance();
        return k.get(Calendar.YEAR) + "-" + k.get(Calendar.DAY_OF_YEAR);
    }

    public static int focusCount(Context c) {
        if (!today().equals(p(c).getString("focusDay", ""))) return 0;
        return p(c).getInt("focusCount", 0);
    }

    public static int focusMinutesToday(Context c) {
        if (!today().equals(p(c).getString("focusDay", ""))) return 0;
        return p(c).getInt("focusMinutes", 0);
    }

    public static void focusDone(Context c, int minutes) {
        int n = focusCount(c) + 1;
        int m = focusMinutesToday(c) + minutes;
        p(c).edit().putString("focusDay", today()).putInt("focusCount", n)
                .putInt("focusMinutes", m).putInt("focusMode", 0).putLong("focusEnd", 0).apply();
    }

    // ---------------------------------------------------------------- settings
    public static int accentIndex(Context c) {
        return p(c).getInt("accent", 0);
    }

    public static void setAccentIndex(Context c, int v) {
        p(c).edit().putInt("accent", v).apply();
    }

    public static boolean glass(Context c) {
        return p(c).getBoolean("glass", false);
    }

    public static void setGlass(Context c, boolean v) {
        p(c).edit().putBoolean("glass", v).apply();
    }

    public static boolean vacation(Context c) {
        return p(c).getBoolean("vacation", false);
    }

    public static void setVacation(Context c, boolean v) {
        p(c).edit().putBoolean("vacation", v).apply();
    }

    public static boolean remind(Context c) {
        return p(c).getBoolean("remind", true);
    }

    public static void setRemind(Context c, boolean v) {
        p(c).edit().putBoolean("remind", v).apply();
    }

    public static boolean remindSchool(Context c) {
        return p(c).getBoolean("remindSchool", false);
    }

    public static void setRemindSchool(Context c, boolean v) {
        p(c).edit().putBoolean("remindSchool", v).apply();
    }

    public static int remindMin(Context c) {
        return p(c).getInt("remindMin", 10);
    }

    public static void setRemindMin(Context c, int v) {
        p(c).edit().putInt("remindMin", v).apply();
    }

    public static boolean evening(Context c) {
        return p(c).getBoolean("evening", true);
    }

    public static void setEvening(Context c, boolean v) {
        p(c).edit().putBoolean("evening", v).apply();
    }

    public static int eveningMin(Context c) {
        return p(c).getInt("eveningMin", 20 * 60 + 30);
    }

    public static void setEveningMin(Context c, int v) {
        p(c).edit().putInt("eveningMin", v).apply();
    }
}

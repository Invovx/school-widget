package kz.invovx.schoolwidget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Everything the user can change, kept in SharedPreferences as JSON. */
public final class Store {
    private Store() {}

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("data", Context.MODE_PRIVATE);
    }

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

    /** Sort and number lessons 1..N (class hour and activities get 0). */
    public static void number(List<Item> l) {
        Collections.sort(l);
        int n = 0;
        for (Item it : l) {
            if (it.kind == Item.LESSON) it.no = ++n;
            else it.no = 0;
        }
    }

    // ---------- homework (by subject title) ----------
    public static String homework(Context c, String title) {
        return p(c).getString("hw:" + title, "");
    }

    public static void setHomework(Context c, String title, String text) {
        SharedPreferences.Editor e = p(c).edit();
        if (text == null || text.trim().isEmpty()) e.remove("hw:" + title);
        else e.putString("hw:" + title, text.trim());
        e.apply();
    }

    // ---------- settings ----------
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
}

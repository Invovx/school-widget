package kz.invovx.schoolwidget;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/** One block in the day: a school lesson, class hour or personal activity. */
public class Item implements Comparable<Item> {
    public static final int LESSON = 0;
    public static final int CLASSHOUR = 1;
    public static final int ACTIVITY = 2;

    public int start;   // minutes from midnight
    public int end;
    public String title;
    public String emoji;
    public String room;
    public int kind;
    public int no;      // lesson number, computed

    public Item(int start, int end, String title, String emoji, String room, int kind) {
        this.start = start;
        this.end = end;
        this.title = title == null ? "" : title;
        this.emoji = emoji == null ? "" : emoji;
        this.room = room == null ? "" : room;
        this.kind = kind;
    }

    public boolean isSchool() {
        return kind != ACTIVITY;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("s", start);
        o.put("e", end);
        o.put("t", title);
        o.put("em", emoji);
        o.put("r", room);
        o.put("k", kind);
        return o;
    }

    public static Item fromJson(JSONObject o) {
        return new Item(o.optInt("s"), o.optInt("e"), o.optString("t"),
                o.optString("em"), o.optString("r"), o.optInt("k"));
    }

    @Override
    public int compareTo(Item o) {
        return Integer.compare(start, o.start);
    }

    public static String hm(int m) {
        return String.format(Locale.US, "%02d:%02d", (m / 60) % 24, m % 60);
    }

    public static int parse(String hhmm) {
        String[] p = hhmm.split(":");
        return Integer.parseInt(p[0].trim()) * 60 + Integer.parseInt(p[1].trim());
    }

    /** Short line like "10:25 · каб. 203" or "15:30–16:15". */
    public String sub() {
        if (kind == ACTIVITY) {
            String s = hm(start) + "–" + hm(end);
            return room.isEmpty() ? s : s + " · " + room;
        }
        String s = hm(start);
        if (kind == LESSON && no > 0) s = no + " урок · " + s;
        return room.isEmpty() ? s : s + " · каб. " + room;
    }

    /** Chip under the title on the widget. */
    public String chip() {
        if (kind == ACTIVITY) return room.isEmpty() ? "занятие" : room;
        if (!room.isEmpty()) return "каб. " + room;
        if (kind == LESSON && no > 0) return no + " урок";
        return "";
    }

    public String head() {
        return (emoji.isEmpty() ? "" : emoji + " ") + title;
    }
}

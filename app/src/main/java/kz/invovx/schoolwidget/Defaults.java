package kz.invovx.schoolwidget;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Starting schedule (9 «О»). Everything can be changed later inside the app. */
public final class Defaults {
    private Defaults() {}

    // Обычные звонки (Вт–Пт), 1 смена
    private static final String[][] BELLS = {
            {"08:00", "08:40"}, {"08:45", "09:25"}, {"09:40", "10:20"}, {"10:25", "11:05"},
            {"11:20", "12:00"}, {"12:05", "12:45"}, {"12:50", "13:30"}, {"13:35", "14:15"}
    };
    // Понедельник с классным часом
    private static final String[][] BELLS_MON = {
            {"08:25", "09:05"}, {"09:10", "09:50"}, {"10:05", "10:45"},
            {"10:50", "11:30"}, {"11:45", "12:25"}, {"12:30", "13:10"}
    };

    public static String emoji(String title) {
        String t = title.toLowerCase();
        if (t.contains("литератур") && t.contains("рус")) return "📖";
        if (t.contains("истори") && t.contains("казах")) return "🏛️";
        if (t.contains("каз")) return "🇰🇿";
        if (t.contains("русск")) return "✍️";
        if (t.contains("права")) return "⚖️";
        if (t.contains("алгебр")) return "➗";
        if (t.contains("геометр")) return "📐";
        if (t.contains("физик")) return "⚛️";
        if (t.contains("хими")) return "🧪";
        if (t.contains("биолог")) return "🧬";
        if (t.contains("географ")) return "🌍";
        if (t.contains("истори") && t.contains("казах")) return "🏛️";
        if (t.contains("истори")) return "📜";
        if (t.contains("иностран") || t.contains("англ")) return "🇬🇧";
        if (t.contains("физическ") || t.contains("физкульт")) return "🏃";
        if (t.contains("информат")) return "💻";
        if (t.contains("труд")) return "🎨";
        if (t.contains("закон")) return "👮";
        if (t.contains("безопас")) return "🛡️";
        if (t.contains("классн")) return "🗣️";
        if (t.contains("китай")) return "🇨🇳";
        if (t.contains("математ")) return "🧮";
        if (t.contains("трениров")) return "💪";
        return "📚";
    }

    private static void lesson(List<Item> l, String[][] bells, int no, String title, String room) {
        String[] b = bells[no - 1];
        l.add(new Item(Item.parse(b[0]), Item.parse(b[1]), title, emoji(title), room, Item.LESSON));
    }

    private static void act(List<Item> l, String s, String e, String title) {
        l.add(new Item(Item.parse(s), Item.parse(e), title, emoji(title), "", Item.ACTIVITY));
    }

    public static Map<Integer, List<Item>> week() {
        Map<Integer, List<Item>> w = new HashMap<>();
        for (int d = Calendar.SUNDAY; d <= Calendar.SATURDAY; d++) w.put(d, new ArrayList<>());

        List<Item> mon = w.get(Calendar.MONDAY);
        mon.add(new Item(Item.parse("08:00"), Item.parse("08:20"), "Классный час", "🗣️", "", Item.CLASSHOUR));
        lesson(mon, BELLS_MON, 1, "Русская литература", "418");
        lesson(mon, BELLS_MON, 2, "Основы права", "");
        lesson(mon, BELLS_MON, 3, "Алгебра", "");
        lesson(mon, BELLS_MON, 4, "Физика", "308");
        lesson(mon, BELLS_MON, 5, "Химия", "");
        lesson(mon, BELLS_MON, 6, "Каз. яз и лит", "203");
        act(mon, "15:30", "16:15", "Английский");
        act(mon, "19:00", "20:00", "Математика");

        List<Item> tue = w.get(Calendar.TUESDAY);
        lesson(tue, BELLS, 1, "Геометрия", "");
        lesson(tue, BELLS, 2, "География", "");
        lesson(tue, BELLS, 3, "Каз. яз и лит", "203");
        lesson(tue, BELLS, 4, "Русский язык", "418");
        lesson(tue, BELLS, 5, "История Казахстана", "");
        lesson(tue, BELLS, 6, "Физика", "308");
        lesson(tue, BELLS, 7, "Иностранный язык", "");
        lesson(tue, BELLS, 8, "Закон и порядок", "");
        act(tue, "16:00", "17:00", "Тренировка");

        List<Item> wed = w.get(Calendar.WEDNESDAY);
        lesson(wed, BELLS, 1, "Русская литература", "418");
        lesson(wed, BELLS, 2, "Каз. яз и лит", "203");
        lesson(wed, BELLS, 3, "Биология", "207");
        lesson(wed, BELLS, 4, "Алгебра", "");
        lesson(wed, BELLS, 5, "Физкультура", "");
        lesson(wed, BELLS, 6, "Информатика", "311");
        lesson(wed, BELLS, 7, "Иностранный язык", "");
        act(wed, "15:30", "16:15", "Английский");
        act(wed, "19:30", "21:00", "Китайский");

        List<Item> thu = w.get(Calendar.THURSDAY);
        lesson(thu, BELLS, 1, "История Казахстана", "");
        lesson(thu, BELLS, 2, "Химия", "");
        lesson(thu, BELLS, 3, "Геометрия", "");
        lesson(thu, BELLS, 4, "Физкультура", "");
        lesson(thu, BELLS, 5, "Русский язык", "418");
        lesson(thu, BELLS, 6, "Худ. труд", "109");
        lesson(thu, BELLS, 7, "Иностранный язык", "");
        lesson(thu, BELLS, 8, "Личная безопасность", "");
        act(thu, "16:00", "17:00", "Тренировка");
        act(thu, "19:30", "21:00", "Китайский");

        List<Item> fri = w.get(Calendar.FRIDAY);
        lesson(fri, BELLS, 1, "Русская литература", "418");
        lesson(fri, BELLS, 2, "Всемирная история", "");
        lesson(fri, BELLS, 3, "География", "");
        lesson(fri, BELLS, 4, "Каз. яз и лит", "203");
        lesson(fri, BELLS, 5, "Алгебра", "");
        lesson(fri, BELLS, 6, "Биология", "207");
        lesson(fri, BELLS, 7, "Физкультура", "");
        act(fri, "15:30", "16:15", "Английский");
        act(fri, "19:00", "20:00", "Математика");

        List<Item> sat = w.get(Calendar.SATURDAY);
        act(sat, "11:00", "12:00", "Тренировка");

        return w;
    }
}

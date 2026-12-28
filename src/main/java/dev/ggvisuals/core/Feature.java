package dev.ggvisuals.core;

import java.util.ArrayList;
import java.util.List;

/** Declarative description of a feature and its settings. */
public final class Feature {
    public enum Column { VISUALS, TOOLS, HUD }
    public enum Kind { SLIDER, CHOICE, TEXT, KEY, NOTE }

    public record Setting(Kind kind, String key, String[] label, float min, float max, float def,
                          String defText, String[][] options) {}

    public final String id, name;
    public final Column column;
    public final boolean defaultOn;
    public final List<Setting> settings = new ArrayList<>();

    private Feature(Column column, String id, String name, boolean on) {
        this.column = column; this.id = id; this.name = name; this.defaultOn = on;
    }

    private Feature slider(String key, float min, float max, float def, String... label) {
        settings.add(new Setting(Kind.SLIDER, key, label, min, max, def, "", null));
        return this;
    }
    private Feature choice(String key, String[] label, String[]... options) {
        settings.add(new Setting(Kind.CHOICE, key, label, 0, options.length - 1, 0, "", options));
        return this;
    }
    private Feature text(String key, String def, String... label) {
        settings.add(new Setting(Kind.TEXT, key, label, 0, 0, 0, def, null));
        return this;
    }
    private Feature key(String key, String... label) {
        settings.add(new Setting(Kind.KEY, key, label, 0, 0, Keys.NONE, "", null));
        return this;
    }
    private Feature note(String... label) {
        settings.add(new Setting(Kind.NOTE, "", label, 0, 0, 0, "", null));
        return this;
    }

    private static String[] l(String ua, String ru, String en) { return new String[]{ua, ru, en}; }
    private static Feature of(Column c, String id, String name, boolean on) {
        return new Feature(c, id, name, on).key("key", "Клавіша", "Клавиша", "Key");
    }

    public static List<Feature> all() {
        List<Feature> f = new ArrayList<>();
        String[] style = l("Стиль", "Стиль", "Style");
        String[] size = l("Розмір", "Размер", "Size");
        f.add(of(Column.VISUALS, "lume", "Lume", false).choice("style", style,
                l("Світлячки", "Светлячки", "Fireflies"), l("Зірки", "Звёзды", "Stars"), l("Ореол", "Ореол", "Halo"))
                .slider("count", 5, 60, 24, "Кількість", "Количество", "Amount"));
        f.add(of(Column.VISUALS, "targetesp", "TargetESP", false).choice("style", style,
                l("Кільце", "Кольцо", "Ring"), l("Куточки", "Уголки", "Corners"), l("Орбіти", "Орбиты", "Orbits"),
                l("Ромб", "Ромб", "Diamond")));
        f.add(of(Column.VISUALS, "jumpcircle", "JumpCircle", false).choice("style", style,
                l("Кільце", "Кольцо", "Ring"), l("Подвійне", "Двойное", "Double"), l("Пульс", "Пульс", "Pulse")));
        f.add(of(Column.VISUALS, "arrows", "Arrows", false)
                .slider("radius", 30, 200, 70, "Радіус", "Радиус", "Radius")
                .note("Лише гравці, яких видно", "Только видимые игроки", "Visible players only"));
        f.add(of(Column.VISUALS, "trail", "Trail", false).choice("style", style,
                l("Лінія", "Линия", "Line"), l("Стрічка", "Лента", "Ribbon"), l("Крапки", "Точки", "Dots"))
                .note("Видно від 3-ї особи", "Видно от 3-го лица", "Best seen in third person"));
        f.add(of(Column.VISUALS, "hitmarker", "HitMarker", true).slider("size", 4, 30, 10, size));
        f.add(of(Column.VISUALS, "crosshair", "Crosshair", false).choice("style", style,
                l("Хрест", "Крест", "Cross"), l("Крапка", "Точка", "Dot"), l("Коло", "Круг", "Circle"),
                l("Кутики", "Уголки", "Angles")).slider("size", 10, 90, 30, size)
                .note("Малюється поверх стандартного", "Рисуется поверх стандартного", "Drawn over the vanilla one"));
        f.add(of(Column.VISUALS, "wings", "Wings", false).choice("style", style,
                l("Ангел", "Ангел", "Angel"), l("Демон", "Демон", "Demon"), l("Кристал", "Кристалл", "Crystal"),
                l("Метелик", "Бабочка", "Butterfly"))
                .note("Видно від 3-ї особи", "Видно от 3-го лица", "Third person only"));
        f.add(of(Column.VISUALS, "sky", "Sky", false).choice("style", style,
                l("Захід", "Закат", "Sunset"), l("Ніч", "Ночь", "Night"), l("Бірюза", "Бирюза", "Aqua"),
                l("Рожеве", "Розовое", "Pink")));
        f.add(of(Column.VISUALS, "hands", "Hands", false)
                .slider("x", -100, 100, 0, "X", "X", "X").slider("y", -100, 100, 0, "Y", "Y", "Y")
                .slider("scale", 50, 150, 100, "Масштаб", "Масштаб", "Scale")
                
                .note("Колір і прозорість ще не готові", "Цвет и прозрачность ещё не готовы", "Colour and opacity not ready yet"));

        f.add(of(Column.TOOLS, "autosprint", "AutoSprint", true).choice("mode", l("Режим", "Режим", "Mode"),
                l("Вперед", "Вперёд", "Forward"), l("Будь-який рух", "Любое движение", "Any movement")));
        f.add(of(Column.TOOLS, "elytraswap", "ElytraSwap", false)
                .key("equip", "Одягнути елітри", "Надеть элитры", "Equip elytra")
                .key("restore", "Повернути нагрудник", "Вернуть нагрудник", "Restore chestplate"));
        f.add(of(Column.TOOLS, "clickpearl", "ClickPearl", false).key("throw", "Кинути перл", "Кинуть перл", "Throw pearl")
                .note("Перл має бути в хотбарі", "Перл должен быть в хотбаре", "Pearl must be in the hotbar"));
        f.add(of(Column.TOOLS, "bow", "BowOptimizer", false).choice("mode", l("Режим", "Режим", "Mode"),
                l("Повільний", "Медленный", "Slow"), l("Середній", "Средний", "Medium"), l("Швидкий", "Быстрый", "Fast")));
        f.add(of(Column.TOOLS, "killmsg", "KillMessages", false)
                .choice("order", l("Порядок", "Порядок", "Order"), l("По черзі", "По очереди", "In turn"),
                        l("Випадково", "Случайно", "Random"))
                .text("t0", "ezzz", "Фраза 1", "Фраза 1", "Phrase 1").text("t1", "gg", "Фраза 2", "Фраза 2", "Phrase 2")
                .text("t2", "", "Своя 1", "Своя 1", "Custom 1").text("t3", "", "Своя 2", "Своя 2", "Custom 2"));
        Feature msg = of(Column.TOOLS, "buttonmsg", "ButtonMessages", false);
        for (int i = 1; i <= 5; i++)
            msg.text("t" + i, "", "Текст " + i, "Текст " + i, "Text " + i)
               .key("k" + i, "Клавіша " + i, "Клавиша " + i, "Key " + i);
        f.add(msg);

        for (String[] h : new String[][]{{"watermark", "WaterMark"}, {"targethud", "TargetHUD"}, {"potions", "Potions"},
                {"cooldowns", "Cooldowns"}, {"keycaps", "KeyCaps"}, {"armorhud", "ArmorHUD"}})
            f.add(of(Column.HUD, h[0], h[1], true));
        f.add(of(Column.HUD, "notifications", "Notifications", true));
        return f;
    }
}

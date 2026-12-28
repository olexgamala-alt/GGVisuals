package dev.ggvisuals.core;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** HUD widgets. Positions are stored as screen fractions so they survive resizing. */
public final class Hud {
    public static final String[] IDS = {"watermark", "targethud", "potions", "cooldowns", "keycaps", "armorhud"};
    private static final float[][] DEFAULTS = {{0.01f, 0.015f}, {0.56f, 0.56f}, {0.01f, 0.12f}, {0.01f, 0.45f},
            {0.01f, 0.72f}, {0.86f, 0.72f}};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private final App app;
    /** Last drawn bounds in UI units: x, y, width, height. */
    public final float[][] bounds = new float[IDS.length][4];

    public Hud(App app) { this.app = app; }

    public float x(int i) { return app.cfg.num("hud." + IDS[i] + ".x", DEFAULTS[i][0]); }
    public float y(int i) { return app.cfg.num("hud." + IDS[i] + ".y", DEFAULTS[i][1]); }
    public float size(int i) { return Math.max(0.5f, Math.min(2.5f, app.cfg.num("hud." + IDS[i] + ".s", 1))); }

    public void move(int i, float x, float y) {
        app.cfg.set("hud." + IDS[i] + ".x", Math.max(0, Math.min(0.97f, x)));
        app.cfg.set("hud." + IDS[i] + ".y", Math.max(0, Math.min(0.97f, y)));
    }
    public void resize(int i, float delta) {
        app.cfg.set("hud." + IDS[i] + ".s", Math.max(0.5f, Math.min(2.5f, size(i) + delta)));
    }
    public void reset() { app.cfg.removePrefix("hud."); }

    private void panel(Gfx g, float w, float h) {
        g.rect(0, 0, w, h, 8, 0xC0101820);
        g.rect(0, 7, 3, h - 14, 1.5f, app.theme().accent);
    }

    /** vw and vh are the screen size in UI units; sample fills empty widgets in the editor. */
    public void draw(Gfx g, GameState s, float vw, float vh, boolean sample) {
        for (int i = 0; i < IDS.length; i++) {
            if (!app.on(IDS[i])) { bounds[i][2] = 0; continue; }
            float k = size(i), x = x(i) * vw, y = y(i) * vh;
            g.push(x, y, k);
            float[] wh = widget(g, IDS[i], s, sample);
            g.pop();
            bounds[i][0] = x; bounds[i][1] = y; bounds[i][2] = wh[0] * k; bounds[i][3] = wh[1] * k;
        }
    }

    private float[] widget(Gfx g, String id, GameState s, boolean sample) {
        int white = 0xFFF2F4F8, grey = 0xFF9AA6B2, accent = app.theme().accent;
        Lang l = app.lang();
        switch (id) {
            case "watermark" -> {
                String rest = s.name + "  •  " + s.ping + " ms  •  " + s.fps + " FPS  •  " + LocalTime.now().format(TIME);
                float a = g.width("GG Visuals", 13, true), w = a + g.width(rest, 13, false) + 34;
                panel(g, w, 28);
                g.text("GG Visuals", 12, 6, 13, accent, true);
                g.text(rest, a + 22, 6, 13, white, false);
                return new float[]{w, 28};
            }
            case "targethud" -> {
                GameState.Target t = s.target != null ? s.target : sample ? new GameState.Target("Target", 14, 20, 12, 45) : null;
                if (t == null) return new float[]{0, 0};
                panel(g, 172, 58);
                g.text(t.name(), 12, 6, 13, white, true);
                g.text(l.tr("Броня ", "Броня ", "Armor ") + t.armor() + "  •  " + t.ping() + " ms", 12, 24, 11, grey, false);
                float frac = t.maxHealth() <= 0 ? 0 : Math.max(0, Math.min(1, t.health() / t.maxHealth()));
                g.rect(12, 43, 116, 7, 3.5f, 0x40FFFFFF);
                if (frac > 0) g.rect(12, 43, Math.max(7, 116 * frac), 7, 3.5f, accent);
                g.text(Math.round(t.health()) + " HP", 134, 39, 11, white, true);
                return new float[]{172, 58};
            }
            case "potions", "cooldowns", "armorhud" -> {
                String title = id.equals("potions") ? l.tr("Зілля", "Зелья", "Potions")
                        : id.equals("cooldowns") ? l.tr("Перезарядки", "Перезарядки", "Cooldowns")
                        : l.tr("Броня", "Броня", "Armor");
                List<String[]> rows = new java.util.ArrayList<>();
                if (id.equals("potions")) for (GameState.Effect e : s.effects)
                    rows.add(new String[]{e.name() + (e.level() > 1 ? " " + e.level() : ""),
                            e.seconds() < 0 ? "∞" : String.format("%d:%02d", e.seconds() / 60, e.seconds() % 60)});
                else if (id.equals("cooldowns")) for (GameState.Cooldown c : s.cooldowns)
                    rows.add(new String[]{c.name(), Math.round(c.left() * 100) + "%"});
                else for (GameState.Item it : s.armor)
                    rows.add(new String[]{it.name(), Math.round(it.durability() * 100) + "%"});
                if (rows.isEmpty() && sample) rows.add(new String[]{l.tr("Приклад", "Пример", "Sample"),
                        id.equals("potions") ? "1:30" : "75%"});
                if (rows.isEmpty()) return new float[]{0, 0};
                float w = 150;
                for (String[] r : rows) w = Math.max(w, g.width(r[0], 11, false) + g.width(r[1], 11, true) + 36);
                float h = 26 + rows.size() * 17 + 4;
                panel(g, w, h);
                g.text(title, 12, 5, 12, accent, true);
                for (int i = 0; i < rows.size(); i++) {
                    g.text(rows.get(i)[0], 12, 26 + i * 17, 11, white, false);
                    g.text(rows.get(i)[1], w - 10 - g.width(rows.get(i)[1], 11, true), 26 + i * 17, 11, grey, true);
                }
                return new float[]{w, h};
            }
            default -> {
                cap(g, "W", 34, 0, 32, s.w);
                cap(g, "A", 0, 34, 32, s.a);
                cap(g, "S", 34, 34, 32, s.s);
                cap(g, "D", 68, 34, 32, s.d);
                cap(g, "LMB " + s.lcps, 0, 68, 49, s.lmb);
                cap(g, "RMB " + s.rcps, 51, 68, 49, s.rmb);
                cap(g, "SPACE", 0, 102, 100, s.space);
                return new float[]{100, 134};
            }
        }
    }

    private void cap(Gfx g, String label, float x, float y, float w, boolean down) {
        g.rect(x, y, w, 32, 6, down ? Theme.alpha(app.theme().accent, 0.85f) : 0xB0101820);
        g.text(label, x + (w - g.width(label, 11, true)) / 2, y + 9, 11, 0xFFF2F4F8, true);
    }
}

package dev.ggvisuals.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** World-space effects, projected to the screen and drawn by our own renderer. */
public final class WorldFx {
    private record Circle(double x, double y, double z, double born) {}
    private record Point(double x, double y, double z, double born) {}

    private final List<Circle> circles = new ArrayList<>();
    private final ArrayDeque<Point> trail = new ArrayDeque<>();
    private final float[][] seeds = new float[60][3];
    private boolean wasGround = true;
    private double hitAt = -10;
    private double camX, camY, camZ, fx, fy, fz, rx, rz, ux, uy, uz, focal, cx, cy;

    public WorldFx() {
        Random r = new Random(7);
        for (float[] s : seeds) for (int i = 0; i < 3; i++) s[i] = r.nextFloat();
    }

    public void hit(double now) { hitAt = now; }

    public void camera(GameState g, float w, float h) {
        double yaw = Math.toRadians(g.camYaw), pitch = Math.toRadians(g.camPitch);
        camX = g.camX; camY = g.camY; camZ = g.camZ;
        fx = -Math.sin(yaw) * Math.cos(pitch); fy = -Math.sin(pitch); fz = Math.cos(yaw) * Math.cos(pitch);
        rx = -Math.cos(yaw); rz = -Math.sin(yaw);
        ux = -rz * fy; uy = rz * fx - rx * fz; uz = rx * fy;
        focal = h / 2 / Math.tan(Math.toRadians(g.fov) / 2);
        cx = w / 2.0; cy = h / 2.0;
    }

    /** Screen position of a world point, or null when it is behind the camera. */
    public float[] project(double x, double y, double z) {
        double dx = x - camX, dy = y - camY, dz = z - camZ;
        double depth = dx * fx + dy * fy + dz * fz;
        if (depth < 0.1) return null;
        double side = dx * rx + dz * rz, up = dx * ux + dy * uy + dz * uz;
        return new float[]{(float) (cx + side / depth * focal), (float) (cy - up / depth * focal), (float) depth};
    }

    private void seg(Gfx g, float[] a, float[] b, float t, int c) {
        if (a != null && b != null) g.line(a[0], a[1], b[0], b[1], t, c);
    }

    private void ring(Gfx g, double x, double y, double z, double radius, float thick, int color) {
        float[] prev = null;
        for (int i = 0; i <= 40; i++) {
            double a = i / 40.0 * Math.PI * 2;
            float[] p = project(x + Math.cos(a) * radius, y, z + Math.sin(a) * radius);
            seg(g, prev, p, thick, color);
            prev = p;
        }
    }

    public void draw(Gfx g, GameState s, App app, double now, float w, float h) {
        if (!s.world || s.self == null) {
            circles.clear();
            trail.clear();
            return;
        }
        camera(s, w, h);
        int accent = app.theme().accent;
        GameState.Body me = s.self;

        if (app.on("jumpcircle") && wasGround && !s.onGround) circles.add(new Circle(me.x(), me.y() + 0.02, me.z(), now));
        wasGround = s.onGround;
        circles.removeIf(c -> now - c.born() > 1.2 || !app.on("jumpcircle"));
        for (Circle c : circles) {
            float t = (float) ((now - c.born()) / 1.2);
            int style = app.choice("jumpcircle", "style");
            int col = Theme.alpha(accent, 1 - t);
            ring(g, c.x(), c.y(), c.z(), 0.3 + t * 1.4, style == 2 ? 2 + 8 * (1 - t) : 3, col);
            if (style == 1) ring(g, c.x(), c.y(), c.z(), 0.15 + t, 2, col);
        }

        if (app.on("trail")) {
            Point last = trail.peekLast();
            if (last == null || Math.hypot(Math.hypot(me.x() - last.x(), me.z() - last.z()), me.y() - last.y()) > 0.12)
                trail.addLast(new Point(me.x(), me.y() + 0.1, me.z(), now));
        }
        while (!trail.isEmpty() && (now - trail.peekFirst().born() > 1.0 || trail.size() > 80 || !app.on("trail")))
            trail.removeFirst();
        int style = app.choice("trail", "style");
        Point prev = null;
        for (Point p : trail) {
            float life = 1 - (float) (now - p.born());
            int col = Theme.alpha(accent, life);
            float[] a = project(p.x(), p.y(), p.z());
            if (style == 2) {
                if (a != null) g.circle(a[0], a[1], Math.min(8, 14 / a[2]) * life + 1, col);
            } else if (prev != null) {
                seg(g, project(prev.x(), prev.y(), prev.z()), a, 3, col);
                if (style == 1) {
                    seg(g, project(prev.x(), prev.y() + 0.6, prev.z()), project(p.x(), p.y() + 0.6, p.z()), 3, col);
                    seg(g, a, project(p.x(), p.y() + 0.6, p.z()), 1.5f, Theme.alpha(accent, life * 0.5f));
                }
            }
            prev = p;
        }

        GameState.Body t = s.targetBody;
        if (app.on("targetesp") && t != null) target(g, t, app.choice("targetesp", "style"), accent, now);

        if (app.on("wings") && s.thirdPerson) wings(g, me, app.choice("wings", "style"), accent, now);

        if (app.on("lume")) {
            int n = (int) app.value("lume", "count"), st = app.choice("lume", "style");
            for (int i = 0; i < Math.min(n, seeds.length); i++) {
                float[] sd = seeds[i];
                double ang = sd[0] * Math.PI * 2 + now * (st == 2 ? 1.2 : 0.25 * (sd[1] - 0.5));
                double rad = st == 2 ? 0.8 : 1 + sd[1] * 3;
                double y = st == 2 ? me.y() + me.height() + 0.2 : me.y() + sd[2] * 2.6 + Math.sin(now + i) * 0.2;
                float[] p = project(me.x() + Math.cos(ang) * rad, y, me.z() + Math.sin(ang) * rad);
                if (p == null) continue;
                float size = Math.min(6, 8 / p[2]) + 1;
                int col = Theme.alpha(accent, 0.5f + 0.4f * (float) Math.sin(now * 2 + i));
                g.glow(p[0] - size / 2, p[1] - size / 2, size, size, size / 2, size * 2, col);
                if (st == 1) {
                    g.line(p[0] - size, p[1], p[0] + size, p[1], 1.2f, col);
                    g.line(p[0], p[1] - size, p[0], p[1] + size, 1.2f, col);
                } else {
                    g.circle(p[0], p[1], size / 2, col);
                }
            }
        }
    }

    private void target(Gfx g, GameState.Body t, int style, int accent, double now) {
        double r = t.width() * 0.9, mid = t.y() + t.height() / 2;
        if (style == 0) {
            double y = t.y() + (Math.sin(now * 3) * 0.5 + 0.5) * t.height();
            ring(g, t.x(), y, t.z(), r, 3, accent);
            ring(g, t.x(), y - 0.12, t.z(), r, 1.5f, Theme.alpha(accent, 0.4f));
            return;
        }
        if (style == 2) {
            for (int k = 0; k < 3; k++) for (int i = 0; i < 10; i++) {
                double a = now * 3 + k * Math.PI * 2 / 3 - i * 0.14;
                float[] p = project(t.x() + Math.cos(a) * r, mid + Math.sin(a * 0.7 + k) * 0.6, t.z() + Math.sin(a) * r);
                if (p != null) g.circle(p[0], p[1], Math.min(7, 10 / p[2]) * (1 - i / 12f) + 1, Theme.alpha(accent, 1 - i / 11f));
            }
            return;
        }
        float[] top = project(t.x(), t.y() + t.height(), t.z()), bottom = project(t.x(), t.y(), t.z()),
                c = project(t.x(), mid, t.z());
        if (top == null || bottom == null || c == null) return;
        float hh = Math.abs(bottom[1] - top[1]) / 2 + 4, hw = hh * 0.55f;
        if (style == 1) {
            float len = hw * 0.45f;
            for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) {
                float x = c[0] + sx * hw, y = c[1] + sy * hh;
                g.line(x, y, x - sx * len, y, 2.5f, accent);
                g.line(x, y, x, y - sy * len, 2.5f, accent);
            }
        } else {
            double a = now * 2;
            float rad = hw * 0.8f;
            for (int i = 0; i < 4; i++) {
                double p = a + i * Math.PI / 2, q = p + Math.PI / 2;
                g.line(c[0] + rad * (float) Math.cos(p), c[1] + rad * (float) Math.sin(p),
                        c[0] + rad * (float) Math.cos(q), c[1] + rad * (float) Math.sin(q), 3, accent);
            }
        }
    }

    private void wings(Gfx g, GameState.Body me, int style, int accent, double now) {
        // Outline in wing space: distance out from the spine, height relative to the shoulders.
        float[][][] shapes = {
                {{0.1f, 0}, {0.6f, 0.45f}, {1.3f, 0.55f}, {1.15f, 0.15f}, {0.95f, -0.15f}, {0.7f, -0.35f}, {0.4f, -0.45f}},
                {{0.1f, 0}, {0.7f, 0.65f}, {1.4f, 0.4f}, {1.0f, 0.2f}, {1.1f, -0.4f}, {0.65f, -0.1f}, {0.5f, -0.55f}},
                {{0.1f, 0}, {0.5f, 0.3f}, {1.2f, 0.75f}, {0.9f, 0.2f}, {1.35f, -0.05f}, {0.8f, -0.15f}, {0.75f, -0.65f}},
                {{0.1f, 0}, {0.55f, 0.6f}, {1.1f, 0.55f}, {0.95f, 0.05f}, {0.55f, -0.1f}, {0.85f, -0.55f}, {0.35f, -0.55f}}};
        float[][] shape = shapes[Math.floorMod(style, shapes.length)];
        double yaw = Math.toRadians(me.yaw());
        double backX = Math.sin(yaw), backZ = -Math.cos(yaw), sideX = Math.cos(yaw), sideZ = Math.sin(yaw);
        double flap = 0.35 + Math.sin(now * 3) * 0.25, shoulder = me.y() + me.height() * 0.72;
        for (int side = -1; side <= 1; side += 2) {
            float[][] pts = new float[shape.length][];
            for (int i = 0; i < shape.length; i++) {
                double out = shape[i][0] * Math.cos(flap), back = 0.2 + shape[i][0] * Math.sin(flap);
                pts[i] = project(me.x() + sideX * out * side + backX * back, shoulder + shape[i][1],
                        me.z() + sideZ * out * side + backZ * back);
                if (pts[i] == null) return;
            }
            for (int i = 1; i + 1 < pts.length; i++)
                g.tri(pts[0][0], pts[0][1], pts[i][0], pts[i][1], pts[i + 1][0], pts[i + 1][1], Theme.alpha(accent, 0.38f));
            for (int i = 0; i < pts.length; i++) seg(g, pts[i], pts[(i + 1) % pts.length], 2, accent);
        }
    }

    /** Screen-space effects: crosshair, hit marker, direction arrows. */
    public void overlay(Gfx g, GameState s, App app, double now, float w, float h) {
        if (!s.world) return;
        float x = w / 2, y = h / 2;
        int accent = app.theme().accent;
        if (app.on("crosshair") && !s.thirdPerson) {
            float r = app.value("crosshair", "size") / 4f;
            int st = app.choice("crosshair", "style");
            if (st == 0) {
                g.line(x - r, y, x - r / 3, y, 2, accent);
                g.line(x + r / 3, y, x + r, y, 2, accent);
                g.line(x, y - r, x, y - r / 3, 2, accent);
                g.line(x, y + r / 3, x, y + r, 2, accent);
            } else if (st == 1) {
                g.circle(x, y, r / 3, accent);
            } else if (st == 2) {
                g.ring(x, y, r, 2, accent);
                g.circle(x, y, 1.5f, accent);
            } else {
                for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) {
                    g.line(x + i * r, y + j * r, x + i * r / 2, y + j * r, 2, accent);
                    g.line(x + i * r, y + j * r, x + i * r, y + j * r / 2, 2, accent);
                }
            }
        }
        float since = (float) (now - hitAt);
        if (app.on("hitmarker") && since < 0.35f) {
            float r = app.value("hitmarker", "size"), in = r * 0.45f;
            int col = Theme.alpha(0xFFFFFF, 1 - since / 0.35f);
            for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2)
                g.line(x + i * in, y + j * in, x + i * r, y + j * r, 2, col);
        }
        if (app.on("arrows") && s.self != null) {
            float radius = app.value("arrows", "radius");
            for (GameState.Body p : s.visiblePlayers) {
                double bearing = Math.toDegrees(Math.atan2(-(p.x() - s.self.x()), p.z() - s.self.z()));
                double a = Math.toRadians(bearing - s.camYaw);
                float dx = (float) Math.sin(a), dy = (float) -Math.cos(a);
                float tx = x + dx * (radius + 14), ty = y + dy * (radius + 14), bx = x + dx * radius, by = y + dy * radius;
                g.tri(tx, ty, bx - dy * 7, by + dx * 7, bx + dy * 7, by - dx * 7, accent);
            }
        }
    }
}

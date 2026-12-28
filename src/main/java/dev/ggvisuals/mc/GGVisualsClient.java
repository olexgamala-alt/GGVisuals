package dev.ggvisuals.mc;

import dev.ggvisuals.core.App;
import dev.ggvisuals.core.Feature;
import dev.ggvisuals.core.Font;
import dev.ggvisuals.core.Keys;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

public final class GGVisualsClient implements ClientModInitializer {
    public static App app;
    private static Tools tools;
    private static Snapshot snapshot;
    private static GlGfx gfx;
    private static boolean failed, leftDown, rightDown;
    private static final Set<Integer> held = new HashSet<>();

    @Override
    public void onInitializeClient() {
        app = new App(FabricLoader.getInstance().getConfigDir().resolve("ggvisuals/settings.properties"), new GamePlatform());
        app.cfg.remove("acc.active"); // the game starts with the launcher account again
        tools = new Tools(app);
        snapshot = new Snapshot();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.screen instanceof TitleScreen && !failed) mc.setScreen(new GGScreen(App.Screen.MENU));
            tools.tick();
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player && entity instanceof LivingEntity) {
                app.fx.hit(GLFW.glfwGetTime());
                if (entity instanceof Player other) tools.attacked(other);
            }
            return InteractionResult.PASS;
        });
    }

    /** Sky colour for the Sky feature, or 0 to keep the game's own. */
    public static int skyColor() {
        if (app == null || !app.on("sky")) return 0;
        int[] colors = {0xFFE8825A, 0xFF0B1030, 0xFF2FB8B0, 0xFFE58BC0};
        return colors[app.choice("sky", "style")];
    }

    /** Cursor in framebuffer pixels. */
    static float[] mouse() {
        long window = GLFW.glfwGetCurrentContext();
        double[] x = new double[1], y = new double[1];
        int[] ww = new int[1], wh = new int[1], fw = new int[1], fh = new int[1];
        GLFW.glfwGetCursorPos(window, x, y);
        GLFW.glfwGetWindowSize(window, ww, wh);
        GLFW.glfwGetFramebufferSize(window, fw, fh);
        return new float[]{(float) (x[0] * fw[0] / Math.max(1, ww[0])), (float) (y[0] * fh[0] / Math.max(1, wh[0]))};
    }

    /** Called right before the finished frame is shown. */
    public static void renderFrame() {
        if (app == null || failed) return;
        try {
            frame();
        } catch (RuntimeException e) {
            // Never take the game down because of the overlay.
            failed = true;
            org.slf4j.LoggerFactory.getLogger("ggvisuals").error("Overlay disabled after an error", e);
            if (Minecraft.getInstance().screen instanceof GGScreen) Minecraft.getInstance().setScreen(null);
        }
    }

    private static void frame() {
        Minecraft mc = Minecraft.getInstance();
        long window = GLFW.glfwGetCurrentContext();
        input(mc, window);
        if (mc.getOverlay() != null) return;
        boolean ours = mc.screen instanceof GGScreen;
        boolean playing = mc.level != null && (mc.screen == null || mc.screen instanceof ChatScreen) && !mc.options.hideGui;
        if (!ours && !playing) return;
        if (gfx == null) gfx = new GlGfx(new Font());
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetFramebufferSize(window, w, h);
        if (w[0] <= 0 || h[0] <= 0) return;
        float[] m = mouse();
        app.drag(m[0], m[1]);
        gfx.begin(w[0], h[0]);
        app.frame(gfx, snapshot.take(leftDown, rightDown), w[0], h[0], m[0], m[1], GLFW.glfwGetTime());
        gfx.end();
    }

    private static boolean pressed(long window, int key, boolean active) {
        if (key == Keys.NONE) return false;
        boolean down = GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
        if (!down) {
            held.remove(key);
            return false;
        }
        return held.add(key) && active;
    }

    private static void input(Minecraft mc, long window) {
        boolean l = GLFW.glfwGetMouseButton(window, 0) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(window, 1) == GLFW.GLFW_PRESS;
        if (l && !leftDown && mc.screen == null) snapshot.clicked(true);
        if (r && !rightDown && mc.screen == null) snapshot.clicked(false);
        leftDown = l;
        rightDown = r;

        boolean active = mc.screen == null && mc.player != null && mc.gameMode != null;
        if (pressed(window, app.menuKey(), active)) {
            mc.setScreen(new GGScreen(App.Screen.CLIENT));
            return;
        }
        for (Feature f : app.features) {
            for (Feature.Setting s : f.settings) {
                if (s.kind() != Feature.Kind.KEY || !pressed(window, app.key(f.id, s.key()), active)) continue;
                if (s.key().equals("key")) app.toggle(f.id);
                else if (!app.on(f.id)) continue;
                else if (s.key().equals("throw")) tools.throwPearl();
                else if (s.key().equals("equip")) tools.equipElytra();
                else if (s.key().equals("restore")) tools.restoreChestplate();
                else if (s.key().startsWith("k")) tools.send(app.text(f.id, "t" + s.key().substring(1)));
            }
        }
    }
}

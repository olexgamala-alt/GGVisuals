package dev.ggvisuals.mc;

import dev.ggvisuals.core.App;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class Tools {
    private final Minecraft mc = Minecraft.getInstance();
    private final App app;
    private final Map<Player, Long> attacked = new HashMap<>();
    private final Random random = new Random();
    private long lastMessage;
    private int phrase;

    Tools(App app) { this.app = app; }

    void attacked(Player target) { attacked.put(target, System.currentTimeMillis()); }

    void tick() {
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null) {
            attacked.clear();
            return;
        }
        if (app.on("autosprint") && mc.screen == null) sprint(p);
        if (app.on("bow") && p.isUsingItem() && p.getUseItem().is(Items.BOW)) {
            // Releases through the normal game action at a chosen charge (20 ticks = full).
            int[] ticks = {20, 14, 8};
            if (p.getTicksUsingItem() >= ticks[app.choice("bow", "mode")]) mc.gameMode.releaseUsingItem(p);
        }
        long now = System.currentTimeMillis();
        attacked.entrySet().removeIf(e -> {
            if (app.on("killmsg") && e.getKey().isDeadOrDying()) {
                killMessage();
                return true;
            }
            return now - e.getValue() > 6000;
        });
    }

    private void sprint(LocalPlayer p) {
        boolean moving = mc.options.keyUp.isDown();
        if (app.choice("autosprint", "mode") == 1)
            moving |= mc.options.keyLeft.isDown() || mc.options.keyRight.isDown();
        if (moving && !p.isShiftKeyDown() && !p.isUsingItem() && !p.horizontalCollision
                && p.getFoodData().getFoodLevel() > 6) p.setSprinting(true);
    }

    private void killMessage() {
        String[] all = new String[4];
        int n = 0;
        for (int i = 0; i < 4; i++) {
            String s = app.text("killmsg", "t" + i).trim();
            if (!s.isEmpty()) all[n++] = s;
        }
        if (n == 0) return;
        send(all[app.choice("killmsg", "order") == 0 ? phrase++ % n : random.nextInt(n)]);
    }

    /** Sends through the normal chat path, at most once per second. */
    void send(String text) {
        String s = text.trim();
        if (s.isEmpty() || mc.player == null || System.currentTimeMillis() - lastMessage < 1000) return;
        lastMessage = System.currentTimeMillis();
        if (s.length() > 256) s = s.substring(0, 256);
        if (s.startsWith("/")) mc.player.connection.sendCommand(s.substring(1));
        else mc.player.connection.sendChat(s);
    }

    void throwPearl() {
        LocalPlayer p = mc.player;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (!stack.is(Items.ENDER_PEARL)) continue;
            if (p.getCooldowns().isOnCooldown(stack)) return;
            int previous = p.getInventory().getSelectedSlot();
            p.getInventory().setSelectedSlot(i);
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            p.swing(InteractionHand.MAIN_HAND);
            p.getInventory().setSelectedSlot(previous);
            return;
        }
        app.toast(app.tr("Немає перлів у хотбарі", "Нет перлов в хотбаре", "No pearl in the hotbar"));
    }

    void equipElytra() {
        if (!mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) swapChest(s -> s.is(Items.ELYTRA));
    }

    void restoreChestplate() {
        Predicate<ItemStack> chestplate = s -> {
            var equippable = s.get(DataComponents.EQUIPPABLE);
            return equippable != null && equippable.slot() == EquipmentSlot.CHEST && !s.is(Items.ELYTRA);
        };
        if (!chestplate.test(mc.player.getItemBySlot(EquipmentSlot.CHEST))) swapChest(chestplate);
    }

    private void swapChest(Predicate<ItemStack> wanted) {
        LocalPlayer p = mc.player;
        if (p.containerMenu != p.inventoryMenu || !p.containerMenu.getCarried().isEmpty()) return;
        for (int i = 0; i < 36; i++) {
            if (!wanted.test(p.getInventory().getItem(i))) continue;
            int slot = i < 9 ? 36 + i : i;
            int id = p.inventoryMenu.containerId;
            for (int target : new int[]{slot, 6, slot})
                mc.gameMode.handleInventoryMouseClick(id, target, 0, ClickType.PICKUP, p);
            return;
        }
        app.toast(app.tr("Предмет не знайдено", "Предмет не найден", "Item not found"));
    }
}

package dev.ggvisuals.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ggvisuals.mc.GGVisualsClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First-person hand position and size. */
@Mixin(ItemInHandRenderer.class)
public class HandsMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), require = 0)
    private void ggvisuals$before(float partialTick, PoseStack pose, SubmitNodeCollector collector, LocalPlayer player,
                                  int light, CallbackInfo ci) {
        pose.pushPose();
        var app = GGVisualsClient.app;
        if (app == null || !app.on("hands")) return;
        float k = app.value("hands", "scale") / 100f;
        pose.translate(app.value("hands", "x") / 250f, app.value("hands", "y") / 250f, -0.7f);
        pose.scale(k, k, k);
        pose.translate(0f, 0f, 0.7f);
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"), require = 0)
    private void ggvisuals$after(float partialTick, PoseStack pose, SubmitNodeCollector collector, LocalPlayer player,
                                 int light, CallbackInfo ci) {
        pose.popPose();
    }
}

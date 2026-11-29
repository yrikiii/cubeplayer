package ru.cubeplayer.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.cubeplayer.CubePlayerClient;

@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {
    // Прячем обычную модель своего игрока (в инвентаре она остаётся)
    @Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"), cancellable = true)
    private void cubeplayer$hide(AbstractClientPlayerEntity player, float yaw, float tickDelta,
                                 MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (CubePlayerClient.enabled && player == client.player
                && !(client.currentScreen instanceof HandledScreen<?>)) {
            ci.cancel();
        }
    }
}

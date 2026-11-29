package ru.cubeplayer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

public class CubePlayerClient implements ClientModInitializer {
    public static boolean enabled = true;
    private static final CubeBody BODY = new CubeBody();

    @Override
    public void onInitializeClient() {
        KeyBinding toggle = key("Включить/выключить кубики", GLFW.GLFW_KEY_V);
        KeyBinding cube = key("Форма куба", GLFW.GLFW_KEY_G);
        KeyBinding disguise = key("Маскировка под блок", GLFW.GLFW_KEY_H);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                enabled = !enabled;
                BODY.reset();
                say(client, enabled ? "Кубики включены" : "Кубики выключены");
            }
            while (cube.wasPressed()) {
                BODY.cubeForm = !BODY.cubeForm;
                BODY.disguise = null;
                say(client, BODY.cubeForm ? "Форма куба" : "Обычная форма");
            }
            while (disguise.wasPressed()) toggleDisguise(client);

            if (client.world == null || client.player == null) BODY.reset();
            else if (enabled && !client.isPaused()) BODY.tick(client.player);
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (enabled) BODY.render(context);
        });
    }

    private static void toggleDisguise(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (BODY.disguise != null) {
            BODY.disguise = null;
            say(client, "Маскировка снята");
            return;
        }
        HitResult hit = client.crosshairTarget;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.world.getBlockState(blockHit.getBlockPos());
            BODY.disguise = state;
            BODY.disguiseColor = state.getMapColor(client.world, blockHit.getBlockPos()).color;
            BODY.cubeForm = false;
            say(client, "Маскировка: " + state.getBlock().getName().getString());
        } else {
            say(client, "Наведись на блок");
        }
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding(name, InputUtil.Type.KEYSYM, code, "Cube Player"));
    }

    private static void say(MinecraftClient client, String text) {
        if (client.player != null) client.player.sendMessage(Text.literal(text), true);
    }
}

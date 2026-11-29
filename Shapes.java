package ru.cubeplayer;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterials;
import net.minecraft.item.DyeableArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Формы из кубиков. x: влево от игрока, y: вверх, z: вперёд. */
public class Shapes {
    public static final float PX = 0.9375f / 16f;

    public record Point(float x, float y, float z, int color) {}

    private Identifier skinId;
    private int[] skin;
    private int skinWidth, skinHeight, skinAge;

    public void forgetSkin() {
        skin = null;
        skinId = null;
    }

    /** Читает пиксели скина из видеопамяти (обновляет раз в 2 секунды). */
    private void loadSkin(ClientPlayerEntity player) {
        Identifier id = player.getSkinTexture();
        if (skin != null && id.equals(skinId) && ++skinAge < 40) return;
        skinAge = 0;
        skinId = id;
        MinecraftClient.getInstance().getTextureManager().getTexture(id).bindTexture();
        int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (w < 64 || h < 64) return;
        try (NativeImage image = new NativeImage(w, h, false)) {
            image.loadFromTextureImage(0, false);
            int[] data = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) data[x + y * w] = image.getColor(x, y); // ABGR
            }
            skin = data;
            skinWidth = w;
            skinHeight = h;
        }
    }

    /** Цвет пикселя скина в RGB, либо -1 если прозрачный. */
    private int pixel(int u, int v) {
        if (skin == null) return 0x888888;
        int c = skin[(u * skinWidth / 64) + (v * skinHeight / 64) * skinWidth];
        if ((c >>> 24) < 128) return -1;
        return ((c & 255) << 16) | (c & 0xFF00) | ((c >> 16) & 255);
    }

    public List<Point> human(ClientPlayerEntity p) {
        loadSkin(p);
        List<Point> out = new ArrayList<>();
        int arm = "slim".equals(p.getModel()) ? 3 : 4;
        float swing = MathHelper.cos(p.limbAnimator.getPos() * 0.6662f)
                * Math.min(p.limbAnimator.getSpeed(), 1f);
        if (p.handSwinging) swing *= 0.5f;
        float punch = p.handSwinging ? -MathHelper.sin(p.getHandSwingProgress(1f) * MathHelper.PI) * 1.5f : 0;
        float sneak = p.isInSneakingPose() ? 3 : 0;

        int head = armor(p, EquipmentSlot.HEAD);
        int chest = armor(p, EquipmentSlot.CHEST);
        int legs = armor(p, EquipmentSlot.LEGS);
        int feet = armor(p, EquipmentSlot.FEET);

        // x0, y0, z0, ширина, высота, глубина, u, v, uСлоя, vСлоя, угол, опора, броня, броняСапог
        box(out, -4, 24 - sneak, -4, 8, 8, 8, 0, 0, 32, 0, 0, 0, head, -1);
        box(out, -4, 12 - sneak / 2, -2, 8, 12, 4, 16, 16, 16, 32, 0, 0, chest, -1);
        box(out, -4 - arm, 12 - sneak, -2, arm, 12, 4, 40, 16, 40, 32, swing * 1.0f + punch, 22 - sneak, chest, -1);
        box(out, 4, 12 - sneak, -2, arm, 12, 4, 32, 48, 48, 48, -swing * 1.0f, 22 - sneak, chest, -1);
        box(out, -4, 0, -2, 4, 12, 4, 0, 16, 0, 32, -swing * 1.2f, 12, legs, feet);
        box(out, 0, 0, -2, 4, 12, 4, 16, 48, 0, 48, swing * 1.2f, 12, legs, feet);
        return out;
    }

    private void box(List<Point> out, float x0, float y0, float z0, int w, int h, int d,
                     int u, int v, int ou, int ov, float angle, float pivot, int armor, int boots) {
        float cos = MathHelper.cos(angle), sin = MathHelper.sin(angle);
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                for (int k = 0; k < d; k++) {
                    if (i > 0 && i < w - 1 && j > 0 && j < h - 1 && k > 0 && k < d - 1) continue;
                    // Какая грань скина отвечает за этот кубик
                    int tu, tv;
                    if (k == d - 1)      { tu = d + i;                 tv = d + h - 1 - j; } // перед
                    else if (k == 0)     { tu = 2 * d + w + w - 1 - i; tv = d + h - 1 - j; } // зад
                    else if (i == 0)     { tu = k;                     tv = d + h - 1 - j; } // правый бок
                    else if (i == w - 1) { tu = d + w + d - 1 - k;     tv = d + h - 1 - j; } // левый бок
                    else if (j == h - 1) { tu = d + i;                 tv = k; }             // верх
                    else                 { tu = d + w + i;             tv = k; }             // низ

                    int color = pixel(ou + tu, ov + tv);
                    if (color < 0) color = pixel(u + tu, v + tv);
                    if (color < 0) color = 0x333333;
                    int cover = (boots >= 0 && j < 4) ? boots : armor;
                    if (cover >= 0) color = shade(cover, i * 7 + j * 13 + k * 5);

                    float x = x0 + i + 0.5f, y = y0 + j + 0.5f, z = z0 + k + 0.5f;
                    float dy = y - pivot;
                    if (angle != 0) {
                        y = pivot + dy * cos + z * sin;
                        z = -dy * sin + z * cos;
                    }
                    out.add(new Point(x * PX, y * PX, z * PX, color));
                }
            }
        }
    }

    public List<Point> boat(ClientPlayerEntity p) {
        List<Point> base = human(p);
        List<Point> out = new ArrayList<>(base.size());
        float s = PX * 1.4f;
        float row = MathHelper.sin(p.age * 0.35f) * (p.getVelocity().horizontalLengthSquared() > 0.001 ? 4 : 1);
        List<int[]> slots = new ArrayList<>();
        for (int x = -7; x <= 7; x++) {
            for (int z = -10; z <= 10; z++) {
                boolean rim = Math.abs(x) == 7 || Math.abs(z) == 10;
                if (Math.abs(x) + Math.abs(z) > 15) continue; // скруглённые углы
                boolean edge = rim || Math.abs(x) + Math.abs(z) >= 14;
                slots.add(new int[]{x, 6, z});                 // дно
                if (edge) for (int y = 7; y <= 11; y++) slots.add(new int[]{x, y, z}); // борта
            }
        }
        for (int side = -1; side <= 1; side += 2) {            // вёсла
            for (int a = 8; a <= 13; a++) {
                for (int z = -2; z <= 2; z++) slots.add(new int[]{side * a, 9, z, 1});
            }
        }
        for (int i = 0; i < slots.size(); i++) {
            int[] q = slots.get(i);
            int color = base.get(i * base.size() / slots.size()).color();
            float z = q.length > 3 ? q[2] + row : q[2];
            out.add(new Point(q[0] * s, q[1] * s, z * s, color));
        }
        return out;
    }

    public List<Point> cube(ClientPlayerEntity p) {
        List<Point> base = human(p);
        List<Point> out = new ArrayList<>();
        int n = 12;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                for (int k = 0; k < n; k++) {
                    if (i > 0 && i < n - 1 && j > 0 && j < n - 1 && k > 0 && k < n - 1) continue;
                    // нижние ряды берут цвет ног, верхние — головы
                    int index = Math.floorMod((n - 1 - j) * base.size() / n + i * 7 + k * 3, base.size());
                    out.add(new Point((i - 5.5f) * PX, (j + 0.5f) * PX, (k - 5.5f) * PX,
                            base.get(index).color()));
                }
            }
        }
        return out;
    }

    public List<Point> block(int color) {
        List<Point> out = new ArrayList<>();
        int n = 12;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                for (int k = 0; k < n; k++) {
                    if (i > 0 && i < n - 1 && j > 0 && j < n - 1 && k > 0 && k < n - 1) continue;
                    out.add(new Point((i - 5.5f) / n, (j + 0.5f) / n, (k - 5.5f) / n,
                            shade(color, i * 31 + j * 17 + k * 11)));
                }
            }
        }
        return out;
    }

    private static int armor(ClientPlayerEntity p, EquipmentSlot slot) {
        ItemStack stack = p.getEquippedStack(slot);
        if (!(stack.getItem() instanceof ArmorItem item)) return -1;
        if (item instanceof DyeableArmorItem dye) return dye.getColor(stack);
        var m = item.getMaterial();
        if (m == ArmorMaterials.GOLD) return 0xF2C93A;
        if (m == ArmorMaterials.DIAMOND) return 0x45D6CF;
        if (m == ArmorMaterials.IRON) return 0xC8C8C8;
        if (m == ArmorMaterials.NETHERITE) return 0x47393F;
        if (m == ArmorMaterials.CHAIN) return 0x80858A;
        if (m == ArmorMaterials.TURTLE) return 0x3FA34D;
        return -1;
    }

    private static int shade(int rgb, int seed) {
        float s = 0.78f + Math.floorMod(seed, 7) * 0.055f;
        int r = Math.min(255, (int) (((rgb >> 16) & 255) * s));
        int g = Math.min(255, (int) (((rgb >> 8) & 255) * s));
        int b = Math.min(255, (int) ((rgb & 255) * s));
        return (r << 16) | (g << 8) | b;
    }
}

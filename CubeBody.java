package ru.cubeplayer;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Хранит кубики, двигает их к нужной форме и рисует. */
public class CubeBody {
    private static final class Cube {
        float x, y, z, px, py, pz, vx, vy, vz;
        int color;
    }

    public boolean cubeForm;
    public BlockState disguise;
    public int disguiseColor;

    private final List<Cube> cubes = new ArrayList<>();
    private final Random random = new Random();
    private final Shapes shapes = new Shapes();
    private String lastForm = "";
    private float size = Shapes.PX;

    public void reset() {
        cubes.clear();
        lastForm = "";
        shapes.forgetSkin();
    }

    public void tick(ClientPlayerEntity player) {
        List<Shapes.Point> target;
        String form;
        if (disguise != null) {
            form = "block" + disguiseColor;
            target = shapes.block(disguiseColor);
            size = 1f / 12;
        } else if (cubeForm) {
            form = "cube";
            target = shapes.cube(player);
            size = Shapes.PX;
        } else if (player.isTouchingWater()) {
            form = "boat";
            target = shapes.boat(player);
            size = Shapes.PX * 1.4f;
        } else {
            form = "human";
            target = shapes.human(player);
            size = Shapes.PX;
        }
        if (target.isEmpty()) return;

        boolean changed = !form.equals(lastForm);
        lastForm = form;

        while (cubes.size() < target.size()) {
            Cube c = new Cube();
            Shapes.Point p = target.get(cubes.size());
            c.x = c.px = p.x();
            c.y = c.py = p.y();
            c.z = c.pz = p.z();
            cubes.add(c);
        }
        while (cubes.size() > target.size()) cubes.remove(cubes.size() - 1);

        for (int i = 0; i < cubes.size(); i++) {
            Cube c = cubes.get(i);
            Shapes.Point p = target.get(i);
            c.px = c.x;
            c.py = c.y;
            c.pz = c.z;
            c.color = p.color();
            if (changed) { // рассыпаемся при смене формы
                c.vx = (random.nextFloat() - 0.5f) * 0.35f;
                c.vy = random.nextFloat() * 0.25f;
                c.vz = (random.nextFloat() - 0.5f) * 0.35f;
            }
            c.vx *= 0.75f;
            c.vy *= 0.75f;
            c.vz *= 0.75f;
            c.x += c.vx + (p.x() - c.x) * 0.45f;
            c.y += c.vy + (p.y() - c.y) * 0.45f;
            c.z += c.vz + (p.z() - c.z) * 0.45f;
        }
    }

    public void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || cubes.isEmpty()) return;
        if (player.isSpectator() || player.isInvisible()) return;
        if (!context.camera().isThirdPerson()) return;

        float delta = context.tickDelta();
        Vec3d cam = context.camera().getPos();
        double ox = MathHelper.lerp(delta, player.lastRenderX, player.getX()) - cam.x;
        double oy = MathHelper.lerp(delta, player.lastRenderY, player.getY()) - cam.y;
        double oz = MathHelper.lerp(delta, player.lastRenderZ, player.getZ()) - cam.z;

        float yaw = disguise != null ? 0
                : MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw);
        float cos = MathHelper.cos(yaw * MathHelper.RADIANS_PER_DEGREE);
        float sin = MathHelper.sin(yaw * MathHelper.RADIANS_PER_DEGREE);

        int light = client.world.getLightLevel(player.getBlockPos().up());
        float bright = 0.3f + 0.7f * light / 15f;

        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.disableCull();

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        float h = size * 0.48f;
        for (Cube c : cubes) {
            float lx = MathHelper.lerp(delta, c.px, c.x);
            float ly = MathHelper.lerp(delta, c.py, c.y);
            float lz = MathHelper.lerp(delta, c.pz, c.z);
            float x = (float) ox + lx * cos - lz * sin;
            float y = (float) oy + ly;
            float z = (float) oz + lx * sin + lz * cos;
            drawCube(buffer, m, x, y, z, h, c.color, bright);
        }
        tessellator.draw();
        RenderSystem.enableCull();
    }

    private static void drawCube(BufferBuilder b, Matrix4f m, float x, float y, float z,
                                 float h, int rgb, float light) {
        float a = x - h, d = x + h, e = y - h, f = y + h, g = z - h, i = z + h;
        quad(b, m, rgb, light,        a, f, g,  a, f, i,  d, f, i,  d, f, g); // верх
        quad(b, m, rgb, light * 0.5f, a, e, g,  d, e, g,  d, e, i,  a, e, i); // низ
        quad(b, m, rgb, light * 0.8f, a, e, g,  a, f, g,  d, f, g,  d, e, g);
        quad(b, m, rgb, light * 0.8f, a, e, i,  d, e, i,  d, f, i,  a, f, i);
        quad(b, m, rgb, light * 0.65f, a, e, g, a, e, i,  a, f, i,  a, f, g);
        quad(b, m, rgb, light * 0.65f, d, e, g, d, f, g,  d, f, i,  d, e, i);
    }

    private static void quad(BufferBuilder b, Matrix4f m, int rgb, float s, float... v) {
        int r = (int) (((rgb >> 16) & 255) * s);
        int g = (int) (((rgb >> 8) & 255) * s);
        int bl = (int) ((rgb & 255) * s);
        for (int k = 0; k < 12; k += 3) {
            b.vertex(m, v[k], v[k + 1], v[k + 2]).color(r, g, bl, 255).next();
        }
    }
}

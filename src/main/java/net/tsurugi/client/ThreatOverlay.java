package net.tsurugi.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.tsurugi.suit.ThreatScanner;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Sensor outlines as a 2D screen-space overlay. Every flagged entity's bounding box is projected onto the
 * screen and its outline is drawn on the HUD layer, so it always sits on top of walls and terrain no matter
 * the graphics mode (Fast / Fancy / Fabulous), shaders, or what the world renderer is doing that frame.
 * (The old 3D line render lived inside the world pipeline and flickered / got depth-composited away.)
 */
public final class ThreatOverlay {
    private record Rect(int x1, int y1, int x2, int y2, int color) {}

    private static final float NEAR = 0.05F;
    private static final List<Rect> RECTS = new ArrayList<>();

    private ThreatOverlay() {}

    private static int color(byte cat) {
        return switch (cat) {
            case ThreatScanner.AGGRESSIVE -> 0xFFFF2619;
            case ThreatScanner.ACTIVITY -> 0xFFFFE619;
            case ThreatScanner.DANGER -> 0xFFFF19E6;
            default -> 0xFFFF8C19;
        };
    }

    /** Called every frame from the world render event: works out each outline's screen rectangle. */
    public static void capture(Camera camera, float pt) {
        RECTS.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || ClientThreats.get().isEmpty()) return;

        long now = mc.level.getGameTime();
        Vec3 cam = camera.getPosition();
        Matrix4f proj = new Matrix4f(RenderSystem.getProjectionMatrix());
        Matrix4f view = new Matrix4f()
                .rotateX(camera.getXRot() * Mth.DEG_TO_RAD)
                .rotateY((camera.getYRot() + 180.0F) * Mth.DEG_TO_RAD);
        float w = mc.getWindow().getGuiScaledWidth();
        float h = mc.getWindow().getGuiScaledHeight();

        for (Map.Entry<Integer, ClientThreats.Entry> en : ClientThreats.get().entrySet()) {
            if (en.getValue().expires() < now) continue;
            Entity ent = mc.level.getEntity(en.getKey());
            if (ent == null || !ent.isAlive()) continue;
            if (!ClientThreats.through && !mc.player.hasLineOfSight(ent)) continue;

            double dx = Mth.lerp(pt, ent.xOld, ent.getX()) - ent.getX();
            double dy = Mth.lerp(pt, ent.yOld, ent.getY()) - ent.getY();
            double dz = Mth.lerp(pt, ent.zOld, ent.getZ()) - ent.getZ();
            AABB box = ent.getBoundingBox().move(dx, dy, dz).inflate(0.05);

            // 8 corners in view space
            Vector4f[] v = new Vector4f[8];
            for (int i = 0; i < 8; i++) {
                v[i] = new Vector4f(
                        (float) (((i & 1) == 0 ? box.minX : box.maxX) - cam.x),
                        (float) (((i & 2) == 0 ? box.minY : box.maxY) - cam.y),
                        (float) (((i & 4) == 0 ? box.minZ : box.maxZ) - cam.z), 1.0F);
                view.transform(v[i]);
            }

            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            boolean any = false;
            // walk the 12 edges, clipping each against the near plane (in view space the camera looks down -z)
            for (int a = 0; a < 8; a++) {
                for (int bit = 1; bit <= 4; bit <<= 1) {
                    if ((a & bit) != 0) continue;
                    Vector4f pa = v[a];
                    Vector4f pb = v[a | bit];
                    boolean fa = pa.z < -NEAR;
                    boolean fb = pb.z < -NEAR;
                    if (!fa && !fb) continue;
                    Vector4f qa = pa;
                    Vector4f qb = pb;
                    if (!fa) {
                        qa = new Vector4f(pa).lerp(pb, (-NEAR - pa.z) / (pb.z - pa.z));
                    } else if (!fb) {
                        qb = new Vector4f(pb).lerp(pa, (-NEAR - pb.z) / (pa.z - pb.z));
                    }
                    for (Vector4f q : new Vector4f[] {qa, qb}) {
                        Vector4f c = new Vector4f(q.x, q.y, q.z, 1.0F);
                        proj.transform(c);
                        if (c.w <= 1.0E-5F) continue;
                        float sx = (c.x / c.w * 0.5F + 0.5F) * w;
                        float sy = (1.0F - (c.y / c.w * 0.5F + 0.5F)) * h;
                        minX = Math.min(minX, sx);
                        maxX = Math.max(maxX, sx);
                        minY = Math.min(minY, sy);
                        maxY = Math.max(maxY, sy);
                        any = true;
                    }
                }
            }
            if (!any) continue;
            if (maxX < -50 || maxY < -50 || minX > w + 50 || minY > h + 50) continue;
            RECTS.add(new Rect(Math.round(minX), Math.round(minY), Math.round(maxX), Math.round(maxY),
                    color(en.getValue().cat())));
        }
    }

    /** Called from the HUD render event. */
    public static void draw(GuiGraphics g) {
        if (RECTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        for (Rect r : RECTS) {
            hline(g, r.x1, r.x2, r.y1, w, h, r.color);
            hline(g, r.x1, r.x2, r.y2, w, h, r.color);
            vline(g, r.x1, r.y1, r.y2, w, h, r.color);
            vline(g, r.x2, r.y1, r.y2, w, h, r.color);
        }
    }

    private static void hline(GuiGraphics g, int x1, int x2, int y, int w, int h, int color) {
        if (y < 0 || y >= h) return;
        int a = Math.max(0, x1);
        int b = Math.min(w, x2 + 1);
        if (a < b) g.fill(a, y, b, y + 1, color);
    }

    private static void vline(GuiGraphics g, int x, int y1, int y2, int w, int h, int color) {
        if (x < 0 || x >= w) return;
        int a = Math.max(0, y1);
        int b = Math.min(h, y2 + 1);
        if (a < b) g.fill(x, a, x + 1, b, color);
    }
}

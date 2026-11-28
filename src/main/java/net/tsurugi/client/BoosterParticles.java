package net.tsurugi.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.tsurugi.suit.TsurugiSuit;

/**
 * Flame and smoke jetting out of the four back-mounted booster nozzles of every flying suit (yours and other
 * players'). Spawned on the client, from the same nozzle positions the booster model is drawn at, and
 * thrown backwards along the body so it actually looks like exhaust.
 */
public final class BoosterParticles {
    /** {sideways model px, px below the shoulder line, px behind the body center} (matches BoosterLayer). */
    private static final double[][] NOZZLES = {
            {-3, 2.5, 9.8}, {3, 2.5, 9.8},
            {-3, 7.5, 8.8}, {3, 7.5, 8.8},
    };
    private static final double FLAME_SPEED = 0.45;
    private static final double SMOKE_SPEED = 0.28;

    private BoosterParticles() {}

    /** Once per client tick. {@code localBoosting}: the thruster key is held (covers the launch off the ground). */
    public static void tick(Minecraft mc, boolean localBoosting) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        for (AbstractClientPlayer p : level.players()) {
            if (p.isInvisible() || !TsurugiSuit.isPiloting(p)) continue;
            if (p.isFallFlying() || (p == mc.player && localBoosting)) {
                emit(level, p);
            }
        }
    }

    private static void emit(ClientLevel level, AbstractClientPlayer p) {
        RandomSource rnd = level.random;
        double unit = 0.9375 / 16.0 * TsurugiSuit.MODEL_SCALE;

        // body axis (feet -> head) and the direction the back faces
        Vec3 axis;
        Vec3 back;
        double lift = 0.0;
        if (p.isFallFlying()) {
            // gliding: the body lies along the view direction, back to the sky
            Vec3 look = p.getLookAngle();
            double hl = Math.sqrt(look.x * look.x + look.z * look.z);
            double fx;
            double fz;
            if (hl > 1.0E-4) {
                fx = look.x / hl;
                fz = look.z / hl;
            } else {
                float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
                fx = -Mth.sin(yaw);
                fz = Mth.cos(yaw);
            }
            axis = look;
            back = new Vec3(-fx * look.y, hl, -fz * look.y);
        } else {
            float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
            axis = new Vec3(0, 1, 0);
            back = new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw));
            lift = p.isCrouching() ? -0.3 : 0.0;
        }
        Vec3 side = axis.cross(back);

        // per-tick displacement; spawn halfway along it so the flame never appears ahead of the drawn nozzle
        Vec3 move = new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo);
        Vec3 base = new Vec3(p.getX(), p.getY(), p.getZ()).subtract(move.scale(0.5))
                .add(axis.scale(24.0 * unit)).add(0, lift, 0);

        for (double[] n : NOZZLES) {
            Vec3 pos = base.add(side.scale(n[0] * unit)).subtract(axis.scale(n[1] * unit)).add(back.scale(n[2] * unit));
            for (int i = 0; i < 2; i++) {
                Vec3 v = move.add(back.scale(FLAME_SPEED * (0.8 + rnd.nextDouble() * 0.4)))
                        .add((rnd.nextDouble() - 0.5) * 0.06, (rnd.nextDouble() - 0.5) * 0.06,
                                (rnd.nextDouble() - 0.5) * 0.06);
                level.addParticle(ParticleTypes.FLAME, pos.x, pos.y, pos.z, v.x, v.y, v.z);
            }
            Vec3 sv = move.scale(0.8).add(back.scale(SMOKE_SPEED * (0.8 + rnd.nextDouble() * 0.4)))
                    .add((rnd.nextDouble() - 0.5) * 0.05, (rnd.nextDouble() - 0.5) * 0.05,
                            (rnd.nextDouble() - 0.5) * 0.05);
            level.addParticle(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, sv.x, sv.y, sv.z);
        }
    }
}

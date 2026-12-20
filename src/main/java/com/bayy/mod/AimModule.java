package com.bayy.mod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BowItem;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

public class AimModule {
    static final double RANGE = 40.0;
    static final double CONE = 70.0;     // sudut pandang pencarian target (derajat total)
    static final double JITTER = 2.0;    // kuat geter sebelum lock (derajat)
    static final Random RNG = new Random();

    static LivingEntity lockTarget = null;
    static int lockTicks = 0;

    public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
        Config c = Config.get();
        if (!c.aimEnabled || (!c.aimPlayer && !c.aimMob)
                || !(p.getMainHandStack().getItem() instanceof BowItem) || !p.isUsingItem()) {
            lockTarget = null;
            lockTicks = 0;
            return;
        }
        float pull = BowItem.getPullProgress(p.getItemUseTime());
        if (pull < 0.1f) return;
        double speed = pull * 3.0; // kecepatan panah (blok/tick)

        LivingEntity t = lockTarget;
        if (t == null || !stillValid(p, t, c)) {
            t = pick(mc, p, c);
            lockTarget = t;
            lockTicks = 0;
            if (t == null) return;
        }
        lockTicks++;

        Vec3d eye = p.getEyePos();
        Vec3d pos = t.getPos().add(0, t.getHeight() * 0.7, 0);
        // prediksi gerak target (horizontal)
        Vec3d vel = new Vec3d(t.getX() - t.prevX, 0, t.getZ() - t.prevZ);
        double flight = eye.distanceTo(pos) / speed;
        Vec3d aim = pos.add(vel.multiply(flight));

        Vec3d d = aim.subtract(eye);
        double horiz = Math.hypot(d.x, d.z);
        double angle = solveAngle(speed, horiz, d.y);

        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0);
        float pitch = (float) -angle;

        if (lockTicks < c.aimLockDelay) {
            // fase geter: bidikan bergoyang di sekitar target sebelum terkunci
            yaw += (RNG.nextFloat() - 0.5f) * 2f * (float) JITTER;
            pitch += (RNG.nextFloat() - 0.5f) * 2f * (float) JITTER;
            if (lockTicks == 1) p.sendMessage(Text.literal("Locking..."), true);
        } else if (lockTicks == Math.max(1, c.aimLockDelay)) {
            p.sendMessage(Text.literal("LOCKED"), true);
        }
        p.setYaw(yaw);
        p.setPitch(pitch);
    }

    static boolean stillValid(ClientPlayerEntity p, LivingEntity t, Config c) {
        return Targets.valid(p, t, c.aimPlayer, c.aimMob)
                && p.squaredDistanceTo(t) <= RANGE * RANGE && p.canSee(t);
    }

    static LivingEntity pick(MinecraftClient mc, ClientPlayerEntity p, Config c) {
        Vec3d eye = p.getEyePos();
        Vec3d look = p.getRotationVec(1f);
        LivingEntity best = null;
        double bestAngle = CONE / 2.0;
        for (LivingEntity e : mc.world.getEntitiesByClass(LivingEntity.class,
                p.getBoundingBox().expand(RANGE), x -> Targets.valid(p, x, c.aimPlayer, c.aimMob))) {
            Vec3d to = e.getPos().add(0, e.getHeight() * 0.5, 0).subtract(eye);
            double dist = to.length();
            if (dist > RANGE || dist < 0.1) continue;
            double dot = Math.max(-1.0, Math.min(1.0, look.dotProduct(to.normalize())));
            double ang = Math.toDegrees(Math.acos(dot));
            if (ang < bestAngle && p.canSee(e)) {
                bestAngle = ang;
                best = e;
            }
        }
        return best;
    }

    // Cari sudut tembak (derajat, positif = ke atas) dengan simulasi gravitasi + drag panah
    static double solveAngle(double v, double x, double dy) {
        double lo = -60, hi = 45;
        for (int i = 0; i < 16; i++) {
            double mid = (lo + hi) / 2;
            if (heightAt(v, mid, x) < dy) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2;
    }

    static double heightAt(double v, double deg, double x) {
        double r = Math.toRadians(deg);
        double vx = v * Math.cos(r), vy = v * Math.sin(r);
        double px = 0, py = 0;
        for (int i = 0; i < 300; i++) {
            double nx = px + vx, ny = py + vy;
            if (nx >= x) {
                double span = nx - px;
                return span == 0 ? py : py + (ny - py) * ((x - px) / span);
            }
            px = nx;
            py = ny;
            vx *= 0.99;
            vy *= 0.99;
            vy -= 0.05;
        }
        return -1000;
    }
}

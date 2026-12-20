package com.bayy.mod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

public class AuraModule {
    static final double RANGE = 5.0;
    static int sinceHit = 999;
    static int pending = 0;

    public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
        if (sinceHit < 1000) sinceHit++;
        Config c = Config.get();
        // mati, tidak ada kategori target, atau Auto Mining sedang menahan klik kiri
        if (!c.auraEnabled || (!c.auraPlayer && !c.auraMob) || ToolModule.heldL) {
            pending = 0;
            return;
        }
        // Klik kiri biasa (atau ditahan) dengan item apa saja, termasuk tangan kosong.
        // Kalau crosshair sudah kena target, serangan vanilla yang jalan.
        if (mc.options.attackKey.isPressed() && !(mc.crosshairTarget instanceof EntityHitResult)) {
            pending = 30; // klik disimpan 1,5 detik, dilepas saat cooldown senjata penuh
        }
        if (pending <= 0) return;
        pending--;
        if (p.isUsingItem()) return;
        if (sinceHit < c.auraDelay) return;
        if (p.getAttackCooldownProgress(0.5f) < 0.9f) return; // damage penuh untuk senjata apa pun

        LivingEntity t = nearest(mc, p, c);
        if (t == null) return;
        mc.interactionManager.attackEntity(p, t);
        p.swingHand(Hand.MAIN_HAND);
        sinceHit = 0;
        pending = 0;
    }

    static LivingEntity nearest(MinecraftClient mc, ClientPlayerEntity p, Config c) {
        LivingEntity best = null;
        double bestSq = RANGE * RANGE;
        for (LivingEntity e : mc.world.getEntitiesByClass(LivingEntity.class,
                p.getBoundingBox().expand(RANGE), x -> Targets.valid(p, x, c.auraPlayer, c.auraMob))) {
            double sq = p.squaredDistanceTo(e);
            if (sq <= bestSq && p.canSee(e)) {
                bestSq = sq;
                best = e;
            }
        }
        return best;
    }
}

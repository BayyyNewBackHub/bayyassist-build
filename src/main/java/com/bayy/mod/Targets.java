package com.bayy.mod;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;

public class Targets {
    /** players = boleh menarget pemain lain, mobs = boleh menarget mob. */
    public static boolean valid(ClientPlayerEntity p, LivingEntity e, boolean players, boolean mobs) {
        if (e == p || !e.isAlive() || e.isSpectator()) return false;
        if (e instanceof ArmorStandEntity) return false;
        if (e instanceof PlayerEntity) return players;
        if (e instanceof TameableEntity te && te.isTamed() && te.isOwner(p)) return false;
        return mobs;
    }
}

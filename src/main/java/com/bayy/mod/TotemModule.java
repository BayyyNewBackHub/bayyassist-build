package com.bayy.mod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public class TotemModule {
    static int cooldown = 0;

    public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
        Config c = Config.get();
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!c.totemEnabled || !p.isAlive() || p.isCreative() || p.isSpectator()) return;
        if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;

        PlayerInventory inv = p.getInventory();
        int slot = -1;
        for (int i = 0; i < 36; i++) {
            if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return;

        // slot inventori 0-8 (hotbar) = slot layar 36-44, slot 9-35 sama dengan slot layar
        int screenSlot = slot < 9 ? 36 + slot : slot;
        // SWAP dengan tombol 40 = tukar ke tangan kiri (offhand)
        mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, screenSlot, 40, SlotActionType.SWAP, p);
        cooldown = Math.max(1, c.totemDelay);
    }
}

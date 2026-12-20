package com.bayy.mod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public class GappleModule {
    static boolean eating = false;
    static boolean started = false;
    static int prevSlot = -1;
    static int wait = 0;
    static int eatTicks = 0;

    /** Dipanggil di AWAL tick klien, sebelum input vanilla diproses, supaya tidak makan dua kali. */
    public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
        Config c = Config.get();
        if (eating) {
            run(mc, p, c);
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        // cek murah dulu: kalau mati/off/HP masih aman, langsung keluar
        if (!c.gappleEnabled || mc.currentScreen != null) return;
        if (!p.isAlive() || p.isUsingItem() || p.getHealth() > c.gappleHp) return;

        int slot = findSlot(p, c.gapplePreferEnchanted);
        if (slot < 0) return;
        prevSlot = p.getInventory().selectedSlot;
        p.getInventory().selectedSlot = slot;
        eating = true;
        started = false;
        wait = c.gappleDelay;
    }

    static void run(MinecraftClient mc, ClientPlayerEntity p, Config c) {
        if (!c.gappleEnabled || !p.isAlive() || mc.currentScreen != null) {
            finish(mc, p);
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (!started) {
            if (!isGapple(p.getMainHandStack())) {
                finish(mc, p);
                return;
            }
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            mc.options.useKey.setPressed(true); // tahan klik kanan sampai selesai makan
            started = true;
            eatTicks = 0;
            return;
        }
        eatTicks++;
        if (!p.isUsingItem() && eatTicks >= 2) { // selesai makan
            finish(mc, p);
            return;
        }
        if (eatTicks > 80) { // pengaman kalau macet
            mc.interactionManager.stopUsingItem(p);
            finish(mc, p);
            return;
        }
        mc.options.useKey.setPressed(true);
    }

    static void finish(MinecraftClient mc, ClientPlayerEntity p) {
        mc.options.useKey.setPressed(false);
        if (prevSlot >= 0 && prevSlot < 9) p.getInventory().selectedSlot = prevSlot;
        eating = false;
        started = false;
        prevSlot = -1;
        wait = 12; // jeda sebelum boleh makan lagi
    }

    static int findSlot(ClientPlayerEntity p, boolean preferEnchanted) {
        Item first = preferEnchanted ? Items.ENCHANTED_GOLDEN_APPLE : Items.GOLDEN_APPLE;
        Item second = preferEnchanted ? Items.GOLDEN_APPLE : Items.ENCHANTED_GOLDEN_APPLE;
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getStack(i).isOf(first)) return i;
        }
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getStack(i).isOf(second)) return i;
        }
        return -1;
    }

    static boolean isGapple(ItemStack s) {
        return s.isOf(Items.GOLDEN_APPLE) || s.isOf(Items.ENCHANTED_GOLDEN_APPLE);
    }
}

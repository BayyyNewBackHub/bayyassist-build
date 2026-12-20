package com.bayy.mod;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShovelItem;
import net.minecraft.item.SwordItem;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

public class ToolModule {
    static boolean switched = false; // sedang pindah slot oleh mod
    static boolean heldL = false;    // klik kiri sedang ditahan oleh mod
    static boolean heldR = false;    // klik kanan sedang ditahan oleh mod
    static int prevSlot = -1;
    static int waitCnt = 0;

    /** Dipanggil di AWAL tick klien, sebelum input vanilla, supaya alat sudah benar saat blok dipukul. */
    public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
        Config c = Config.get();

        // Auto Gapple sedang makan: jangan ganggu slot dan tombol pakai
        if (GappleModule.eating) {
            if (heldL) mc.options.attackKey.setPressed(false);
            heldL = false;
            heldR = false;
            switched = false;
            return;
        }
        boolean any = c.toolLeft || c.toolRight || c.autoMining || c.autoRight;
        if (!any || mc.currentScreen != null || !p.isAlive()) {
            if (heldL || heldR || switched) release(mc, p);
            return;
        }

        BlockState st = null;
        HitResult hr = mc.crosshairTarget;
        if (hr != null && hr.getType() == HitResult.Type.BLOCK) {
            st = mc.world.getBlockState(((BlockHitResult) hr).getBlockPos());
            if (st.isAir()) st = null;
        }
        boolean onBlock = st != null;
        boolean holdingSword = p.getMainHandStack().getItem() instanceof SwordItem;

        boolean leftActive = onBlock && (mc.options.attackKey.isPressed() || c.autoMining);
        boolean rightActive = onBlock && (mc.options.useKey.isPressed() || (c.autoRight && !c.autoMining));

        // ---- pilih alat ----
        int want = -1;
        if (c.toolLeft && leftActive && !(c.auraEnabled && holdingSword)) want = bestMining(p, st);
        if (want < 0 && c.toolRight && rightActive) want = rightToolSlot(p, st, c);

        int cur = p.getInventory().selectedSlot;
        if (want >= 0 && want != cur) {
            if (waitCnt < c.toolDelay) {
                waitCnt++;
            } else {
                if (!switched) {
                    prevSlot = cur;
                    switched = true;
                }
                p.getInventory().selectedSlot = want;
                waitCnt = 0;
            }
        } else {
            waitCnt = 0;
            if (want < 0 && switched) {
                if (prevSlot >= 0 && prevSlot < 9) p.getInventory().selectedSlot = prevSlot;
                switched = false;
            }
        }

        // ---- Auto Mining: tahan klik kiri ----
        if (c.autoMining && onBlock) {
            if (!mc.options.attackKey.isPressed()) {
                mc.options.attackKey.setPressed(true);
                heldL = true;
            }
        } else if (heldL) {
            mc.options.attackKey.setPressed(false);
            heldL = false;
        }

        // ---- Auto Klik Kanan: tahan klik kanan di kayu/tanah saat pegang kapak/sekop/hoe ----
        boolean holdRight = c.autoRight && !c.autoMining && onBlock && qualifiesRight(st)
                && isRightTool(p.getMainHandStack());
        if (holdRight) {
            if (!mc.options.useKey.isPressed()) {
                mc.options.useKey.setPressed(true);
                heldR = true;
            }
        } else if (heldR) {
            mc.options.useKey.setPressed(false);
            heldR = false;
        }
    }

    static void release(MinecraftClient mc, ClientPlayerEntity p) {
        if (heldL) mc.options.attackKey.setPressed(false);
        if (heldR) mc.options.useKey.setPressed(false);
        heldL = false;
        heldR = false;
        if (switched && prevSlot >= 0 && prevSlot < 9) p.getInventory().selectedSlot = prevSlot;
        switched = false;
        waitCnt = 0;
    }

    // ---------- pemilihan alat ----------
    static boolean nearlyBroken(ItemStack s) {
        return s.isDamageable() && s.getMaxDamage() - s.getDamage() <= 1;
    }

    /** Slot hotbar dengan kecepatan hancur tertinggi untuk blok ini (slot sekarang menang kalau seri). -1 = tidak ada alat yang membantu. */
    static int bestMining(ClientPlayerEntity p, BlockState st) {
        int cur = p.getInventory().selectedSlot;
        int best = -1;
        float bestSpeed = 1.0f;
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isEmpty() || nearlyBroken(s)) continue;
            float sp = s.getMiningSpeedMultiplier(st);
            if (sp > bestSpeed) {
                bestSpeed = sp;
                best = i;
            } else if (sp == bestSpeed && best >= 0 && i == cur) {
                best = i;
            }
        }
        return best;
    }

    static boolean isLog(BlockState st) {
        return st.isIn(BlockTags.LOGS);
    }

    static boolean isGrass(BlockState st) {
        return st.isOf(Blocks.GRASS_BLOCK);
    }

    static boolean isDirtLike(BlockState st) {
        return st.isOf(Blocks.GRASS_BLOCK) || st.isOf(Blocks.DIRT) || st.isOf(Blocks.COARSE_DIRT) || st.isOf(Blocks.DIRT_PATH);
    }

    static boolean qualifiesRight(BlockState st) {
        return isLog(st) || isDirtLike(st);
    }

    static boolean isRightTool(ItemStack s) {
        return s.getItem() instanceof AxeItem || s.getItem() instanceof HoeItem || s.getItem() instanceof ShovelItem;
    }

    /** kind: 0 = kapak, 1 = hoe, 2 = sekop */
    static boolean isKind(ItemStack s, int kind) {
        if (s.isEmpty() || nearlyBroken(s)) return false;
        if (kind == 0) return s.getItem() instanceof AxeItem;
        if (kind == 1) return s.getItem() instanceof HoeItem;
        return s.getItem() instanceof ShovelItem;
    }

    static int findTool(ClientPlayerEntity p, int kind) {
        int cur = p.getInventory().selectedSlot;
        if (isKind(p.getInventory().getStack(cur), kind)) return cur;
        for (int i = 0; i < 9; i++) {
            if (isKind(p.getInventory().getStack(i), kind)) return i;
        }
        return -1;
    }

    static int rightToolSlot(ClientPlayerEntity p, BlockState st, Config c) {
        if (isLog(st)) return findTool(p, 0);
        if (isDirtLike(st)) return findTool(p, (isGrass(st) && !c.toolGroundHoe) ? 2 : 1);
        return -1;
    }
}

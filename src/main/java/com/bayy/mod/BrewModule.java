package com.bayy.mod;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.BrewingStandScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PotionItem;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionUtil;
import net.minecraft.recipe.BrewingRecipeRegistry;
import net.minecraft.registry.Registries;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

public class BrewModule {
    public static final String[] NAMES = {"Poison", "Healing", "Harming", "Regeneration", "Swiftness", "Strength",
            "Fire Resistance", "Night Vision", "Invisibility", "Leaping", "Water Breathing", "Slow Falling",
            "Weakness", "Slowness", "Turtle Master"};
    public static final String[] IDS = {"poison", "healing", "harming", "regeneration", "swiftness", "strength",
            "fire_resistance", "night_vision", "invisibility", "leaping", "water_breathing", "slow_falling",
            "weakness", "slowness", "turtle_master"};

    static boolean prevEnabled = false;
    static boolean armed = false;
    static int armTicks = 0;
    static int wait = 0;
    static int stall = 0;
    static int collected = 0;

    // ---------- loop utama ----------
    public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
        Config c = Config.get();
        if (p == null || mc.world == null || mc.interactionManager == null) return;

        if (c.brewEnabled && !prevEnabled) { // baru dinyalakan
            armed = true;
            armTicks = 0;
            stall = 0;
            collected = 0;
            wait = 0;
        }
        prevEnabled = c.brewEnabled;
        if (!c.brewEnabled) {
            armed = false;
            return;
        }

        if (mc.currentScreen instanceof BrewingStandScreen) {
            armed = false;
            if (wait > 0) {
                wait--;
                return;
            }
            wait = Math.max(1, c.brewDelay);
            BrewingStandScreenHandler h = ((BrewingStandScreen) mc.currentScreen).getScreenHandler();
            if (work(mc, p, h, c)) {
                stall = 0;
            } else if (++stall > 60) {
                stop(mc, p, "Brewing macet, cek bahan dan brewing stand");
            }
            return;
        }
        if (armed && mc.currentScreen == null) {
            armTicks++;
            if (armTicks % 10 == 1) tryOpen(mc, p);
            if (armTicks > 100) stop(mc, p, "Brewing stand tidak ditemukan (dekati maksimal 4 blok)");
        }
    }

    static void stop(MinecraftClient mc, ClientPlayerEntity p, String msg) {
        Config.get().brewEnabled = false;
        prevEnabled = false;
        armed = false;
        if (mc.currentScreen instanceof BrewingStandScreen) p.closeHandledScreen();
        p.sendMessage(Text.literal(msg), true);
    }

    static void tryOpen(MinecraftClient mc, ClientPlayerEntity p) {
        BlockPos base = p.getBlockPos();
        BlockPos best = null;
        double bestSq = 4.5 * 4.5;
        Vec3d eye = p.getEyePos();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos bp = base.add(dx, dy, dz);
                    if (!mc.world.getBlockState(bp).isOf(Blocks.BREWING_STAND)) continue;
                    double sq = eye.squaredDistanceTo(Vec3d.ofCenter(bp));
                    if (sq <= bestSq) {
                        bestSq = sq;
                        best = bp;
                    }
                }
            }
        }
        if (best != null) {
            BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(best), Direction.UP, best, false);
            mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
        }
    }

    // ---------- kerja di dalam layar brewing stand ----------
    // slot: 0-2 botol, 3 bahan, 4 bahan bakar, 5-40 inventori pemain
    static boolean work(MinecraftClient mc, ClientPlayerEntity p, BrewingStandScreenHandler h, Config c) {
        if (h.getBrewTime() > 0) return true; // sedang memasak
        ItemStack target = targetStack(c);
        String tk = key(target);

        ItemStack state = null;
        boolean any = false, allDone = true, mixed = false;
        for (int i = 0; i < 3; i++) {
            ItemStack s = h.getSlot(i).getStack();
            if (s.isEmpty()) continue;
            any = true;
            if (!key(s).equals(tk)) allDone = false;
            if (state == null) state = s;
            else if (!key(state).equals(key(s))) mixed = true;
        }

        // 1) ambil hasil
        if (any && allDone) {
            for (int i = 0; i < 3; i++) {
                if (!h.getSlot(i).getStack().isEmpty()) {
                    click(mc, p, h, i);
                    collected++;
                }
            }
            return true;
        }

        List<ItemStack> ingr = ingredients(h);
        // 2) isi botol baru
        if (!any) return loadBottles(mc, p, h, target, ingr, c);
        if (mixed) {
            stop(mc, p, "Botol di brewing stand campur, kosongkan dulu");
            return true;
        }

        // 3) bahan untuk langkah berikutnya
        List<Item> path = plan(Collections.singletonList(state), target, ingr);
        if (path == null || path.isEmpty()) {
            stop(mc, p, "Bahan kurang untuk " + label(c));
            return true;
        }
        Item need = path.get(0);
        ItemStack cur = h.getSlot(3).getStack();
        if (!cur.isEmpty() && cur.getItem() != need) {
            click(mc, p, h, 3); // keluarkan bahan yang salah
            return true;
        }
        if (cur.isEmpty()) {
            int s = findSlot(h, need);
            if (s < 0) {
                stop(mc, p, "Bahan kurang untuk " + label(c));
                return true;
            }
            click(mc, p, h, s);
            return true;
        }
        // 4) bahan bakar
        if (h.getFuel() <= 0 && h.getSlot(4).getStack().isEmpty()) {
            int s = findSlot(h, Items.BLAZE_POWDER);
            if (s < 0) {
                stop(mc, p, "Blaze powder habis");
                return true;
            }
            click(mc, p, h, s);
            return true;
        }
        return false; // semua siap, menunggu brewing stand mulai
    }

    static boolean loadBottles(MinecraftClient mc, ClientPlayerEntity p, BrewingStandScreenHandler h,
                               ItemStack target, List<ItemStack> ingr, Config c) {
        String tk = key(target);
        Map<String, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 5; i <= 40; i++) {
            ItemStack s = h.getSlot(i).getStack();
            if (s.getItem() instanceof PotionItem && !key(s).equals(tk)) {
                groups.computeIfAbsent(key(s), k -> new ArrayList<>()).add(i);
            }
        }
        String bestKey = null;
        int bestLen = 99;
        for (Map.Entry<String, List<Integer>> e : groups.entrySet()) {
            ItemStack sample = h.getSlot(e.getValue().get(0)).getStack();
            List<Item> path = plan(Collections.singletonList(sample), target, ingr);
            if (path != null && path.size() < bestLen) {
                bestLen = path.size();
                bestKey = e.getKey();
            }
        }
        if (bestKey == null) {
            stop(mc, p, collected > 0 ? "Brewing selesai: " + collected + " botol " + label(c)
                    : "Botol atau bahan kurang untuk " + label(c));
            return true;
        }
        List<Integer> slots = groups.get(bestKey);
        for (int k = 0; k < Math.min(3, slots.size()); k++) click(mc, p, h, slots.get(k));
        return true;
    }

    // ---------- perencana resep (pakai resep bawaan game) ----------
    static class Node {
        final ItemStack stack;
        final Node parent;
        final Item ing;
        final int depth;

        Node(ItemStack stack, Node parent, Item ing, int depth) {
            this.stack = stack;
            this.parent = parent;
            this.ing = ing;
            this.depth = depth;
        }
    }

    /** Urutan bahan dari salah satu botol awal sampai jadi target, hanya memakai bahan yang ada. null = mustahil. */
    static List<Item> plan(List<ItemStack> starts, ItemStack target, List<ItemStack> ingr) {
        String tk = key(target);
        Map<String, Node> seen = new HashMap<>();
        ArrayDeque<Node> q = new ArrayDeque<>();
        for (ItemStack s : starts) {
            Node n = new Node(s.copy(), null, null, 0);
            if (seen.putIfAbsent(key(s), n) == null) q.add(n);
        }
        while (!q.isEmpty()) {
            Node n = q.poll();
            if (key(n.stack).equals(tk)) {
                LinkedList<Item> path = new LinkedList<>();
                for (Node x = n; x.parent != null; x = x.parent) path.addFirst(x.ing);
                return path;
            }
            if (n.depth >= 8) continue;
            for (ItemStack ing : ingr) {
                if (!BrewingRecipeRegistry.hasRecipe(n.stack, ing)) continue;
                ItemStack next = BrewingRecipeRegistry.craft(ing, n.stack);
                if (next.isEmpty()) continue;
                String k = key(next);
                if (seen.containsKey(k)) continue;
                Node nn = new Node(next, n, ing.getItem(), n.depth + 1);
                seen.put(k, nn);
                q.add(nn);
            }
        }
        return null;
    }

    // ---------- util ----------
    static String key(ItemStack s) {
        return Registries.ITEM.getId(s.getItem()) + "|" + Registries.POTION.getId(PotionUtil.getPotion(s));
    }

    static List<ItemStack> ingredients(BrewingStandScreenHandler h) {
        List<ItemStack> list = new ArrayList<>();
        List<Item> seen = new ArrayList<>();
        for (int i = 3; i <= 40; i++) {
            if (i == 4) continue;
            ItemStack s = h.getSlot(i).getStack();
            if (s.isEmpty() || seen.contains(s.getItem())) continue;
            if (BrewingRecipeRegistry.isValidIngredient(s)) {
                list.add(s);
                seen.add(s.getItem());
            }
        }
        return list;
    }

    static int findSlot(BrewingStandScreenHandler h, Item item) {
        for (int i = 5; i <= 40; i++) {
            if (h.getSlot(i).getStack().getItem() == item) return i;
        }
        return -1;
    }

    static void click(MinecraftClient mc, ClientPlayerEntity p, BrewingStandScreenHandler h, int slot) {
        mc.interactionManager.clickSlot(h.syncId, slot, 0, SlotActionType.QUICK_MOVE, p);
    }

    static Potion targetPotion(Config c) {
        String base = IDS[Math.max(0, Math.min(IDS.length - 1, c.brewPotion))];
        String prefix = c.brewLevel == 1 ? "long_" : c.brewLevel == 2 ? "strong_" : "";
        Identifier id = new Identifier(prefix + base);
        if (!Registries.POTION.containsId(id)) id = new Identifier(base);
        return Registries.POTION.get(id);
    }

    static ItemStack targetStack(Config c) {
        Item it = c.brewForm == 1 ? Items.SPLASH_POTION : c.brewForm == 2 ? Items.LINGERING_POTION : Items.POTION;
        return PotionUtil.setPotion(new ItemStack(it), targetPotion(c));
    }

    static String label(Config c) {
        String form = c.brewForm == 1 ? "Splash " : c.brewForm == 2 ? "Lingering " : "";
        String lvl = c.brewLevel == 1 ? " (panjang)" : c.brewLevel == 2 ? " (kuat)" : "";
        return form + NAMES[Math.max(0, Math.min(NAMES.length - 1, c.brewPotion))] + lvl;
    }
}

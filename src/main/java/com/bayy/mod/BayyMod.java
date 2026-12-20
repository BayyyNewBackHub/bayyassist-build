package com.bayy.mod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class BayyMod implements ClientModInitializer {
    public static KeyBinding menuKey;
    static KeyBinding auraKey;
    static KeyBinding aimKey;
    static KeyBinding totemKey;
    static KeyBinding gappleKey;
    static KeyBinding toolKey;
    static KeyBinding miningKey;
    static KeyBinding brewKey;

    private static KeyBinding reg(String name, int key) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding(name, InputUtil.Type.KEYSYM, key, "category.bayymod"));
    }

    private static void msg(ClientPlayerEntity p, String name, boolean on) {
        if (p != null) p.sendMessage(Text.literal(name + ": " + (on ? "ON" : "OFF")), true);
    }

    @Override
    public void onInitializeClient() {
        Config.load();
        // Default: menu = . (titik), AuraKill = X, Auto Aim = Z, Auto Totem = C, Auto Gapple = V, Auto Tool = B, Auto Mining = N, Auto Brewing = G. Semua bisa diganti di Controls.
        menuKey = reg("key.bayymod.menu", GLFW.GLFW_KEY_PERIOD);
        auraKey = reg("key.bayymod.aura", GLFW.GLFW_KEY_X);
        aimKey = reg("key.bayymod.aim", GLFW.GLFW_KEY_Z);
        totemKey = reg("key.bayymod.totem", GLFW.GLFW_KEY_C);
        gappleKey = reg("key.bayymod.gapple", GLFW.GLFW_KEY_V);
        toolKey = reg("key.bayymod.tool", GLFW.GLFW_KEY_B);
        miningKey = reg("key.bayymod.mining", GLFW.GLFW_KEY_N);
        brewKey = reg("key.bayymod.brew", GLFW.GLFW_KEY_G);

        // Auto Gapple jalan di awal tick (sebelum input vanilla) supaya tidak makan dobel
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (mc.player != null && mc.world != null && mc.interactionManager != null) {
                GappleModule.tick(mc, mc.player);
                ToolModule.tick(mc, mc.player);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ClientPlayerEntity p = mc.player;
            Config c = Config.get();

            while (menuKey.wasPressed()) {
                if (p != null && mc.currentScreen == null) mc.setScreen(new BayyScreen());
            }
            while (auraKey.wasPressed()) {
                c.auraEnabled = !c.auraEnabled;
                Config.save();
                msg(p, "AuraKill", c.auraEnabled);
            }
            while (aimKey.wasPressed()) {
                c.aimEnabled = !c.aimEnabled;
                Config.save();
                msg(p, "Auto Aim", c.aimEnabled);
            }
            while (totemKey.wasPressed()) {
                c.totemEnabled = !c.totemEnabled;
                Config.save();
                msg(p, "Auto Totem", c.totemEnabled);
            }

            while (gappleKey.wasPressed()) {
                c.gappleEnabled = !c.gappleEnabled;
                Config.save();
                msg(p, "Auto Gapple", c.gappleEnabled);
            }

            while (toolKey.wasPressed()) {
                boolean on = !(c.toolLeft || c.toolRight);
                c.toolLeft = on;
                c.toolRight = on;
                Config.save();
                msg(p, "Auto Tool", on);
            }
            while (miningKey.wasPressed()) {
                c.autoMining = !c.autoMining;
                Config.save();
                msg(p, "Auto Mining", c.autoMining);
            }

            while (brewKey.wasPressed()) {
                c.brewEnabled = !c.brewEnabled;
                msg(p, "Auto Brewing", c.brewEnabled);
            }
            BrewModule.tick(mc, p); // jalan juga saat layar brewing stand terbuka

            if (p == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null) return;
            AuraModule.tick(mc, p);
            AimModule.tick(mc, p);
            TotemModule.tick(mc, p);
        });
    }
}

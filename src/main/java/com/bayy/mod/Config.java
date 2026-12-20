package com.bayy.mod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    // AuraKill
    public boolean auraEnabled = false;
    public boolean auraPlayer = true;
    public boolean auraMob = true;
    public int auraDelay = 4;       // tick jeda minimum antar serangan (serangan juga menunggu cooldown senjata penuh)

    // Auto Aim bow
    public boolean aimEnabled = false;
    public boolean aimPlayer = true;
    public boolean aimMob = true;
    public int aimLockDelay = 30;   // tick bidikan geter sebelum lock (20 tick = 1 detik)

    // Auto Totem
    public boolean totemEnabled = false;
    public int totemDelay = 3;      // tick jeda sebelum totem dipasang (1 tick = 50 ms)

    // Auto Gapple
    public boolean gappleEnabled = false;
    public int gappleHp = 8;        // batas HP dalam poin (2 poin = 1 hati), 8 = 4 hati
    public int gappleDelay = 2;     // tick jeda sebelum mulai makan (1 tick = 50 ms)
    public boolean gapplePreferEnchanted = false;

    // Auto Tool + Auto Klik
    public boolean toolLeft = false;       // pindah ke alat tercepat saat klik kiri di blok
    public boolean toolRight = false;      // pindah ke kapak/hoe/sekop saat klik kanan
    public boolean toolGroundHoe = true;   // true = hoe, false = sekop untuk rumput saat klik kanan
    public int toolDelay = 0;              // tick jeda sebelum pindah alat
    public boolean autoMining = false;     // tahan klik kiri otomatis
    public boolean autoRight = false;      // tahan klik kanan otomatis (kayu/tanah, pegang kapak/sekop/hoe)

    // Auto Brewing
    public transient boolean brewEnabled = false; // tidak disimpan, selalu OFF saat game dibuka
    public int brewPotion = 0;      // indeks di BrewModule.IDS (0 = poison)
    public int brewLevel = 0;       // 0 biasa, 1 diperpanjang (redstone), 2 kuat (glowstone)
    public int brewForm = 0;        // 0 biasa, 1 splash (gunpowder), 2 lingering (dragon's breath)
    public int brewDelay = 4;       // tick jeda antar aksi isi bahan

    private static Config inst = new Config();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static Config get() {
        return inst;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("bayymod.json");
    }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) {
                try (Reader r = Files.newBufferedReader(p)) {
                    Config c = GSON.fromJson(r, Config.class);
                    if (c != null) inst = c;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        inst.clamp();
    }

    public static void save() {
        try {
            inst.clamp();
            Files.writeString(path(), GSON.toJson(inst));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void clamp() {
        auraDelay = Math.max(2, Math.min(40, auraDelay));
        aimLockDelay = Math.max(0, Math.min(100, aimLockDelay));
        totemDelay = Math.max(0, Math.min(20, totemDelay));
        gappleHp = Math.max(2, Math.min(19, gappleHp));
        gappleDelay = Math.max(0, Math.min(20, gappleDelay));
        toolDelay = Math.max(0, Math.min(10, toolDelay));
        brewPotion = Math.max(0, Math.min(BrewModule.IDS.length - 1, brewPotion));
        brewLevel = Math.max(0, Math.min(2, brewLevel));
        brewForm = Math.max(0, Math.min(2, brewForm));
        brewDelay = Math.max(1, Math.min(20, brewDelay));
    }
}

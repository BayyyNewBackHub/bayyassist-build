package com.bayy.mod;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class BayyScreen extends Screen {
    static int tab = 0;
    static final String[] TABS = {"AuraKill", "Auto Aim", "Auto Totem", "Auto Gapple", "Auto Tool", "Auto Klik", "Auto Brew"};

    interface WidgetFactory {
        ClickableWidget make(int x, int y, int w);
    }

    static class Row {
        final String desc;
        final WidgetFactory factory;
        List<OrderedText> lines;

        Row(String desc, WidgetFactory factory) {
            this.desc = desc;
            this.factory = factory;
        }
    }

    static class DescDraw {
        final int x, y;
        final List<OrderedText> lines;

        DescDraw(int x, int y, List<OrderedText> lines) {
            this.x = x;
            this.y = y;
            this.lines = lines;
        }
    }

    static class Slider extends SliderWidget {
        final String label;
        final double min, max;
        final Function<Double, String> fmt;
        final Consumer<Double> setter;

        Slider(int x, int y, int w, String label, double min, double max, double cur,
               Function<Double, String> fmt, Consumer<Double> setter) {
            super(x, y, w, 20, Text.empty(), (cur - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.fmt = fmt;
            this.setter = setter;
            updateMessage();
        }

        double val() {
            return Math.round(min + this.value * (max - min));
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(label + ": " + fmt.apply(val())));
        }

        @Override
        protected void applyValue() {
            setter.accept(val());
        }
    }

    private int px, py, pw, ph;
    private final List<DescDraw> descs = new ArrayList<>();

    public BayyScreen() {
        super(Text.literal("BayyMod"));
    }

    // ---------- pembuat baris ----------
    private static Text toggleText(String label, boolean on, String yes, String no) {
        return Text.literal(label + ": ").append(Text.literal(on ? yes : no).formatted(on ? Formatting.GREEN : Formatting.RED));
    }

    private static Row toggle(String label, String yes, String no, BooleanSupplier get, Consumer<Boolean> set, String desc) {
        return new Row(desc, (x, y, w) -> ButtonWidget.builder(toggleText(label, get.getAsBoolean(), yes, no), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(toggleText(label, get.getAsBoolean(), yes, no));
        }).dimensions(x, y, w, 20).build());
    }

    private static Row slider(String label, double min, double max, double cur,
                              Function<Double, String> fmt, Consumer<Double> set, String desc) {
        return new Row(desc, (x, y, w) -> new Slider(x, y, w, label, min, max, cur, fmt, set));
    }

    private static Row cycle(String label, String[] opts, IntSupplier get, IntConsumer set, String desc) {
        return new Row(desc, (x, y, w) -> ButtonWidget.builder(Text.literal(label + ": " + opts[get.getAsInt()]), b -> {
            set.accept((get.getAsInt() + 1) % opts.length);
            b.setMessage(Text.literal(label + ": " + opts[get.getAsInt()]));
        }).dimensions(x, y, w, 20).build());
    }

    private static String ticks(double v) {
        return (int) v + " tick (" + String.format("%.2f", v / 20.0) + " dtk)";
    }

    private List<Row> rowsFor(int t) {
        Config c = Config.get();
        List<Row> r = new ArrayList<>();
        if (t == 0) {
            r.add(toggle("AuraKill", "ON", "OFF", () -> c.auraEnabled, v -> c.auraEnabled = v,
                    "Klik kiri dengan item apa saja (pedang, kapak, alat, tangan kosong). Walau ayunan meleset, target terdekat (maks 5 blok) tetap kena. Tombol cepat: X."));
            r.add(toggle("Aura Player", "ON", "OFF", () -> c.auraPlayer, v -> c.auraPlayer = v,
                    "Aura ikut menyerang pemain lain yang ada dalam jangkauan."));
            r.add(toggle("Aura Mob", "ON", "OFF", () -> c.auraMob, v -> c.auraMob = v,
                    "Aura ikut menyerang mob (zombie, skeleton, dan lainnya) dalam jangkauan."));
            r.add(slider("Delay Serang", 2, 40, c.auraDelay, BayyScreen::ticks, v -> c.auraDelay = (int) Math.round(v),
                    "Jeda minimum antar serangan. Serangan juga menunggu cooldown senjata penuh supaya damage maksimal."));
        } else if (t == 1) {
            r.add(toggle("Auto Aim", "ON", "OFF", () -> c.aimEnabled, v -> c.aimEnabled = v,
                    "Saat menarik busur, bidikan mengunci target di depanmu dengan kompensasi jarak dan gerakan. Tombol cepat: Z."));
            r.add(toggle("Auto Player Aim", "YES", "NO", () -> c.aimPlayer, v -> c.aimPlayer = v,
                    "Busur boleh mengunci ke pemain lain."));
            r.add(toggle("Auto Mob Aim", "YES", "NO", () -> c.aimMob, v -> c.aimMob = v,
                    "Busur boleh mengunci ke mob."));
            r.add(slider("Delay Lock", 0, 100, c.aimLockDelay, BayyScreen::ticks, v -> c.aimLockDelay = (int) Math.round(v),
                    "Lama bidikan bergetar sebelum terkunci penuh. 0 = langsung kunci. Terlalu lama membuat target sempat bergerak."));
        } else if (t == 2) {
            r.add(toggle("Auto Totem", "ON", "OFF", () -> c.totemEnabled, v -> c.totemEnabled = v,
                    "Otomatis memasang Totem of Undying ke tangan kiri saat kosong atau setelah totem pecah. Tombol cepat: C."));
            r.add(slider("Delay Totem", 0, 20, c.totemDelay, v -> ((int) (v * 50)) + " ms", v -> c.totemDelay = (int) Math.round(v),
                    "Jeda sebelum totem dipasang. Terlalu kecil terasa tidak natural, terlalu besar berisiko telat."));
        } else if (t == 3) {
            r.add(toggle("Auto Gapple", "ON", "OFF", () -> c.gappleEnabled, v -> c.gappleEnabled = v,
                    "Otomatis makan golden apple saat HP turun sampai batas yang diatur, lalu kembali ke slot semula. Tombol cepat: V."));
            r.add(slider("HP Trigger", 2, 19, c.gappleHp, v -> (v / 2.0) + " hati", v -> c.gappleHp = (int) Math.round(v),
                    "Makan saat HP sama dengan atau di bawah nilai ini. Sekitar 4 hati cocok untuk keadaan sekarat."));
            r.add(slider("Delay Makan", 0, 20, c.gappleDelay, v -> ((int) (v * 50)) + " ms", v -> c.gappleDelay = (int) Math.round(v),
                    "Jeda sebelum mulai makan setelah HP rendah. Makin kecil makin cepat bereaksi."));
            r.add(toggle("Prioritas Enchanted", "YES", "NO", () -> c.gapplePreferEnchanted, v -> c.gapplePreferEnchanted = v,
                    "YES: pakai enchanted golden apple dulu. NO: pakai yang biasa dulu, enchanted jadi cadangan. Apel harus ada di hotbar."));
        } else if (t == 4) {
            r.add(toggle("Auto Tool Kiri", "ON", "OFF", () -> c.toolLeft, v -> c.toolLeft = v,
                    "Saat menahan klik kiri di blok, otomatis pindah ke alat tercepat (pickaxe, kapak, sekop, hoe), lalu balik ke slot semula. Tombol cepat: B."));
            r.add(toggle("Auto Tool Kanan", "ON", "OFF", () -> c.toolRight, v -> c.toolRight = v,
                    "Saat klik kanan: kapak untuk kayu (kupas kulit), alat tanah untuk tanah dan rumput."));
            r.add(toggle("Alat Tanah", "HOE", "SEKOP", () -> c.toolGroundHoe, v -> c.toolGroundHoe = v,
                    "Alat klik kanan di rumput: hoe untuk membajak, sekop untuk jalan setapak. Tanah biasa selalu pakai hoe."));
            r.add(slider("Delay Pindah", 0, 10, c.toolDelay, v -> ((int) (v * 50)) + " ms", v -> c.toolDelay = (int) Math.round(v),
                    "Jeda sebelum pindah alat. 0 = langsung pindah."));
        } else if (t == 5) {
            r.add(toggle("Auto Mining", "ON", "OFF", () -> c.autoMining, v -> c.autoMining = v,
                    "Menahan klik kiri otomatis selama crosshair mengarah ke blok, cocok untuk menambang atau menebang AFK. Tombol cepat: N."));
            r.add(toggle("Auto Klik Kanan", "ON", "OFF", () -> c.autoRight, v -> c.autoRight = v,
                    "Menahan klik kanan otomatis di kayu dan tanah saat memegang kapak, sekop, atau hoe. Tidak aktif bersamaan dengan Auto Mining."));
        } else {
            r.add(toggle("Auto Brewing", "ON", "OFF", () -> c.brewEnabled, v -> c.brewEnabled = v,
                    "Membuka brewing stand terdekat (maks 4 blok), lalu mengisi botol, bahan, dan blaze powder otomatis sampai bahan habis. Tombol cepat: G."));
            r.add(cycle("Potion", BrewModule.NAMES, () -> c.brewPotion, v -> c.brewPotion = v,
                    "Potion yang dibuat. Klik untuk ganti. Bahannya harus ada di inventory."));
            r.add(cycle("Tingkat", new String[]{"Biasa", "Diperpanjang (redstone)", "Kuat (glowstone)"}, () -> c.brewLevel, v -> c.brewLevel = v,
                    "Tidak semua potion punya versi panjang atau kuat. Kalau tidak ada, dipakai yang biasa."));
            r.add(cycle("Bentuk", new String[]{"Biasa", "Splash (gunpowder)", "Lingering (dragon's breath)"}, () -> c.brewForm, v -> c.brewForm = v,
                    "Splash dan lingering bisa dilempar. Perlu gunpowder atau dragon's breath."));
            r.add(slider("Delay Aksi", 1, 20, c.brewDelay, v -> ((int) (v * 50)) + " ms", v -> c.brewDelay = (int) Math.round(v),
                    "Jeda antar langkah isi bahan. Makin kecil makin cepat."));
        }
        return r;
    }

    // ---------- tata letak ----------
    @Override
    protected void init() {
        descs.clear();
        pw = Math.min(400, this.width - 16);
        int tabsW = 76;
        int cx = 0;
        int cw = pw - tabsW - 24;

        List<Row> rows = rowsFor(tab);
        int h = 30;
        for (Row r : rows) {
            r.lines = this.textRenderer.wrapLines(Text.literal(r.desc), cw);
            h += 20 + 3 + r.lines.size() * 10 + 7;
        }
        ph = Math.max(h + 6, 30 + TABS.length * 24 + 8);
        px = (this.width - pw) / 2;
        py = Math.max(4, (this.height - ph) / 2);
        cx = px + tabsW + 16;

        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            Text label = i == tab
                    ? Text.literal("> " + TABS[i]).formatted(Formatting.YELLOW)
                    : Text.literal(TABS[i]);
            this.addDrawableChild(ButtonWidget.builder(label, b -> {
                tab = idx;
                this.clearChildren();
                this.init();
            }).dimensions(px + 8, py + 30 + i * 24, tabsW, 20).build());
        }

        int y = py + 30;
        for (Row r : rows) {
            this.addDrawableChild(r.factory.make(cx, y, cw));
            descs.add(new DescDraw(cx, y + 23, r.lines));
            y += 20 + 3 + r.lines.size() * 10 + 7;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        this.renderBackground(ctx);
        ctx.fill(px, py, px + pw, py + ph, 0xE0101018);
        int gold = 0xFFFFC83C;
        ctx.fill(px, py, px + pw, py + 1, gold);
        ctx.fill(px, py + ph - 1, px + pw, py + ph, gold);
        ctx.fill(px, py, px + 1, py + ph, gold);
        ctx.fill(px + pw - 1, py, px + pw, py + ph, gold);

        ctx.drawTextWithShadow(this.textRenderer, Text.literal("BayyMod").formatted(Formatting.GOLD, Formatting.BOLD), px + 8, py + 8, 0xFFFFFF);
        int bx = px + 8 + this.textRenderer.getWidth("BayyMod") + 10;
        ctx.drawTextWithShadow(this.textRenderer, Text.literal("by BayyyNewBack").formatted(Formatting.GRAY), bx, py + 8, 0xFFFFFF);
        ctx.fill(px + 84, py + 28, px + 85, py + ph - 8, 0x55FFFFFF);

        for (DescDraw d : descs) {
            int yy = d.y;
            for (OrderedText line : d.lines) {
                ctx.drawText(this.textRenderer, line, d.x, yy, 0xFFAAAAAA, false);
                yy += 10;
            }
        }
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (BayyMod.menuKey != null && BayyMod.menuKey.matchesKey(keyCode, scanCode)) {
            this.close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        Config.save();
    }
}

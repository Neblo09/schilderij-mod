package nl.neblo09.schilderij;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * De wereld in het schilderij: een doek van 93 bij 93 met een gouden lijst eromheen.
 * Midden = weiland, noord = nog niet af, oost = sterrennacht, west = reuzenstilleven, zuid = portrettendoolhof.
 */
final class Doek {
    static final ResourceKey<Level> SLEUTEL = ResourceKey.create(Registries.DIMENSION, SchilderijMod.id("doek"));
    static final int R = 46, Y = 64, HOOG = 34;
    static int EXIT_NA = 20 * 60 * 5;

    private static final String[] GRIJS = {"white_concrete", "white_wool", "light_gray_wool", "light_gray_concrete", "gray_wool"};
    private static String[] gezicht;
    private static int gebeurtenis, monster, rust;
    static BlockPos uitgang;
    static Direction uitKijkt = Direction.NORTH;
    private static Geschilderde jager;
    private static final List<BlockPos> fakkels = new ArrayList<>();
    private static boolean gebouwd;
    static int vorige = -1;

    private interface Bezig { boolean tick(ServerLevel l, ServerPlayer p, int t); }
    private static final class Lus {
        final Bezig wat;
        int t;
        Lus(Bezig w) { wat = w; }
    }
    private static final List<Lus> lussen = new ArrayList<>();

    static void reset() {
        gebeurtenis = 0;
        monster = 0;
        rust = 0;
        uitgang = null;
        jager = null;
        lussen.clear();
        fakkels.clear();
        gebouwd = false;
        vorige = -1;
    }

    static ServerLevel wereld(MinecraftServer s) { return s.getLevel(SLEUTEL); }

    static void hervat(MinecraftServer s, int t) { bouw(s); }

    static void naarBinnen(MinecraftServer s, ServerPlayer p) {
        if (!gebouwd) bouw(s);
        gebeurtenis = 20 * 14;
        p.teleportTo(wereld(s), 0.5, Y + 1, 0.5, Set.of(), 180F, 0F, true);
        Hulpjes.effect(p, MobEffects.BLINDNESS, 50, 0);
        Hulpjes.effect(p, MobEffects.REGENERATION, 200, 3);
    }

    // ---------------- schilderen ----------------
    private static ServerLevel l;

    private static void zet(int x, int y, int z, String s) { l.setBlock(new BlockPos(x, y, z), Kavel.blok(l, s), Kavel.STIL); }
    private static double golf(double x, double z) { return Math.sin(x * 0.21 + Math.sin(z * 0.13) * 2) + Math.sin(z * 0.27 + Math.cos(x * 0.11) * 2); }

    private static String grond(int x, int z, Random r) {
        double g = golf(x, z) + r.nextDouble() * 0.5;
        if (z < -14 + golf(x, 3) * 2) { // noord: niet af
            if (z % 8 == 0 || x % 11 == 0 && r.nextInt(3) > 0) return "gray_concrete";
            return g > 1 ? "white_wool" : g < -1.2 ? "light_gray_concrete" : "white_concrete";
        }
        if (x > 15 + golf(z, 7) * 2 && z < 22) return g > 1 ? "blue_wool" : g > 0.1 ? "blue_concrete" : g > -1 ? "black_concrete" : "purple_concrete";
        if (x < -15 + golf(z, 1) * 2 && z < 22) return (Math.floorDiv(x, 4) + Math.floorDiv(z, 4)) % 2 == 0 ? "red_wool" : "white_wool";
        if (z > 18 + golf(x, 5)) return g > 0.8 ? "red_nether_bricks" : g > -0.6 ? "nether_wart_block" : "crimson_planks";
        if (Math.abs(x - Math.sin(z * 0.2) * 4) < 1.8) return r.nextBoolean() ? "yellow_terracotta" : "smooth_sandstone";
        return g > 1.1 ? "lime_wool" : g > 0.2 ? "green_wool" : g > -1 ? "green_concrete" : "moss_block";
    }

    private static String lucht(int kant, int u, int y, Random r) {
        double t = (y - Y) / (double) HOOG;
        switch (kant) {
            case 0 -> { // noord: potloodlijnen op wit doek
                double berg = 9 + 5 * Math.sin(u * 0.13) + 3 * Math.sin(u * 0.31 + 1);
                if (Math.abs(y - Y - berg) < 0.8) return "black_concrete";
                if (y - Y > berg && Math.abs(Math.hypot(u - 20, (y - Y - 25)) - 5) < 0.6) return "gray_concrete";
                if (y - Y < berg && (u + y) % 7 == 0) return "light_gray_concrete";
                return r.nextInt(6) == 0 ? "white_wool" : "white_concrete";
            }
            case 1 -> { // oost: nacht met draaikolken
                for (double[] c : new double[][] {{-20, 22, 9}, {8, 16, 7}, {27, 25, 6}}) {
                    double dx = u - c[0], dy = y - Y - c[1], d = Math.hypot(dx, dy);
                    if (d < 1.8) return "shroomlight";
                    if (d < c[2]) return Math.sin(d * 2.1 - Math.atan2(dy, dx)) > 0.15 ? "yellow_wool" : "light_blue_wool";
                }
                if (r.nextInt(70) == 0 && t > .3) return "sea_lantern";
                double g = Math.sin(u * 0.16 + y * 0.35) + Math.sin(u * 0.07 - y * 0.2);
                return g > 0.9 ? "light_blue_concrete" : g > 0 ? "blue_concrete" : g > -1 ? "blue_wool" : "black_concrete";
            }
            case 2 -> { // west: zwaar gordijn
                double g = Math.sin(u * 0.55 + Math.sin(y * 0.09) * 2);
                return g > 0.6 ? "brown_wool" : g > -0.4 ? "brown_concrete" : "black_concrete";
            }
            default -> { // zuid: donkerrood, hier komt het gezicht
                double g = Math.sin(u * 0.8 + Math.sin(y * 0.2));
                return g > 0.7 ? "red_nether_bricks" : g > -0.2 ? "black_concrete" : "nether_wart_block";
            }
        }
    }

    static void bouw(MinecraftServer s) {
        l = wereld(s);
        if (l == null) {
            LogUtils.getLogger().error("schilderij: de wereld in het schilderij bestaat niet");
            Proef.fout();
            return;
        }
        long begin = System.currentTimeMillis();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) l.getChunk(x, z);
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(-60, 0, -60, 60, 200, 60))) {
            if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
        }
        Random r = new Random(5);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                for (int y = Y + 1; y <= Y + HOOG; y++) if (!l.getBlockState(new BlockPos(x, y, z)).isAir()) zet(x, y, z, "air");
                zet(x, Y, z, grond(x, z, r));
                zet(x, Y - 1, z, "white_wool");
            }
        }
        for (int u = -R; u <= R; u++) {
            for (int y = Y; y <= Y + HOOG; y++) {
                boolean lijst = Math.abs(u) >= R - 1 || y <= Y + 1 || y >= Y + HOOG - 1;
                for (int k = 0; k < 4; k++) {
                    int x = k == 1 ? R : k == 2 ? -R : u, z = k == 0 ? -R : k == 3 ? R : u;
                    zet(x, y, z, lijst ? (u + y) % 5 == 0 ? "gold_block" : "yellow_terracotta" : lucht(k, u, y, r));
                }
            }
        }
        boom(-7, -6, 6, true, "green_wool", "lime_wool");
        boom(9, 7, 7, false, "green_wool", "green_concrete");
        boom(-10, 9, 5, true, "orange_wool", "red_wool");
        boom(8, -10, 5, false, "lime_wool", "green_wool");
        decorhuis(-1, -11);
        zon(false);
        stilleven();
        sterrennacht();
        schets(r);
        doolhof();
        for (int i = 0; i < 95; i++) {
            BlockPos b = new BlockPos(r.nextInt(2 * R - 5) - R + 3, Y + 1, r.nextInt(2 * R - 5) - R + 3);
            if (b.distManhattan(new BlockPos(0, Y + 1, 0)) < 5 || !l.getBlockState(b).isAir()) continue;
            zet(b.getX(), b.getY(), b.getZ(), "redstone_torch");
            fakkels.add(b);
        }
        gebouwd = true;
        LogUtils.getLogger().info("schilderij: schilderijwereld in {} ms", System.currentTimeMillis() - begin);
    }

    /** Bomen van één blok dik, als karton. */
    private static void boom(int x, int z, int h, boolean langsX, String a, String b) {
        for (int y = 1; y <= h; y++) zet(x, Y + y, z, "brown_wool");
        int rr = h / 2 + 1;
        for (int u = -rr; u <= rr; u++) for (int v = -rr; v <= rr; v++) {
            if (u * u + v * v > rr * rr + 1) continue;
            zet(x + (langsX ? u : 0), Y + h + 1 + v, z + (langsX ? 0 : u), u + v > 0 ? a : b);
        }
    }

    /** Alleen een voorkant, met stokken erachter. De deur gaat nergens heen. */
    private static void decorhuis(int x0, int z) {
        for (int u = -5; u <= 5; u++) {
            for (int y = 1; y <= 5; y++) {
                boolean deur = Math.abs(u) <= 0 && y <= 2, raam = Math.abs(Math.abs(u) - 3) <= 0 && (y == 2 || y == 3);
                zet(x0 + u, Y + y, z, deur ? "black_concrete" : raam ? "yellow_concrete" : Math.abs(u) == 5 ? "brown_concrete" : "smooth_sandstone");
            }
            for (int y = 6; y <= 11 - Math.abs(u); y++) zet(x0 + u, Y + y, z, "red_concrete");
        }
        for (int u : new int[] {-4, 4}) for (int y = 1; y <= 5; y++) zet(x0 + u, Y + y, z - 6 + y, "stripped_oak_log");
        Kavel.schrijfBord(l, new BlockPos(x0, Y + 1, z - 2), "oak_sign[rotation=8]", "achter|het schilderij|is niks");
    }

    private static void zon(boolean oog) {
        for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
            double d = Math.hypot(u, v);
            if (d > 5.3) continue;
            String b = oog ? d < 1.6 ? "black_concrete" : d < 2.9 ? "red_concrete" : Math.abs(v) > 3 - Math.abs(u) * 0.35 ? "black_concrete" : "white_concrete"
                    : d < 3 ? "shroomlight" : "orange_concrete";
            zet(-17 + u, Y + 21 + v, -20, b);
        }
    }

    private static void bol(int x, int y, int z, double r, String a, String b) {
        int n = (int) Math.ceil(r);
        for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) for (int k = -n; k <= n; k++) {
            double d = Math.sqrt(i * i + j * j + k * k);
            if (d <= r && d > r - 1.7) zet(x + i, Y + y + j, z + k, i + j > r * 0.5 ? b : a);
        }
    }

    private static void stilleven() {
        bol(-29, 6, -3, 5.4, "red_concrete", "pink_concrete");
        for (int y = 0; y < 4; y++) zet(-29 + y / 2, Y + 11 + y, -3, "brown_concrete");
        bol(-36, 5, 9, 4.4, "lime_concrete", "yellow_concrete");
        bol(-36, 10, 9, 2.6, "lime_concrete", "yellow_concrete");
        for (int i = 0; i < 6; i++) bol(-25 + (i % 3) * 3, 2 + (i / 3) * 3, 12 + (i % 2) * 2, 1.9, "purple_concrete", "magenta_concrete");
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 1; y <= 14; y++) if (Math.hypot(x, z) < 2.5) zet(-39 + x, Y + y, -10 + z, y > 10 && (x + z + y) % 3 == 0 ? "yellow_wool" : "white_concrete");
        zet(-39, Y + 15, -10, "black_wool");
        for (int y = 0; y < 4; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (Math.abs(x) + Math.abs(z) < 3 - y * 0.7) zet(-39 + x, Y + 16 + y, -10 + z, "shroomlight");
        // penseel dat erop is gevallen
        for (int i = 0; i < 22; i++) for (int k = 0; k < 2; k++) zet(-41 + i, Y + 1 + i / 5 + k, 18, i > 18 ? "red_wool" : i > 15 ? "iron_block" : "stripped_birch_wood");
    }

    private static void sterrennacht() {
        Random r = new Random(9);
        for (int i = 0; i < 16; i++) { // cipressen als zwarte vlammen
            int x = 20 + r.nextInt(22), z = -12 + r.nextInt(30), h = 7 + r.nextInt(9);
            for (int y = 1; y <= h; y++) {
                int w = (int) Math.round(1.6 * Math.sin(Math.PI * Math.min(1, (y + 1.0) / h)));
                for (int u = -w; u <= w; u++) zet(x + (int) Math.round(Math.sin(y * 0.5)), Y + y, z + u, (y + u) % 3 == 0 ? "green_concrete" : "black_concrete");
            }
        }
        for (int i = 0; i < 9; i++) zet(18 + r.nextInt(24), Y + 12 + r.nextInt(14), -12 + r.nextInt(30), "sea_lantern");
    }

    private static final String[] MENS = {".xxx.", "x...x", "x...x", ".xxx.", "..x..", "xxxxx", "..x..", "..x..", ".x.x.", "x...x"};

    private static void schets(Random r) {
        for (int[] c : new int[][] {{-30, -30}, {4, -36}, {26, -27}}) { // draadhuizen
            for (int u = 0; u <= 8; u++) for (int y = 1; y <= 6; y++) if (u == 0 || u == 8 || y == 6) for (int z : new int[] {0, 7}) zet(c[0] + u, Y + y, c[1] + z, "black_wool");
            for (int z = 0; z <= 7; z++) for (int u : new int[] {0, 8}) zet(c[0] + u, Y + 6, c[1] + z, "black_wool");
            for (int i = 0; i <= 4; i++) for (int z : new int[] {0, 7}) {
                zet(c[0] + i, Y + 6 + i, c[1] + z, "black_wool");
                zet(c[0] + 8 - i, Y + 6 + i, c[1] + z, "black_wool");
            }
        }
        for (int[] c : new int[][] {{-12, -26}, {-6, -33}, {15, -24}, {20, -38}, {-22, -40}}) mens(c[0], c[1]);
        Kavel.schrijfBord(l, new BlockPos(-3, Y + 1, -20), "birch_sign[rotation=0]", "NOG NIET AF|hij zoekt|nog mensen");
    }

    private static void mens(int x, int z) {
        for (int y = 0; y < MENS.length; y++) for (int u = 0; u < 5; u++) if (MENS[y].charAt(u) == 'x') zet(x + u, Y + MENS.length - y, z, "black_concrete");
    }

    /** Losse muren vol portretten. */
    private static void doolhof() {
        String[] s = {"staar_2x2_0", "ogen_1", "bram_2", "jij_1", "staar_4x3_0", "groep_1", "hand_1", "deur_2", "basis_2", "staar_3x3_0", "bos_1", "staar_4x4_0", "einde_1", "dichtbij_3", "staar_3x4_0", "leeg_2x2"};
        int n = 0;
        for (int rij = 0; rij < 3; rij++) {
            for (int i = 0; i < 5; i++) {
                int x = -38 + i * 17 + (rij % 2) * 6, z = 24 + rij * 7;
                for (int u = 0; u < 9; u++) for (int y = 1; y <= 6; y++) if (x + u < R - 1) zet(x + u, Y + y, z, y == 6 ? "gilded_blackstone" : (u + y) % 4 == 0 ? "dark_oak_planks" : "crimson_planks");
                Lijst.hang(l, new BlockPos(x + 4, Y + 3, z - 1), Direction.NORTH, s[n++ % s.length], "doek");
                Lijst.hang(l, new BlockPos(x + 4, Y + 3, z + 1), Direction.SOUTH, s[n++ % s.length], "doek");
            }
        }
    }

    private static void gezicht(int versie, int rij) {
        if (gezicht == null) {
            try (InputStream in = Doek.class.getResourceAsStream("/data/schilderij/gezicht.txt")) {
                gezicht = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n");
            } catch (IOException | NullPointerException e) {
                gezicht = new String[0];
            }
        }
        if (gezicht.length < 68) return;
        String s = gezicht[versie * 34 + rij];
        for (int u = 0; u < 44; u++) {
            String b = switch (s.charAt(u)) {
                case 'g' -> "gray_concrete";
                case 'd' -> "brown_terracotta";
                case 'r' -> "red_terracotta";
                case 'l' -> "light_gray_terracotta";
                case 'w' -> "white_terracotta";
                case 'b' -> "bone_block";
                case 'k' -> "calcite";
                default -> "black_concrete";
            };
            if (Y + HOOG - 2 - rij > Y + 1) zet(22 - u, Y + HOOG - 2 - rij, R, b);
        }
    }

    // ---------------- vijf minuten in het schilderij ----------------
    static void tick(MinecraftServer s, ServerPlayer p, int t) {
        l = wereld(s);
        if (l == null) {
            Verhaal.uitDoek(s, p);
            return;
        }
        if (p.level() != l) { // doodgegaan of weggehaald
            if (t > 40) Verhaal.uitDoek(s, p);
            return;
        }
        if (p.getY() < Y - 8) p.teleportTo(l, 0.5, Y + 1, 0.5, Set.of(), p.getYRot(), 0F, true);
        if (t % 360 == 5) l.playSound(null, p.blockPosition(), SchilderijMod.WERELD.get(), SoundSource.AMBIENT, 1F, 1F);
        if (t == 80) Hulpjes.zin(p, "welkom in het schilderij");
        if (t == 200) Hulpjes.zin(p, "de verf is nog nat");
        for (Lus b : new ArrayList<>(lussen)) if (b.wat.tick(l, p, b.t++)) lussen.remove(b);

        // de kleuren verdwijnen langzaam: iemand wist het schilderij uit
        if (t > 1000) for (int i = 0; i < 1 + t / 1500; i++) verbleek(l.getRandom());
        // het gezicht in het zuiden: eerst met de mond dicht, later gilt het
        if (t >= 2800 && t < 2800 + 34 * 4 && t % 4 == 0) gezicht(0, (t - 2800) / 4);
        if (t == 2800) Hulpjes.klank(l, new Vec3(0, Y + 18, R), SchilderijMod.GEKRAS.get(), 5F, 0.5F);
        if (t == 2990) Hulpjes.zin(p, "iemand heeft het zuiden overgeschilderd");
        if (t >= 4700 && t < 4734) gezicht(1, t - 4700);
        if (t == 4734) Hulpjes.klank(l, new Vec3(0, Y + 18, R), SchilderijMod.GIL.get(), 6F, 0.5F);

        if (--gebeurtenis <= 0) {
            gebeurtenis = 20 * (t < 2400 ? 13 : t < 4500 ? 10 : 7) + l.getRandom().nextInt(120);
            for (int i = 0; i < 8; i++) if (doe(NAMEN[l.getRandom().nextInt(NAMEN.length)], l, p)) break;
        }
        if (t >= EXIT_NA && uitgang == null) maakUitgang(p);
        if (uitgang != null) bijUitgang(s, p, t);
    }

    static final String[] NAMEN = {"verte", "rennen", "fakkels", "druipen", "oog", "kwast", "fluister", "vlek", "achter", "portretten", "mensen"};

    private static void verbleek(RandomSource r) {
        int x = r.nextInt(2 * R - 1) - R + 1, z = r.nextInt(2 * R - 1) - R + 1;
        for (int y = Y + 14; y >= Y; y--) {
            BlockPos b = new BlockPos(x, y, z);
            BlockState s = l.getBlockState(b);
            if (s.isAir() || !s.isCollisionShapeFullBlock(l, b)) continue;
            if (uitgang != null && b.distSqr(uitgang) < 60) return;
            l.setBlock(b, Kavel.blok(l, GRIJS[r.nextInt(GRIJS.length)]), Block.UPDATE_CLIENTS);
            return;
        }
    }

    static boolean doe(String naam, ServerLevel w, ServerPlayer p) {
        l = w;
        RandomSource r = l.getRandom();
        vorige = java.util.Arrays.asList(NAMEN).indexOf(naam);
        switch (naam) {
            case "verte" -> {
                for (int i = 0; i < 16; i++) {
                    BlockPos b = Hulpjes.rond(p, r.nextInt(130) - 65, 16 + r.nextInt(18));
                    if (b == null || b.getY() != Y + 1 || Math.max(Math.abs(b.getX()), Math.abs(b.getZ())) > R - 3) continue;
                    if (!Hulpjes.vrijZicht(p, Vec3.atBottomCenterOf(b).add(0, 2.3, 0))) continue;
                    Geschilderde g = Geschilderde.maak(l, Vec3.atBottomCenterOf(b), Geschilderde.STIL);
                    if (g == null) return false;
                    g.schuw = true;
                    g.leeft = 20 * 25;
                    g.bijGezien = () -> Hulpjes.klank(l, p.position(), SchilderijMod.SLOK.get(), 1.4F, 0.7F);
                    return true;
                }
                return false;
            }
            case "rennen" -> { // rent van de ene naar de andere kant, net als in het schilderij
                Vec3 v = Vec3.directionFromRotation(0F, p.getYRot()), opzij = new Vec3(-v.z, 0, v.x).scale(r.nextBoolean() ? 1 : -1);
                Vec3 at = p.position().add(v.scale(13)).add(opzij.scale(-14));
                Geschilderde g = Geschilderde.maak(l, new Vec3(at.x, Y + 1, at.z), Geschilderde.RENT);
                if (g == null) return false;
                g.koers = opzij.scale(0.42);
                g.leeft = 67;
                Hulpjes.klank(l, p.position().add(v.scale(6)), SchilderijMod.RENNEN.get(), 2F, 1F);
            }
            case "fakkels" -> { // alle redstone torches gaan uit, en dan weer aan
                Hulpjes.klank(l, p.position(), SoundEvents.REDSTONE_TORCH_BURNOUT, 2F, 0.5F);
                Hulpjes.effect(p, MobEffects.DARKNESS, 80, 0);
                for (BlockPos b : fakkels) if (l.getBlockState(b).is(Blocks.REDSTONE_TORCH)) l.setBlock(b, Kavel.blok(l, "redstone_torch[lit=false]"), Kavel.STIL);
                lussen.add(new Lus((w2, q, t) -> {
                    if (t < 70) return false;
                    for (BlockPos b : fakkels) if (l.getBlockState(b).is(Blocks.REDSTONE_TORCH)) l.setBlock(b, Kavel.blok(l, "redstone_torch"), Kavel.STIL);
                    Hulpjes.klank(l, q.position(), SchilderijMod.BONS.get(), 1.5F, 0.7F);
                    return true;
                }));
            }
            case "druipen" -> { // rode verf loopt uit de lucht
                BlockPos c = p.blockPosition().offset(r.nextInt(13) - 6, 0, r.nextInt(13) - 6);
                Hulpjes.klank(l, Vec3.atCenterOf(c), SoundEvents.HONEY_BLOCK_SLIDE, 2F, 0.5F);
                lussen.add(new Lus((w2, q, t) -> {
                    int x = c.getX() + (t / 22) % 3 - 1, z = c.getZ() + (t / 66) - 1, y = Y + 21 - t % 22;
                    BlockPos b = new BlockPos(x, y, z);
                    if (l.getBlockState(b).isAir() && b.distSqr(q.blockPosition()) > 3 && b.distSqr(q.blockPosition().above()) > 3) l.setBlock(b, Kavel.blok(l, "red_concrete"), 2);
                    if (t % 22 > 1 && l.getBlockState(b.above(2)).is(Blocks.RED_CONCRETE)) l.setBlock(b.above(2), Blocks.AIR.defaultBlockState(), 2);
                    l.sendParticles(new DustParticleOptions(0xA01414, 1.6F), x + 0.5, y, z + 0.5, 4, 0.3, 0.3, 0.3, 0);
                    if (y == Y + 1) l.setBlock(b.below(), Kavel.blok(l, "red_concrete"), 2);
                    return t > 130;
                }));
            }
            case "oog" -> { // de zon wordt een oog en kijkt
                zon(true);
                Hulpjes.klank(l, new Vec3(-17, Y + 21, -20), SchilderijMod.VIOOL.get(), 4F, 0.6F);
                lussen.add(new Lus((w2, q, t) -> {
                    if (t < 150) return false;
                    zon(false);
                    return true;
                }));
            }
            case "kwast" -> { // een onzichtbare kwast trekt een zwarte streep vlak langs je
                Vec3 v = Vec3.directionFromRotation(0F, p.getYRot()), o = new Vec3(-v.z, 0, v.x), begin = p.position().add(v.scale(3)).add(o.scale(-15));
                lussen.add(new Lus((w2, q, t) -> {
                    Vec3 at = begin.add(o.scale(t * 0.6)).add(v.scale(Math.sin(t * 0.2) * 1.5));
                    for (int a = 0; a < 3; a++) {
                        BlockPos b = BlockPos.containing(at.add(v.scale(a))).atY(Y);
                        if (Math.max(Math.abs(b.getX()), Math.abs(b.getZ())) < R) l.setBlock(b, Kavel.blok(l, "black_concrete"), 2);
                    }
                    if (t % 9 == 0) Hulpjes.klank(l, at, SoundEvents.BRUSH_GENERIC, 2F, 0.5F);
                    return t > 50;
                }));
            }
            case "fluister" -> {
                String[] z = {"ik ben jou nog niet vergeten te schilderen", "blijf stil zitten", "bram zit ook ergens in de verf", "je lijkt niet goed", "niemand kijkt ooit achter het doek"};
                Hulpjes.zin(p, z[r.nextInt(z.length)]);
                Hulpjes.klank(l, p.position(), SchilderijMod.FLUISTER.get(), 1.4F, 0.8F);
            }
            case "vlek" -> { // om je heen wordt alles uitgegumd
                BlockPos c = p.blockPosition();
                Hulpjes.klank(l, p.position(), SchilderijMod.GEKRAS.get(), 1.6F, 0.6F);
                lussen.add(new Lus((w2, q, t) -> {
                    double rr = t * 0.16;
                    for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
                        double d = Math.hypot(x, z);
                        BlockPos b = new BlockPos(c.getX() + x, Y, c.getZ() + z);
                        if (d <= rr && d > rr - 1 && Math.max(Math.abs(b.getX()), Math.abs(b.getZ())) < R) l.setBlock(b, Kavel.blok(l, "white_concrete"), 2);
                    }
                    return rr > 8;
                }));
            }
            case "achter" -> {
                BlockPos b = Hulpjes.rond(p, 180, 3);
                if (b == null) return false;
                Geschilderde g = Geschilderde.maak(l, Vec3.atBottomCenterOf(b), Geschilderde.KRUIPT_UIT);
                if (g == null) return false;
                g.schuw = true;
                g.kijkhoek = 0.7;
                g.leeft = 20 * 8;
                g.gezien = 4;
                g.bijGezien = () -> {
                    Hulpjes.klank(l, p.position(), SchilderijMod.GIL.get(), 1.3F, 1.1F);
                    Hulpjes.effect(p, MobEffects.DARKNESS, 60, 0);
                };
                Hulpjes.klank(l, Vec3.atCenterOf(b), SchilderijMod.ADEM.get(), 1.8F, 0.9F);
            }
            case "portretten" -> { // alle portretten in het doolhof worden hem
                List<Painting> g = Lijst.rond(l, p.position(), 30);
                if (g.isEmpty()) return false;
                g.forEach(x -> Lijst.verander(x, "staar_" + Lijst.maat(x) + "_" + r.nextInt(2)));
                Hulpjes.klank(l, p.position(), SchilderijMod.SCHEUR.get(), 1.4F, 0.7F);
            }
            case "mensen" -> { // de schetsmensen komen dichterbij
                BlockPos b = Hulpjes.rond(p, 150 + r.nextInt(60), 7);
                if (b == null || b.getY() != Y + 1 || Math.max(Math.abs(b.getX()), Math.abs(b.getZ())) > R - 8) return false;
                mens(b.getX() - 2, b.getZ());
                Hulpjes.klank(l, Vec3.atCenterOf(b), SchilderijMod.GEKRAS.get(), 1.4F, 1.2F);
            }
            default -> { return false; }
        }
        return true;
    }

    // ---------------- de uitgang ----------------
    private static void maakUitgang(ServerPlayer p) {
        int[][] kan = {{-32, -22}, {30, -20}, {33, 14}, {-30, 20}, {12, -34}, {-10, 18}};
        RandomSource r = l.getRandom();
        int[] k = kan[0];
        for (int i = 0; i < 30; i++) {
            k = kan[r.nextInt(kan.length)];
            if (Math.hypot(k[0] - p.getX(), k[1] - p.getZ()) > 28) break;
        }
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = 1; y <= 9; y++) zet(k[0] + x, Y + y, k[1] + z, "air");
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) zet(k[0] + x, Y, k[1] + z, Math.hypot(x, z) < 3.5 ? "white_concrete" : "light_gray_concrete");
        for (int u = -3; u <= 3; u++) for (int y = 1; y <= 8; y++) {
            boolean rand = Math.abs(u) == 3 || y == 1 || y == 8, licht = Math.abs(u) == 2 || y == 7;
            if (rand && !(y == 1 && Math.abs(u) < 2)) zet(k[0] + u, Y + y, k[1], "gold_block");
            else if (licht) zet(k[0] + u, Y + y, k[1], "sea_lantern");
        }
        uitgang = new BlockPos(k[0], Y + 1, k[1]);
        Hulpjes.klank(l, p.position(), SchilderijMod.UITGANG.get(), 1.5F, 1F);
        Hulpjes.zin(p, "ergens is een gouden lijst opengegaan");
        monster = 20 * 15;
    }

    private static void bijUitgang(MinecraftServer s, ServerPlayer p, int t) {
        Vec3 m = Vec3.atBottomCenterOf(uitgang);
        if (t % 2 == 0) l.sendParticles(ParticleTypes.END_ROD, m.x, m.y + 2.5, m.z, 5, 0.8, 1.6, 0.05, 0.005);
        if (t % 4 == 0) l.sendParticles(p, ParticleTypes.END_ROD, true, true, m.x, m.y + 18, m.z, 8, 0.15, 8, 0.15, 0);
        if (t % 150 == 0) Hulpjes.klank(l, m, SchilderijMod.UITGANG.get(), 4F, 1F);
        if (t % 1200 == 0) Hulpjes.zin(p, "volg het licht");
        Vec3 d = p.position().subtract(m);
        if (Math.abs(d.x) < 1.6 && Math.abs(d.z) < 0.9 && d.y > -1 && d.y < 5) {
            if (jager != null) jager.discard();
            jager = null;
            Hulpjes.klank(l, p.position(), SchilderijMod.SCHEUR.get(), 2F, 1.2F);
            Verhaal.uitDoek(s, p);
            return;
        }
        // en hij wil niet dat je gaat
        if (monster > 0) {
            monster--;
            return;
        }
        if (jager == null || jager.isRemoved()) {
            BlockPos b = Hulpjes.rond(p, 180, 22);
            if (b == null) b = Hulpjes.rond(p, 120, 14);
            if (b == null || (jager = Geschilderde.maak(l, Vec3.atBottomCenterOf(b), Geschilderde.RENT)) == null) return;
            jager.leeft = 20 * 60;
            Hulpjes.klank(l, jager.position(), SchilderijMod.GIL.get(), 2F, 0.9F);
        }
        Vec3 naar = p.position().subtract(jager.position()).multiply(1, 0, 1);
        jager.koers = naar.normalize().scale(0.2); // net iets langzamer dan rennen
        if (t % 28 == 0) Hulpjes.klank(l, jager.position(), SchilderijMod.RENNEN.get(), 1.6F, 0.9F);
        if (naar.length() < 1.3) { // gepakt: hij smijt je ergens anders in het doek
            jager.discard();
            jager = null;
            monster = 20 * 25;
            Hulpjes.klank(l, p.position(), SchilderijMod.GIL.get(), 1.6F, 1.1F);
            Hulpjes.effect(p, MobEffects.BLINDNESS, 60, 0);
            for (int i = 0; i < 30; i++) {
                BlockPos b = Hulpjes.plek(l, l.getRandom().nextInt(70) - 35, Y + 1, l.getRandom().nextInt(70) - 35);
                if (b == null || b.getY() != Y + 1 || b.distSqr(uitgang) < 500) continue;
                p.teleportTo(l, b.getX() + 0.5, b.getY(), b.getZ() + 0.5, Set.of(), l.getRandom().nextFloat() * 360F, 0F, true);
                break;
            }
            Hulpjes.zin(p, "jij blijft hier hangen");
        }
    }
}

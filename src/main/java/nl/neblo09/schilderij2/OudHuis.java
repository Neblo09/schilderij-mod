package nl.neblo09.schilderij2;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Een vredige wereld met zijn oude huis. Buiten is alles mooi, binnen hangen de muren vol. */
final class OudHuis {
    static final ResourceKey<Level> SLEUTEL = ResourceKey.create(Registries.DIMENSION, SchilderijMod.id("vredig"));
    /** maat en nummers van de tekstschilderijen */
    private static final String[][] TEKST = {
            {"4x4", "tekst_17"}, {"4x3", "tekst_3", "tekst_9"}, {"3x4", "tekst_19"}, {"3x3", "tekst_4", "tekst_14"}, {"4x2", "tekst_0", "tekst_8", "tekst_0"},
            {"2x2", "tekst_2", "tekst_5", "tekst_7", "tekst_15"}, {"2x1", "tekst_1", "tekst_6", "tekst_13", "kind_1", "tekst_1"}, {"1x2", "tekst_16"}, {"1x1", "tekst_10", "tekst_11", "tekst_18", "kind_0"}};

    static BlockPos begin = BlockPos.ZERO, graf = BlockPos.ZERO, deur = BlockPos.ZERO, zolder = BlockPos.ZERO;
    static Direction zolderKijkt = Direction.EAST;
    static int[] huis = {0, 0, 0, 0, 0, 0};
    private static int binnen, spook, rimpel;
    private static boolean opZolder;
    private static Geschilderde hij;

    static ServerLevel wereld(net.minecraft.server.MinecraftServer s) { return s.getLevel(SLEUTEL); }

    static void reset() {
        binnen = rimpel = 0;
        spook = 300;
        opZolder = false;
        hij = null;
    }

    static int binnen() { return binnen; }

    // ---------------- bouwen ----------------
    static void bouw(ServerLevel l) {
        reset();
        BlockPos c = Basis.zoekPlek(l);
        Kavel.GEZET.clear();
        Kavel.BEZET.clear();
        Kavel k = new Kavel(l, c.getX() - 8, c.getZ(), 17, 13, Rotation.NONE).vlak(6);
        huis = new int[] {k.x0 + 2, k.y0 + 1, k.z0 + 1, k.x0 + 14, k.y0 + 10, k.z0 + 11};
        // crème muren en een rood dak, net als op het schilderij
        k.vul(2, 0, 1, 14, 0, 11, "stone_bricks").vul(3, 0, 2, 13, 0, 10, "spruce_planks|spruce_planks|oak_planks").muren(2, 1, 1, 14, 4, 11, "calcite|white_terracotta|calcite|calcite");
        k.muren(2, 1, 1, 14, 1, 11, "cobblestone|mossy_cobblestone|stone_bricks").vul(2, 5, 1, 14, 5, 11, "spruce_planks").hoeken(2, 1, 1, 14, 5, 11, "stripped_oak_log");
        k.zadeldak(1, 15, 0, 12, 5, "mangrove", "calcite");
        k.deur(8, 1, 1, "oak_door", "south").vul(4, 2, 1, 5, 3, 1, "glass_pane").vul(11, 2, 1, 12, 3, 1, "glass_pane").b(8, 0, 0, "stone_brick_slab[type=top]");
        for (int x : new int[] {4, 5, 11, 12}) k.b(x, 1, 0, "potted_red_tulip|potted_white_tulip|potted_dandelion|potted_dead_bush");
        // tussenmuur met een opening
        k.vul(8, 1, 6, 8, 4, 10, "calcite|white_terracotta").vul(9, 1, 6, 13, 4, 6, "calcite|white_terracotta").vul(10, 1, 6, 11, 3, 6, "air");
        k.b(7, 1, 4, "crafting_table").b(5, 1, 4, "oak_fence").b(5, 2, 4, "oak_pressure_plate").b(4, 1, 4, "oak_stairs[facing=west]").b(3, 1, 9, "cobweb").b(13, 4, 2, "cobweb").b(3, 4, 2, "cobweb").b(7, 4, 10, "cobweb");
        k.b(5, 4, 5, "lantern[hanging=true]").b(11, 4, 4, "lantern[hanging=true]").b(11, 4, 8, "soul_lantern[hanging=true]");
        // haar bedje
        k.bed(13, 1, 9, "yellow", Direction.NORTH).b(12, 1, 7, "potted_dandelion").b(12, 1, 10, "yellow_carpet").b(11, 1, 10, "yellow_carpet");
        // ladder naar zolder
        for (int y = 1; y <= 5; y++) k.b(9, y, 10, "ladder[facing=north]");
        // zolder: zijn atelier
        k.b(12, 6, 6, "oak_fence").b(12, 7, 6, "oak_trapdoor[half=bottom]").b(13, 6, 4, "barrel[facing=up]").b(13, 6, 5, "barrel[facing=south]").b(12, 6, 3, "cauldron").b(11, 6, 3, "black_concrete_powder").b(6, 6, 3, "candle[candles=3,lit=true]").b(6, 6, 9, "candle[candles=2,lit=true]").b(3, 6, 4, "candle[candles=4,lit=true]").b(3, 6, 8, "candle[candles=4,lit=true]");
        k.b(12, 6, 9, "cobweb").b(10, 6, 2, "cobweb").b(6, 8, 6, "lantern[hanging=true]").vul(4, 6, 5, 7, 6, 7, "red_carpet|red_carpet|black_carpet");
        // tuin
        tuin(l, c);
        int los = Kavel.aansluiten(l);
        begin = new BlockPos(c.getX(), Kavel.grond(l, c.getX(), c.getZ() - 38) + 1, c.getZ() - 38);
        deur = k.pos(8, 1, 1);
        zolder = k.pos(3, 7, 6);
        if (Lijst.hang(l, zolder, zolderKijkt, "zolder_0", "zolder") == null) {
            LogUtils.getLogger().error("schilderij2: het schilderij op zolder past niet");
            Proef.fout();
        }
        Lijst.hang(l, k.pos(10, 2, 10), Direction.NORTH, "tekst_12", "tekst"); // OP ZOLDER, naast de ladder
        int n = behang(l, k);
        LogUtils.getLogger().info("schilderij2: oud huis op {}, {} schilderijen, {} blokken zonder steun", c.toShortString(), n, los);
    }

    /** Hangt alle binnenmuren vol: eerst grote doeken, daarna alles ertussen. */
    private static int behang(ServerLevel l, Kavel k) {
        Random r = new Random(66);
        List<Object[]> muren = new ArrayList<>(); // cellen per muur: positie + richting
        for (int y = 1; y <= 4; y++) {
            for (int x = 3; x <= 13; x++) {
                muren.add(new Object[] {k.pos(x, y, 2), Direction.SOUTH});
                muren.add(new Object[] {k.pos(x, y, 10), Direction.NORTH});
                if (x > 8) {
                    muren.add(new Object[] {k.pos(x, y, 5), Direction.NORTH});
                    muren.add(new Object[] {k.pos(x, y, 7), Direction.SOUTH});
                }
            }
            for (int z = 2; z <= 10; z++) {
                muren.add(new Object[] {k.pos(3, y, z), Direction.EAST});
                muren.add(new Object[] {k.pos(13, y, z), Direction.WEST});
                if (z >= 6) {
                    muren.add(new Object[] {k.pos(7, y, z), Direction.WEST});
                    muren.add(new Object[] {k.pos(9, y, z), Direction.EAST});
                }
            }
        }
        for (int z = 3; z <= 9; z++) muren.add(new Object[] {k.pos(13, 7, z), Direction.WEST});
        List<AABB> bezet = new ArrayList<>();
        for (Painting p : l.getEntitiesOfClass(Painting.class, new AABB(k.pos(0, 0, 0)).inflate(40))) bezet.add(p.getBoundingBox());
        int n = 0;
        int[] pogingen = {40, 70, 60, 120, 150, 300, 350, 250, 500};
        int[] hoogstens = {1, 3, 2, 4, 6, 99, 99, 99, 99};
        for (int m = 0; m < TEKST.length; m++) {
            int gehangen = 0;
            for (int i = 0; i < pogingen[m] && gehangen < hoogstens[m]; i++) {
                Object[] c = muren.get(r.nextInt(muren.size()));
                BlockPos at = (BlockPos) c[0];
                if (!l.getBlockState(at).isAir()) continue;
                Painting p = new Painting(l, at, (Direction) c[1], Lijst.soort(l, TEKST[m][1 + r.nextInt(TEKST[m].length - 1)]));
                AABB b = p.getBoundingBox().deflate(0.05);
                if (!p.survives() || bezet.stream().anyMatch(b::intersects)) continue;
                if (m < 8 && BlockPos.betweenClosedStream(b).anyMatch(q -> !l.getBlockState(q).getCollisionShape(l, q).isEmpty())) continue;
                p.addTag("s:tekst");
                l.addFreshEntity(p);
                bezet.add(p.getBoundingBox());
                gehangen++;
                n++;
            }
        }
        return n;
    }

    private static void op(ServerLevel l, int x, int z, String s) {
        BlockPos b = new BlockPos(x, Kavel.grond(l, x, z) + 1, z);
        if (l.getBlockState(b.below()).is(Blocks.GRASS_BLOCK) && l.getBlockState(b).canBeReplaced()) Kavel.zet(l, b, Kavel.blok(l, s));
    }

    private static void tuin(ServerLevel l, BlockPos c) {
        Random r = new Random(12);
        for (int z = -40; z < -1; z++) { // slingerpad naar de deur
            int x = c.getX() + (int) Math.round(Math.sin(z * 0.16) * 3 * Math.min(1, -z / 12.0));
            for (int a = -1; a <= 1; a++) {
                Kavel.kap(l, x + a, c.getZ() + z);
                BlockPos b = new BlockPos(x + a, Kavel.grond(l, x + a, c.getZ() + z), c.getZ() + z);
                if (l.getBlockState(b).is(Blocks.GRASS_BLOCK) && r.nextInt(7) > 0) Kavel.zet(l, b, Kavel.blok(l, r.nextInt(6) == 0 ? "coarse_dirt" : "dirt_path"));
            }
            if (z % 6 == 0) op(l, x + (z % 12 == 0 ? 3 : -3), c.getZ() + z, "poppy");
        }
        String[] bloem = {"poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet", "allium", "short_grass", "short_grass"};
        for (int i = 0; i < 260; i++) op(l, c.getX() + r.nextInt(61) - 30, c.getZ() + r.nextInt(66) - 42, bloem[r.nextInt(bloem.length)]);
        // graf zonder lichaam
        Kavel g = new Kavel(l, c.getX() + 13, c.getZ() - 6, 5, 5, Rotation.NONE).vlak(3);
        g.b(2, 1, 3, "mossy_cobblestone").b(2, 2, 3, "mossy_stone_brick_slab").bord(2, 1, 2, "oak_wall_sign[facing=north]", "voor haar|(leeg)").b(1, 1, 2, "dandelion").b(3, 1, 2, "dandelion").b(4, 1, 2, "lantern").b(2, 0, 1, "coarse_dirt").b(2, 0, 2, "coarse_dirt");
        graf = g.pos(2, 1, 0);
        // schommel aan de boom
        Kavel s = new Kavel(l, c.getX() - 22, c.getZ() - 9, 9, 7, Rotation.NONE).vlak(4);
        for (int y = 4; y <= 8; y++) for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) if (a * a + b * b + (y - 6) * (y - 6) * 2 < 13) s.b(2 + Math.max(-2, a), y, 3 + b, "oak_leaves[persistent=true]");
        s.vul(2, 1, 3, 2, 6, 3, "oak_log").vul(3, 4, 3, 7, 4, 3, "oak_log[axis=x]").vul(5, 2, 3, 5, 3, 3, "iron_chain[axis=y]").vul(7, 2, 3, 7, 3, 3, "iron_chain[axis=y]").b(5, 1, 3, "oak_slab[type=top]").b(6, 1, 3, "oak_slab[type=top]").b(7, 1, 3, "oak_slab[type=top]");
        // zijn ezel, nog steeds buiten
        Kavel e = new Kavel(l, c.getX() - 13, c.getZ() - 16, 5, 4, Rotation.NONE).vlak(3);
        e.vul(0, 1, 2, 4, 3, 2, "spruce_planks").b(1, 1, 1, "air");
        Verhaal.OPHANGEN.add(new String[] {"thuis", "gewoon", "north", e.pos(2, 2, 1).getX() + "", e.pos(2, 2, 1).getY() + "", e.pos(2, 2, 1).getZ() + ""});
        Kavel w = new Kavel(l, c.getX() + 12, c.getZ() - 18, 9, 7, Rotation.NONE).vlak(3);
        w.muren(0, 1, 0, 8, 1, 6, "oak_fence").b(4, 1, 0, "oak_fence_gate[facing=north]").b(1, 1, 1, "hay_block").dier(4, 1, 3, EntityType.SHEEP, 3);
        Kavel v = new Kavel(l, c.getX() - 4, c.getZ() - 20, 1, 1, Rotation.NONE);
        v.y0 = Kavel.grond(l, v.x0, v.z0);
        v.dier(0, 1, 0, EntityType.RABBIT, 3).dier(0, 1, 0, EntityType.CHICKEN, 2).dier(0, 2, 0, EntityType.BEE, 3);
    }

    // ---------------- spelen ----------------
    static boolean in(Vec3 p) { return p.x > huis[0] + 1 && p.x < huis[3] && p.z > huis[2] + 1 && p.z < huis[5] && p.y > huis[1] - 1 && p.y < huis[4] + 2; }

    private static Painting portaal(ServerLevel l) { return Lijst.zoek(l, Vec3.atCenterOf(zolder), 4, "zolder"); }

    static void tick(ServerLevel l, ServerPlayer p, int t) {
        RandomSource r = p.getRandom();
        if (t == 2) Hulpjes.licht(l, huis[0], graf.getZ() - 8, graf.getX() + 10, huis[5]);
        if (t % 20 == 0) for (Monster m : l.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(90, 100, 90))) m.discard();
        boolean er = in(p.position());
        if (er) binnen++;
        if (binnen == 0) {
            if (t % 640 == 30) l.playSound(null, p.blockPosition(), SchilderijMod.VREDE.get(), SoundSource.RECORDS, 1F, 1F);
            return;
        }
        // vanaf hier is het niet meer vredig
        if (binnen == 60) {
            BlockState d = l.getBlockState(deur);
            if (d.getBlock() instanceof DoorBlock b) b.setOpen(null, l, d, deur, false);
            stop(p);
            Hulpjes.klank(l, Vec3.atCenterOf(deur), SoundEvents.WOODEN_DOOR_CLOSE, 1.6F, 0.6F);
            Hulpjes.klank(l, p.position(), SchilderijMod.FLUISTER.get(), 1F, 0.8F);
        }
        ServerLevel over = l.getServer().overworld();
        long dag = over.getDayTime() % 24000;
        if (dag < 18000) over.setDayTime(over.getDayTime() + (dag < 13000 ? 14 : 5)); // buiten wordt het snel donker
        if (er && --spook <= 0) {
            spook = 20 * (8 + r.nextInt(9));
            spoken(l, p, r);
        }
        // hij zit bij haar graf
        if (binnen > 500 && dag > 13000 && (hij == null || hij.isRemoved()) && !opZolder && t % 100 == 0 && p.position().distanceTo(Vec3.atCenterOf(graf)) > 9) {
            hij = Geschilderde.maak(l, Vec3.atBottomCenterOf(graf), Geschilderde.HUILT);
            if (hij != null) {
                hij.kijktNaarSpeler = false;
                hij.setYRot(0);
                hij.setYHeadRot(0);
                hij.setYBodyRot(0);
                hij.leeft = 20 * 900;
            }
        }
        if (hij != null && !hij.isRemoved()) {
            if (t % 124 == 0) Hulpjes.klank(l, hij.position().add(0, 1, 0), SchilderijMod.HUILEN.get(), 1.4F, 0.85F);
            if (p.distanceTo(hij) < 7) {
                Hulpjes.klank(l, hij.position(), SchilderijMod.SLOK.get(), 1.5F, 0.8F);
                hij.weg(l);
            }
        }
        // zolder
        Painting g = portaal(l);
        if (g == null) {
            if (t % 40 == 0) Lijst.hang(l, zolder, zolderKijkt, "zolder_0", "zolder");
            return;
        }
        if (t % 7 == 0) Lijst.verander(g, "zolder_" + rimpel++ % 3);
        double d = p.position().add(0, 1, 0).distanceTo(Lijst.midden(g));
        if (d < 14 && t % 150 == 0) Hulpjes.klank(l, Lijst.midden(g), SchilderijMod.UITGANG.get(), 1.4F, 0.9F);
        if (!opZolder && er && p.getY() > huis[1] + 4.5) {
            opZolder = true;
            if (hij != null) hij.discard();
            Hulpjes.klank(l, Lijst.midden(g), SchilderijMod.UITGANG.get(), 1.8F, 0.9F);
        }
        if (p.getBoundingBox().inflate(0.35).intersects(g.getBoundingBox())) Verhaal.naarCel(l.getServer(), p);
    }

    /** de muziek stopt meteen */
    private static void stop(ServerPlayer p) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(SchilderijMod.id("vrede"), SoundSource.RECORDS));
    }

    private static void spoken(ServerLevel l, ServerPlayer p, RandomSource r) {
        switch (r.nextInt(6)) {
            case 0 -> Hulpjes.klank(l, p.position().add(r.nextInt(7) - 3, 4, r.nextInt(7) - 3), SchilderijMod.RENNEN.get(), 1.2F, 0.7F); // boven je hoofd
            case 1 -> Hulpjes.klank(l, p.position().add(3, 1, -2), SchilderijMod.FLUISTER.get(), 1.2F, 0.8F);
            case 2 -> Hulpjes.klank(l, new Vec3(huis[0] + 10, huis[1] + 1, huis[2] + 8), SchilderijMod.DOOSJE.get(), 1F, 0.8F);
            case 3 -> { // alle lichten knipperen
                Hulpjes.effect(p, MobEffects.DARKNESS, 50, 0);
                Hulpjes.klank(l, p.position(), SchilderijMod.GEKRAS.get(), 1.4F, 0.7F);
            }
            default -> { // achter je rug staat er overal hetzelfde
                List<Painting> g = Lijst.rond(l, p.position(), 9);
                g.removeIf(x -> !Lijst.tag(x).equals("tekst") || Hulpjes.kijktNaar(p, Lijst.midden(x), 0.5) || Lijst.naam(x).equals("tekst_12"));
                for (Painting x : g) {
                    String naar = switch (Lijst.maat(x)) {
                        case "4x2" -> "tekst_0";
                        case "2x1" -> "tekst_1";
                        case "4x4" -> "tekst_17";
                        default -> null;
                    };
                    if (naar != null) Lijst.verander(x, naar);
                }
                Hulpjes.klank(l, p.position().add(0, 1, 0), SchilderijMod.BONS.get(), 1.3F, 1F);
            }
        }
    }
}

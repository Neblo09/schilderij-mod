package nl.neblo09.schilderij2;

import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Het schilderij waar Bram in vastzit: een wit doek dat nooit is afgemaakt. */
final class Cel {
    static final ResourceKey<Level> SLEUTEL = ResourceKey.create(Registries.DIMENSION, SchilderijMod.id("cel"));
    static final int Y = 64, R = 40;
    static final Vec3 BEGIN = new Vec3(0.5, Y + 1, -25.5);
    static final BlockPos KNOP = new BlockPos(0, Y + 2, -3);
    private static final String[] MENS = {".xxx.", "x...x", "x...x", ".xxx.", "..x..", "xxxxx", "..x..", "..x..", ".x.x.", "x...x"};
    private static int klik;
    private static Geschilderde hij;

    static ServerLevel wereld(net.minecraft.server.MinecraftServer s) { return s.getLevel(SLEUTEL); }
    static int klik() { return klik; }
    static Geschilderde hij() { return hij; }

    static void reset() {
        klik = 0;
        hij = null;
    }

    private static void zet(ServerLevel l, int x, int y, int z, String s) { l.setBlock(new BlockPos(x, Y + y, z), Kavel.blok(l, s), Kavel.STIL); }

    static void bouw(ServerLevel l) {
        reset();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) l.getChunk(x, z);
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(-60, 0, -60, 60, 200, 60)))
            if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
        Random r = new Random(3);
        for (int x = -R - 1; x <= R + 1; x++) for (int z = -R - 1; z <= R + 1; z++) {
            boolean rand = Math.abs(x) > R || Math.abs(z) > R;
            zet(l, x, 0, z, r.nextInt(9) == 0 ? "white_wool" : r.nextInt(30) == 0 ? "light_gray_concrete" : "white_concrete");
            if (rand) for (int y = 1; y <= 26; y++) zet(l, x, y, z, y > 24 ? "gold_block" : r.nextInt(9) == 0 ? "white_wool" : "white_concrete");
        }
        // half geschilderd decor achter hem: zijn eigen huis
        for (int u = -5; u <= 5; u++) {
            for (int y = 1; y <= 5; y++) {
                boolean af = u < 1 || y < 2;
                boolean lijn = Math.abs(u) == 5 || y == 5;
                zet(l, u, y, 14, af ? u == 0 && y <= 2 ? "dark_oak_planks" : u == -3 && (y == 2 || y == 3) ? "yellow_concrete" : Math.abs(u) == 5 ? "spruce_log" : "oak_planks" : lijn ? "gray_concrete" : "white_concrete");
            }
            for (int y = 6; y <= 11 - Math.abs(u); y++) zet(l, u, y, 14, u < 1 ? "mangrove_planks" : y == 11 - Math.abs(u) ? "gray_concrete" : "white_concrete");
        }
        for (int x = -9; x <= 2; x++) for (int z = 5; z <= 13; z++) if (r.nextInt(12) > Math.abs(x + 3) + z - 6) zet(l, x, 0, z, r.nextInt(3) == 0 ? "lime_wool" : "green_wool");
        // anderen die hier ooit zijn neergezet, alleen nog lijnen
        int[][] m = {{-16, -8}, {-22, 4}, {-12, 18}, {13, -12}, {19, 2}, {24, 14}, {9, 24}, {-28, -20}, {28, -22}, {-20, 28}};
        for (int[] c : m) for (int y = 0; y < MENS.length; y++) for (int u = 0; u < 5; u++) if (MENS[y].charAt(u) == 'x') zet(l, c[0] + u, MENS.length - y, c[1], r.nextInt(6) == 0 ? "gray_concrete" : "black_concrete");
        // lijst waar je door naar binnen kwam
        for (int u = -3; u <= 3; u++) for (int y = 1; y <= 7; y++) if (Math.abs(u) == 3 || y == 7) zet(l, u, y, -29, "gold_block"); else zet(l, u, y, -29, "black_concrete");
        // de knop
        zet(l, 0, 1, KNOP.getZ(), "chiseled_quartz_block");
        zet(l, 0, 2, KNOP.getZ(), "stone_button[face=floor,facing=north]");
        Kavel.schrijfBord(l, new BlockPos(0, Y + 1, KNOP.getZ() - 1), "oak_wall_sign[facing=north]", "LAAT VRIJ");
        Bram.maak(l, new Vec3(0.5, Y + 1, 0.5), 180F, true);
    }

    static void tick(ServerLevel l, ServerPlayer p, int t) {
        if (p.getY() < Y - 5) p.teleportTo(l, BEGIN.x, BEGIN.y, BEGIN.z, Set.of(), 0F, 0F, true);
        if (t % 360 == 40) l.playSound(null, p.blockPosition(), SchilderijMod.WERELD.get(), SoundSource.AMBIENT, 0.5F, 1.2F);
        double d = p.position().distanceTo(Vec3.atBottomCenterOf(KNOP));
        if (klik == 0) {
            BlockState s = l.getBlockState(KNOP);
            if (d < 13 && (hij == null || hij.isRemoved())) { // hij kijkt toe, van heel ver
                hij = Geschilderde.maak(l, new Vec3(11.5, Y + 1, 27.5), Geschilderde.STIL);
                if (hij != null) hij.leeft = 20 * 3600;
                Hulpjes.klank(l, new Vec3(3, Y + 2, 16), SchilderijMod.ADEM.get(), 1.8F, 0.8F);
            }
            if (!(s.getBlock() instanceof ButtonBlock)) zet(l, 0, 2, KNOP.getZ(), "stone_button[face=floor,facing=north]");
            else if (s.getValue(ButtonBlock.POWERED)) klik = 1;
            return;
        }
        klik++;
        Vec3 m = new Vec3(0.5, Y + 2, 0.5);
        if (klik == 3) Hulpjes.klank(l, m, SchilderijMod.SCHEUR.get(), 2F, 0.8F);
        if (klik == 14 && hij != null && !hij.isRemoved()) {
            hij.houding(Geschilderde.RENT);
            Hulpjes.klank(l, m, SchilderijMod.GIL.get(), 1.6F, 0.9F);
            Hulpjes.klank(l, m, SchilderijMod.RENNEN.get(), 2F, 1F);
        }
        if (hij != null && !hij.isRemoved() && klik >= 14) {
            Vec3 naar = p.position().subtract(hij.position()).multiply(1, 0, 1);
            hij.koers = naar.length() > 2.2 ? naar.normalize().scale(0.55) : Vec3.ZERO;
            if (naar.length() <= 2.4 && klik < 66) klik = 66; // net te laat
        }
        if (klik % 3 == 0) l.sendParticles(ParticleTypes.END_ROD, m.x, m.y, m.z, 14, 0.5, 1, 0.5, 0.08);
        if (klik == 30) Hulpjes.klank(l, p.position(), SchilderijMod.VRIJ.get(), 1.6F, 1F);
        if (klik == 68 && hij != null) { // hij stopt, en verdwijnt
            hij.koers = null;
            hij.houding(Geschilderde.STIL);
            Hulpjes.klank(l, hij.position(), SoundEvents.CANDLE_EXTINGUISH, 1.6F, 0.6F);
        }
        if (klik == 92) {
            if (hij != null && !hij.isRemoved()) hij.weg(l);
            Hulpjes.effect(p, MobEffects.BLINDNESS, 40, 0);
        }
        if (klik >= 104) Verhaal.naarThuis(l.getServer(), p);
    }
}

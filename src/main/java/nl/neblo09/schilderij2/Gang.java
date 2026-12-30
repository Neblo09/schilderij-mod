package nl.neblo09.schilderij2;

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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** De gang met zijn verleden: tien schilderijen aan één muur, en aan het eind zit hij zelf. */
final class Gang {
    static final ResourceKey<Level> SLEUTEL = ResourceKey.create(Registries.DIMENSION, SchilderijMod.id("gang"));
    static final int Y = 64, EERSTE = 9, STAP = 9, EIND = EERSTE + 9 * STAP + 17, HIJ = EIND - 5;
    static final Vec3 BEGIN = new Vec3(0.5, Y + 1, 0.5);
    private static final String[] BIJSCHRIFT = {
            "I|hij schilderde|alles wat hij|mooi vond", "II|iedereen wilde|een portret", "III|maar haar|schilderde hij|het liefst",
            "IV|toen vond hij|verf die|nooit droogt", "V|zij was|de eerste", "VI|ze zeiden:|het is|zijn schuld", "VII|hij ging haar|achterna",
            "VIII|hij heeft haar|nooit gevonden", "IX|hij wilde niet|alleen zijn", "X"};

    private static final boolean[] aan = new boolean[10], voorbij = new boolean[10];
    private static Geschilderde hij;
    private static int slot;

    static ServerLevel wereld(net.minecraft.server.MinecraftServer s) { return s.getLevel(SLEUTEL); }
    static int z(int i) { return EERSTE + i * STAP; }
    static int slot() { return slot; }

    static void reset() {
        java.util.Arrays.fill(aan, false);
        java.util.Arrays.fill(voorbij, false);
        hij = null;
        slot = 0;
    }

    static void bouw(ServerLevel l) {
        reset();
        for (int z = -2; z <= (EIND >> 4) + 1; z++) for (int x = -2; x <= 1; x++) l.getChunk(x, z);
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(-20, 0, -20, 20, 200, EIND + 20)))
            if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
        Random r = new Random(4);
        for (int z = -4; z <= EIND + 1; z++) {
            for (int x = -4; x <= 4; x++) {
                for (int y = -1; y <= 7; y++) {
                    boolean lucht = Math.abs(x) <= 2 && y >= 1 && y <= 5 && z >= -2 && z < EIND;
                    zet(l, x, y, z, lucht ? "air" : muur(x, y, z, r));
                }
            }
        }
        for (int z = -2; z < EIND - 7; z++) for (int x = -1; x <= 1; x++) if (r.nextInt(400) > z * 2) zet(l, x, 1, z, z > 60 && r.nextInt(5) == 0 ? "black_carpet" : "red_carpet");
        for (int i = 0; i < 10; i++) {
            zet(l, 2, 1, z(i), "dark_oak_wall_sign[facing=west]");
            Kavel.schrijfWit(l, new BlockPos(2, Y + 1, z(i)), BIJSCHRIFT[i]);
            Lijst.hang(l, new BlockPos(2, Y + 3, z(i)), Direction.WEST, "verhaal_" + (i + 1), "verhaal" + i);
        }
        zet(l, 0, 5, 0, "lantern[hanging=true]");
        zet(l, 0, 5, HIJ + 1, "soul_lantern[hanging=true]");
        zet(l, 0, 4, HIJ - 1, "light[level=13]");
    }

    private static void zet(ServerLevel l, int x, int y, int z, String s) { l.setBlock(new BlockPos(x, Y + y, z), Kavel.blok(l, s), Kavel.STIL); }

    /** Begint netjes en warm, en wordt per schilderij donkerder. */
    private static String muur(int x, int y, int z, Random r) {
        double t = Math.max(0, (z - 22) / 75.0) + (r.nextDouble() - 0.5) * 0.35;
        if (y <= 0) return t > 0.75 ? "blackstone" : "dark_oak_planks";
        if (y >= 6) return t > 0.7 ? "black_concrete" : "spruce_planks";
        if (Math.floorMod(z - EERSTE, STAP) == 4 && z < EIND - 8) return t > 0.6 ? "polished_blackstone" : "dark_oak_log";
        if (y == 1) return t > 0.7 ? "polished_blackstone_bricks" : "dark_oak_planks";
        return t < 0.2 ? r.nextInt(5) == 0 ? "calcite" : "white_terracotta" : t < 0.42 ? "light_gray_terracotta" : t < 0.65 ? "brown_terracotta" : t < 0.85 ? "gray_terracotta" : "black_terracotta";
    }

    static void tick(ServerLevel l, ServerPlayer p, int t) {
        double z = p.getZ();
        if (t == 2) Hulpjes.licht(l, -16, -16, 15, EIND + 4);
        if (t < 12) return;
        if (t % 360 == 5) l.playSound(null, p.blockPosition(), SchilderijMod.WERELD.get(), SoundSource.AMBIENT, 0.55F, 1F);
        if (p.getY() < Y - 5) p.teleportTo(l, BEGIN.x, BEGIN.y, BEGIN.z, Set.of(), 0F, 0F, true);
        for (int i = 0; i < 10; i++) {
            int zi = z(i);
            if (!aan[i] && z > zi - 8) { // het licht gaat pas aan als je er bijna bent
                aan[i] = true;
                zet(l, 1, 5, zi, i < 5 ? "lantern[hanging=true]" : "soul_lantern[hanging=true]");
                zet(l, 1, 4, zi, "light[level=" + (i < 5 ? 15 : 14) + "]");
                Hulpjes.klank(l, new Vec3(1.5, Y + 5, zi + 0.5), SoundEvents.LANTERN_PLACE, 1F, 0.7F);
                if (i == 4) Hulpjes.klank(l, new Vec3(1.5, Y + 3, zi), SchilderijMod.DOOSJE.get(), 1F, 0.9F);
                if (i == 6) Hulpjes.klank(l, new Vec3(1.5, Y + 3, zi), SchilderijMod.FLUISTER.get(), 1.2F, 0.8F);
                if (i == 8) Hulpjes.klank(l, new Vec3(1.5, Y + 3, zi), SchilderijMod.VIOOL.get(), 1F, 0.8F);
            }
            if (!voorbij[i] && z > zi + 14) { // en achter je wordt alles zwart
                voorbij[i] = true;
                zet(l, 1, 5, zi, "air");
                zet(l, 1, 4, zi, "air");
                Painting g = Lijst.zoek(l, new Vec3(2, Y + 3, zi), 4, "verhaal" + i);
                if (g != null) Lijst.verander(g, "zwart_4x3");
                Hulpjes.klank(l, new Vec3(1.5, Y + 3, zi), SoundEvents.CANDLE_EXTINGUISH, 1.6F, 0.6F);
            }
        }
        if (slot == 0) {
            if (z > HIJ - 45 && (hij == null || hij.isRemoved())) {
                hij = Geschilderde.maak(l, new Vec3(0.5, Y + 1, HIJ + 0.5), Geschilderde.HUILT);
                if (hij == null) return;
                hij.kijktNaarSpeler = false; // met zijn rug naar je toe
                hij.setYRot(0);
                hij.setYHeadRot(0);
                hij.setYBodyRot(0);
                hij.leeft = 20 * 3600;
            }
            if (hij != null && t % 118 == 0) Hulpjes.klank(l, hij.position().add(0, 1, 0), SchilderijMod.HUILEN.get(), 2.6F, 0.85F);
            if (hij != null && z > HIJ - 5.5) slot = 1;
            return;
        }
        // hij hoort je
        slot++;
        Hulpjes.effect(p, MobEffects.SLOWNESS, 10, 5);
        if (z > HIJ - 2.5) p.teleportTo(p.getX(), p.getY(), HIJ - 3);
        if (slot == 12) for (int i = 0; i < 10; i++) for (int y = 4; y <= 5; y++) zet(l, 1, y, z(i), "air");
        if (slot == 14) Hulpjes.klank(l, p.position(), SoundEvents.CANDLE_EXTINGUISH, 2F, 0.5F);
        if (hij == null || hij.isRemoved()) slot = Math.max(slot, 100);
        else if (slot == 55) {
            hij.houding(Geschilderde.STIL);
            hij.kijktNaarSpeler = true;
            Hulpjes.klank(l, hij.position(), SchilderijMod.ADEM.get(), 1.4F, 0.8F);
        } else if (slot == 100) {
            Hulpjes.klank(l, p.position(), SchilderijMod.SLOK.get(), 2F, 0.8F);
            Hulpjes.effect(p, MobEffects.BLINDNESS, 60, 0);
        }
        if (slot >= 122) {
            if (hij != null) hij.discard();
            Verhaal.naarHuis(l.getServer(), p);
        }
    }

    static Geschilderde hij() { return hij; }
}

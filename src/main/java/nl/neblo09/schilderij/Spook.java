package nl.neblo09.schilderij;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** Kleine enge momenten in de survivalwereld terwijl je zoekt en bouwt. */
final class Spook {
    static final String[] NAMEN = {"gekras", "verte", "deur", "dieren", "muur", "stappen", "gewoon", "fakkels", "bord", "raam"};
    private static final Deque<String> LAATST = new ArrayDeque<>();

    static void doe(ServerLevel l, ServerPlayer p) {
        for (int i = 0; i < 12; i++) {
            String n = NAMEN[p.getRandom().nextInt(NAMEN.length)];
            if (LAATST.contains(n) && i < 9 || !doe(n, l, p)) continue;
            LAATST.add(n);
            if (LAATST.size() > 4) LAATST.poll();
            return;
        }
    }

    static boolean doe(String naam, ServerLevel l, ServerPlayer p) {
        RandomSource r = p.getRandom();
        switch (naam) {
            case "gekras" -> {
                List<Painting> g = Lijst.rond(l, p.position(), 24);
                Hulpjes.klank(l, g.isEmpty() ? p.position().add(6, 1, 3) : Lijst.midden(g.get(r.nextInt(g.size()))), SchilderijMod.GEKRAS.get(), 1.8F, 0.8F);
            }
            case "verte" -> { // plat, tussen de bomen
                for (int i = 0; i < 14; i++) {
                    BlockPos b = Hulpjes.rond(p, r.nextInt(120) - 60, 22 + r.nextInt(14));
                    if (b == null || Hulpjes.dak(l, b) || !Hulpjes.vrijZicht(p, Vec3.atBottomCenterOf(b).add(0, 2.3, 0))) continue;
                    Geschilderde g = Geschilderde.maak(l, Vec3.atBottomCenterOf(b), Geschilderde.STIL);
                    if (g == null) return false;
                    g.schuw = true;
                    g.leeft = 20 * 30;
                    g.bijGezien = () -> Hulpjes.klank(l, p.position(), SchilderijMod.SLOK.get(), 1.2F, 0.7F);
                    return true;
                }
                return false;
            }
            case "deur" -> {
                for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-16, -4, -16), p.blockPosition().offset(16, 5, 16))) {
                    BlockState s = l.getBlockState(b);
                    if (!(s.getBlock() instanceof DoorBlock d) || s.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER || r.nextInt(2) == 0) continue;
                    d.setOpen(null, l, s, b.immutable(), !s.getValue(DoorBlock.OPEN));
                    return true;
                }
                return false;
            }
            case "dieren" -> { // alle dieren kijken dezelfde kant op: naar jou
                List<Animal> a = l.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(28));
                if (a.size() < 2) return false;
                a.forEach(x -> {
                    x.getNavigation().stop();
                    Hulpjes.draai(x, p);
                });
                Hulpjes.klank(l, p.position(), SchilderijMod.FLUISTER.get(), 1F, 0.6F);
            }
            case "muur" -> { // er hangt er ineens een bij
                for (int i = 0; i < 60; i++) {
                    BlockPos b = p.blockPosition().offset(r.nextInt(21) - 10, 1 + r.nextInt(2), r.nextInt(21) - 10);
                    Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(r);
                    if (!l.getBlockState(b).isAir() || !l.getBlockState(b.relative(d.getOpposite())).isCollisionShapeFullBlock(l, b.relative(d.getOpposite()))) continue;
                    if (Hulpjes.kijktNaar(p, Vec3.atCenterOf(b), 0.5)) continue;
                    if (Lijst.hang(l, b, d, r.nextBoolean() ? "staar_1x1_0" : "staar_1x2_0", "gewoon_erbij") == null) continue;
                    Hulpjes.klank(l, Vec3.atCenterOf(b), SchilderijMod.BONS.get(), 1.2F, 1.1F);
                    return true;
                }
                return false;
            }
            case "stappen" -> {
                BlockPos b = Hulpjes.rond(p, 180, 5);
                if (b == null) return false;
                Hulpjes.klank(l, Vec3.atCenterOf(b), SchilderijMod.RENNEN.get(), 1.6F, 0.9F);
            }
            case "gewoon" -> { // een normaal schilderij verandert achter je rug
                List<Painting> g = new ArrayList<>(Lijst.rond(l, p.position(), 20));
                g.removeIf(x -> !Lijst.tag(x).startsWith("gewoon") || Hulpjes.kijktNaar(p, Lijst.midden(x), 0.6));
                if (g.isEmpty()) return false;
                Painting x = g.get(r.nextInt(g.size()));
                Lijst.verander(x, (r.nextBoolean() ? "leeg_" + Lijst.maat(x) : "staar_" + Lijst.maat(x) + "_0"));
                Hulpjes.klank(l, Lijst.midden(x), SchilderijMod.SCHEUR.get(), 0.9F, 0.8F);
            }
            case "fakkels" -> {
                int n = 0;
                for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-12, -4, -12), p.blockPosition().offset(12, 5, 12))) {
                    BlockState s = l.getBlockState(b);
                    if (s.is(Blocks.TORCH)) l.setBlock(b, Blocks.REDSTONE_TORCH.defaultBlockState(), Kavel.STIL);
                    else if (s.is(Blocks.WALL_TORCH)) l.setBlock(b, Blocks.REDSTONE_WALL_TORCH.withPropertiesOf(s), Kavel.STIL);
                    else continue;
                    if (++n >= 6) break;
                }
                if (n == 0) return false;
                Hulpjes.klank(l, p.position(), SoundEvents.FIRE_EXTINGUISH, 0.8F, 0.5F);
            }
            case "bord" -> {
                BlockPos b = Hulpjes.rond(p, r.nextInt(80) - 40, 6);
                if (b == null || !l.getBlockState(b).canBeReplaced()) return false;
                float y = Hulpjes.hoek(Vec3.atBottomCenterOf(b), p.position());
                l.setBlockAndUpdate(b, Kavel.blok(l, "oak_sign[rotation=" + Math.floorMod(Math.round(y / 22.5F), 16) + "]"));
                String[] t = {"waar is bram", "hij is plat|maar niet dood", "niet naar|hem kijken", "bram hangt|in de opslag", "ze zijn|allemaal hier"};
                Kavel.schrijf(l, b, t[r.nextInt(t.length)]);
            }
            case "raam" -> { // heel even vlakbij, en weg
                BlockPos b = Hulpjes.rond(p, r.nextBoolean() ? 75 : -75, 7);
                if (b == null) return false;
                Geschilderde g = Geschilderde.maak(l, Vec3.atBottomCenterOf(b), Geschilderde.STIL);
                if (g == null) return false;
                g.schuw = true;
                g.kijkhoek = 0.85;
                g.leeft = 20 * 12;
                g.bijGezien = () -> {
                    Hulpjes.klank(l, p.position(), SchilderijMod.GIL.get(), 0.7F, 1.3F);
                    Hulpjes.effect(p, MobEffects.DARKNESS, 40, 0);
                };
                Hulpjes.klank(l, Vec3.atCenterOf(b), SchilderijMod.ADEM.get(), 1.5F, 0.9F);
            }
            default -> { return false; }
        }
        return true;
    }
}

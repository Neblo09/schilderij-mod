package nl.neblo09.schilderij2;

import com.mojang.logging.LogUtils;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

/** Automatische test: alleen met -Dschilderij.test=bouw|foto. Speelt het hele verhaal met een echte speler. */
final class Proef {
    static final String SOORT = System.getProperty("schilderij.test", "");
    static final boolean AAN = !SOORT.isEmpty();
    private record Stap(String naam, int max, BooleanSupplier klaar) {}
    private static final Deque<Stap> plan = new ArrayDeque<>();
    private static MinecraftServer s;
    private static ServerLevel l;
    private static ServerPlayer p;
    private static int t, fouten;

    static void fout() { fouten++; }
    static void einde() { if (AAN) log("ALLES KLAAR fouten=" + fouten); }
    private static void log(String x) { LogUtils.getLogger().info("PROEF {}", x); }

    static void init() {
        TickEvent.ServerTickEvent.Post.BUS.addListener(e -> {
            if (s == null) {
                s = e.server();
                l = s.overworld();
                if (SOORT.equals("bouw")) bouw();
                else foto();
            }
            Stap st = plan.peek();
            if (st == null) return;
            t++;
            boolean ok;
            try {
                ok = st.klaar.getAsBoolean();
            } catch (RuntimeException x) {
                LogUtils.getLogger().error("PROEF FOUT bij " + st.naam, x);
                fouten++;
                ok = true;
            }
            if (!ok && t < st.max) return;
            if (!st.naam.isEmpty()) log(st.naam + (ok ? "=ok" : "=MISLUKT") + " na " + t);
            if (!ok) fouten++;
            plan.poll();
            t = 0;
        });
    }

    private static void doe(Runnable r) { plan.add(new Stap("", 1, () -> { r.run(); return true; })); }
    private static void wacht(String n, int max, BooleanSupplier b) { plan.add(new Stap(n, max, b)); }
    private static void pauze(int n) { plan.add(new Stap("", n, () -> t >= n)); }
    private static void foto(String n) {
        doe(() -> LogUtils.getLogger().info("FOTO {}", n));
        pauze(38);
    }

    private static void ga(Vec3 at, Vec3 kijk) {
        Vec3 d = kijk.subtract(at.add(0, 1.62, 0));
        p.teleportTo(p.level(), at.x, at.y, at.z, Set.of(), Hulpjes.hoek(at, kijk), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())), true);
    }

    private static void kijk(Vec3 naar) { ga(p.position(), naar); }

    private static void ziet(double x, double y, double z, double kx, double ky, double kz) { ga(new Vec3(x, y, z), new Vec3(kx, ky, kz)); }

    /** past een speler overal langs deze route (y telt vanaf de vloer)? */
    private static void route(String naam, ServerLevel w, double... r) {
        for (int i = 0; i + 5 < r.length; i += 3) {
            Vec3 a = new Vec3(r[i], r[i + 1], r[i + 2]), b = new Vec3(r[i + 3], r[i + 4], r[i + 5]);
            for (double f = 0; f <= 1; f += 0.02) {
                Vec3 v = a.lerp(b, f);
                var vak = new net.minecraft.world.phys.AABB(v.x - 0.29, v.y + 0.07, v.z - 0.29, v.x + 0.29, v.y + 1.8, v.z + 0.29);
                for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(vak.minX, vak.minY, vak.minZ), BlockPos.containing(vak.maxX, vak.maxY, vak.maxZ))) {
                    if (w.getBlockState(q).getCollisionShape(w, q).toAabbs().stream().anyMatch(s -> s.move(q).intersects(vak))) {
                        log("ROUTE " + naam + " geblokkeerd door " + w.getBlockState(q) + " op " + q.toShortString());
                        fouten++;
                        return;
                    }
                }
            }
        }
        log("route " + naam + " vrij");
    }

    private static void vlieg(boolean aan) {
        p.getAbilities().flying = aan;
        p.onUpdateAbilities();
    }

    private static void bouw() {
        doe(() -> {
            log("fase " + Verhaal.fase + " spawn " + Verhaal.spawn + " huis " + OudHuis.begin);
            if (Verhaal.fase != Verhaal.GANG) fouten++;
            route("gang", Gang.wereld(s), 0.5, 65, 0.5, 0.5, 65, Gang.HIJ - 5);
            double x = OudHuis.deur.getX() + 0.5, y = OudHuis.deur.getY(), z = OudHuis.deur.getZ() + 0.5;
            route("huis naar zolder", OudHuis.wereld(s), x, y, z + 1.3, x + 2.5, y, z + 3, x + 2.5, y, z + 7, x + 1.1, y, z + 7, x + 1.1, y + 5, z + 7, x, y + 5, z + 7, x - 3, y + 5, z + 5, x - 4.6, y + 5, z + 5);
            route("bij Bram", Cel.wereld(s), 0.5, 65, -25.5, 0.5, 65, -5);
        });
        pauze(100);
        doe(() -> { einde(); s.halt(false); });
    }

    private static void foto() {
        wacht("speler", 20000, () -> !s.getPlayerList().getPlayers().isEmpty());
        doe(() -> {
            p = s.getPlayerList().getPlayers().get(0);
            p.setGameMode(GameType.CREATIVE);
        });
        wacht("begint in gang", 100, () -> p.level() == Gang.wereld(s));
        pauze(160);
        foto("01_begin");
        for (int i = 0; i < 10; i++) {
            final int n = i;
            doe(() -> ziet(-1.2, 65, Gang.z(n) + 0.5, 3, 67.2, Gang.z(n) + 0.5));
            pauze(8);
            foto("02_verhaal_" + (n + 1 < 10 ? "0" : "") + (n + 1));
        }
        doe(() -> ziet(0.5, 65, Gang.HIJ - 14, 0.5, 66, Gang.HIJ));
        doe(() -> { var g = Gang.wereld(s); for (int i = 8; i < 10; i++) log("licht " + g.getBlockState(new BlockPos(1, 69, Gang.z(i))) + " " + g.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, new BlockPos(1, 67, Gang.z(i)))); });
        foto("03_hij_huilt");
        doe(() -> ziet(0.5, 65, Gang.HIJ - 7, 0.5, 66, Gang.HIJ));
        foto("04_hij_dichtbij");
        doe(() -> ziet(0.5, 65, Gang.HIJ - 5, 0.5, 66.3, Gang.HIJ));
        wacht("hij hoort je", 200, () -> Gang.slot() > 66);
        doe(() -> LogUtils.getLogger().info("FOTO 05_hij_kijkt"));
        wacht("vredige wereld", 200, () -> Verhaal.fase == Verhaal.HUIS && p.level() == OudHuis.wereld(s));
        pauze(140);
        foto("10_vredig");
        doe(() -> { BlockPos d = OudHuis.deur; vlieg(true); ziet(d.getX() + 14, d.getY() + 9, d.getZ() - 20, d.getX(), d.getY() + 2, d.getZ()); });
        pauze(60);
        foto("11_huis");
        doe(() -> { BlockPos d = OudHuis.deur; vlieg(false); ziet(d.getX() + 0.5, d.getY(), d.getZ() - 8, d.getX() + 0.5, d.getY() + 2, d.getZ()); });
        foto("12_voordeur");
        doe(() -> { BlockPos d = OudHuis.deur; ziet(d.getX() + 0.5, d.getY(), d.getZ() + 2, d.getX() - 4, d.getY() + 1.6, d.getZ() + 9); });
        foto("13_binnen_links");
        doe(() -> { BlockPos d = OudHuis.deur; ziet(d.getX() - 1.5, d.getY(), d.getZ() + 7.5, d.getX() - 5, d.getY() + 1.8, d.getZ() + 4); });
        foto("14_binnen_muur");
        doe(() -> { BlockPos d = OudHuis.deur; ziet(d.getX() + 1.5, d.getY(), d.getZ() + 2.5, d.getX() + 6, d.getY() + 1.6, d.getZ() + 3.5); });
        foto("15_binnen_rechts");
        doe(() -> { BlockPos d = OudHuis.deur; ziet(d.getX() + 4.5, d.getY(), d.getZ() + 6.5, d.getX() + 1.5, d.getY() + 1.6, d.getZ() + 9.5); });
        foto("16_haar_kamer");
        doe(() -> { BlockPos d = OudHuis.deur; ziet(d.getX() + 4.5, d.getY(), d.getZ() + 7.5, d.getX() + 1, d.getY() + 2, d.getZ() + 7.5); });
        foto("16b_ladder");
        wacht("donker, hij bij het graf", 1500, () -> !OudHuis.wereld(s).getEntitiesOfClass(Geschilderde.class, p.getBoundingBox().inflate(40)).isEmpty());
        doe(() -> { BlockPos g = OudHuis.graf; vlieg(true); ziet(g.getX() - 1.5, g.getY() + 1, g.getZ() - 7.5, g.getX() + 0.5, g.getY() + 1, g.getZ()); });
        foto("17_graf");
        wacht("", 200, () -> true);
        doe(() -> { BlockPos z = OudHuis.zolder; vlieg(false); ziet(z.getX() + 7.5, z.getY() - 1, z.getZ() + 0.5, z.getX(), z.getY() + 0.9, z.getZ() + 0.5); });
        pauze(20);
        foto("18_zolder");
        doe(() -> { BlockPos z = OudHuis.zolder; ziet(z.getX() + 0.55, z.getY() - 1, z.getZ() + 0.5, z.getX() - 1, z.getY() + 0.5, z.getZ() + 0.5); });
        wacht("in het schilderij", 100, () -> Verhaal.fase == Verhaal.CEL && p.level() == Cel.wereld(s));
        pauze(90);
        foto("20_cel");
        doe(() -> ziet(1.8, 65, -8, 0.5, 66.3, 0));
        pauze(30);
        foto("21_bram_vast");
        doe(() -> ziet(1.2, 65, -5.4, 0.2, 66, -2));
        foto("22_knop");
        doe(() -> ziet(-1, 65, -6, 9, 67, 27));
        foto("22b_hij_kijkt_toe");
        doe(() -> { // net als een speler: op de knop drukken
            var k = Cel.wereld(s).getBlockState(Cel.KNOP);
            ((net.minecraft.world.level.block.ButtonBlock) k.getBlock()).press(k, Cel.wereld(s), Cel.KNOP, p);
            ziet(0.5, 65, -6, 4, 66.4, 20);
        });
        wacht("", 60, () -> Cel.klik() > 34);
        doe(() -> LogUtils.getLogger().info("FOTO 23_hij_rent"));
        wacht("weer thuis", 300, () -> Verhaal.fase == Verhaal.THUIS && p.level() == l);
        pauze(80);
        doe(() -> { var b = l.getEntitiesOfClass(Bram.class, p.getBoundingBox().inflate(20)); log("bram " + b.size()); if (b.size() != 1) fouten++; else kijk(b.get(0).getEyePosition()); });
        foto("30_thuis");
        doe(() -> {
            for (var g : l.getEntitiesOfClass(net.minecraft.world.entity.decoration.painting.Painting.class, p.getBoundingBox().inflate(60))) {
                if (Lijst.tag(g).equals("samen")) ga(Lijst.midden(g).add(Vec3.atLowerCornerOf(g.getDirection().getUnitVec3i()).scale(5)).add(0.8, -2, 0), Lijst.midden(g));
            }
        });
        foto("31_normaal");
        wacht("klaar", 300, () -> Verhaal.fase == Verhaal.KLAAR);
    }
}

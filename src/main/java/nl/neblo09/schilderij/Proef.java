package nl.neblo09.schilderij;

import com.mojang.logging.LogUtils;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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

    private static void voor(String plek, double afstand) {
        Verhaal.Plek k = Verhaal.PLEKKEN.get(plek);
        Vec3 at = Vec3.atBottomCenterOf(k.pos().relative(k.kijkt(), (int) afstand)).add(0, -2, 0);
        BlockPos b = Hulpjes.plek(p.level(), at.x, at.y, at.z);
        ga(b == null ? at : Vec3.atBottomCenterOf(b), k.midden());
    }

    private static void bijThuis() {
        Verhaal.Plek k = Verhaal.PLEKKEN.get("thuis");
        ga(Vec3.atBottomCenterOf(k.pos().relative(k.kijkt(), 4)).add(0.6, -1.4, 0), k.midden());
    }

    private static void bouw() {
        doe(() -> {
            log("fase " + Verhaal.fase + " spawn " + Verhaal.spawn + " gebouwen " + Verhaal.GEBOUWEN.size() + " plekken " + Verhaal.PLEKKEN.size());
            int n = 0;
            for (var e : l.getAllEntities()) if (e instanceof Painting) n++;
            log("schilderijen " + n);
            if (Verhaal.fase != Verhaal.AANKOMST) fouten++;
            Doek.bouw(s);
        });
        pauze(100);
        doe(() -> { einde(); s.halt(false); });
    }

    private static void lucht(double x, double y, double z) {
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Vec3 c = Vec3.atCenterOf(Verhaal.spawn.offset(0, 0, 34));
        ga(c.add(x, y, z), c.add(0, 2, 0));
    }

    private static Painting met(String tag, double r) { return Lijst.zoek(l, p.position(), r, tag); }

    private static void foto() {
        wacht("speler", 20000, () -> !s.getPlayerList().getPlayers().isEmpty());
        doe(() -> {
            p = s.getPlayerList().getPlayers().get(0);
            p.setGameMode(GameType.CREATIVE);
        });
        pauze(200);
        foto("01_aankomst");
        doe(() -> lucht(-30, 42, -40));
        pauze(120);
        foto("02_basis_noord");
        doe(() -> lucht(44, 30, 50));
        pauze(60);
        foto("03_basis_zuid");
        doe(() -> { lucht(7, 5, 1); ga(p.position(), Verhaal.PLEKKEN.get("bramdeur").midden()); });
        pauze(20);
        foto("04_huis_bram");
        doe(() -> { p.getAbilities().flying = false; p.onUpdateAbilities(); bijThuis(); });
        foto("05_binnen");
        doe(() -> { Vec3 q = p.position(); ga(q, q.add(-4, 1.6, -1)); });
        foto("06_binnen_links");
        doe(() -> Verhaal.inHuis = 200);
        pauze(5);
        doe(() -> { Verhaal.Plek k = Verhaal.PLEKKEN.get("bramdeur"); ga(Vec3.atBottomCenterOf(k.pos().relative(k.kijkt(), 7)), k.midden()); });
        wacht("schilderij leeg", 400, () -> Verhaal.fase == Verhaal.LEEG);
        doe(() -> bijThuis());
        foto("07_leeg");
        doe(() -> met("thuis", 12).hurtServer(l, l.damageSources().playerAttack(p), 1));
        wacht("weggehaald", 60, () -> Verhaal.fase == Verhaal.WEGGEHAALD);
        doe(() -> { // net als een speler: een gewoon schilderij ophangen
            Verhaal.Plek k = Verhaal.PLEKKEN.get("thuis");
            l.addFreshEntity(new Painting(l, k.pos(), k.kijkt(), Lijst.soort(l, "minecraft:donkey_kong")));
        });
        wacht("hij rent", 100, () -> Verhaal.fase == Verhaal.RENT && Verhaal.t > 46);
        foto("08_rent");
        wacht("zoeken", 400, () -> Verhaal.fase == Verhaal.ZOEKEN);
        pauze(320);
        for (String n : new String[] {"tekst", "deur", "groep", "hand", "basis", "bos", "jij", "ogen"}) {
            doe(() -> { voor(n, 5); if (Verhaal.gezien.contains(n)) fouten++; });
            pauze(20);
            foto("10_" + n);
            wacht("gezien " + n, 60, () -> Verhaal.gezien.contains(n));
        }
        doe(() -> voor("dichtbij", 22));
        pauze(20);
        foto("11_mijn");
        doe(() -> voor("dichtbij", 4));
        foto("12_dichtbij");
        for (String n : Spook.NAMEN) {
            doe(() -> { voor("bramdeur", 12); log("spook " + n + "=" + Spook.doe(n, l, p)); });
            pauze(12);
        }
        doe(() -> voor("noordeur", 6));
        foto("13_noor");
        // eigen galerij bouwen, ver van alles
        BlockPos[] huis = {null};
        doe(() -> {
            BlockPos c = Verhaal.spawn.offset(-20, 0, 10);
            c = c.atY(Kavel.grond(l, c.getX(), c.getZ()) + 1);
            huis[0] = c;
            for (int x = -4; x <= 4; x++) for (int z = -5; z <= 5; z++) for (int y = -1; y <= 5; y++) {
                boolean wand = Math.abs(x) == 4 || Math.abs(z) == 5 || y == -1 || y == 5, deur = z == 5 && x == 0 && y >= 0 && y < 2;
                l.setBlock(c.offset(x, y, z), wand && !deur ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            for (int[] f : new int[][] {{-3, 4}, {3, 4}, {-3, -4}, {3, -4}}) l.setBlock(c.offset(f[0], 0, f[1]), Blocks.TORCH.defaultBlockState(), 3);
            ga(Vec3.atBottomCenterOf(c.offset(0, 0, 3)), Vec3.atCenterOf(c.offset(0, 2, -4)));
        });
        String[] soort = {"minecraft:donkey_kong", "minecraft:match", "minecraft:wanderer", "minecraft:kebab", "minecraft:sea", "minecraft:bust"};
        int[][] plek = {{0, 2, -4, 0}, {-3, 1, 0, 1}, {-3, 1, 3, 1}, {3, 2, 3, 2}, {3, 2, 0, 2}, {3, 1, -2, 2}};
        for (int i = 0; i < 6; i++) {
            final int n = i;
            doe(() -> {
                Direction d = plek[n][3] == 0 ? Direction.SOUTH : plek[n][3] == 1 ? Direction.EAST : Direction.WEST;
                Painting g = new Painting(l, huis[0].offset(plek[n][0], plek[n][1], plek[n][2]), d, Lijst.soort(l, soort[n]));
                log("hang " + soort[n] + " past=" + g.survives());
                l.addFreshEntity(g);
            });
            pauze(12);
        }
        foto("14_galerij");
        wacht("galerij leeft", 400, () -> Verhaal.fase == Verhaal.GALERIJ);
        wacht("", 400, () -> Verhaal.t > 125);
        foto("15_staren");
        wacht("hij komt eruit", 400, () -> Verhaal.hij() != null);
        pauze(28);
        foto("16_eruit");
        wacht("in het schilderij", 400, () -> p.level() != l);
        pauze(110);
        foto("20_doek");
        for (int i = 0; i < 4; i++) {
            final int n = i;
            doe(() -> { Vec3 q = p.position(); ga(q, q.add(new int[] {1, 0, -1, 0}[n] * 10, 4, new int[] {0, 1, 0, -1}[n] * 10)); });
            foto("21_doek_" + n);
        }
        doe(() -> ga(new Vec3(-16, 65, 2), new Vec3(-32, 72, 0)));
        foto("22_stilleven");
        doe(() -> ga(new Vec3(-2, 65, 20), new Vec3(-2, 68, 30)));
        foto("23_doolhof");
        doe(() -> ga(new Vec3(-2, 65, -17), new Vec3(-6, 70, -40)));
        foto("24_schets");
        doe(() -> ga(new Vec3(0.5, 65, 1.5), new Vec3(0.5, 66, 20)));
        for (String n : Doek.NAMEN) {
            doe(() -> log("doek " + n + "=" + Doek.doe(n, p.level(), p)));
            pauze(14);
            if (n.equals("oog")) doe(() -> ga(new Vec3(-10, 65, -14), new Vec3(-17, 85, -20)));
            if (Set.of("verte", "rennen", "oog", "druipen", "mensen").contains(n)) foto("25_" + n);
            if (n.equals("oog")) doe(() -> ga(new Vec3(0.5, 65, 1.5), new Vec3(0.5, 66, 20)));
        }
        doe(() -> Verhaal.t = 2795);
        pauze(160);
        doe(() -> ga(new Vec3(0.5, 65, 8), new Vec3(0.5, 80, 46)));
        doe(() -> Verhaal.t = 4695);
        pauze(45);
        foto("26_gezicht");
        doe(() -> Verhaal.t = Doek.EXIT_NA - 5);
        wacht("uitgang", 60, () -> Doek.uitgang != null);
        doe(() -> ga(Vec3.atBottomCenterOf(Doek.uitgang).add(2, 0, 9), Vec3.atBottomCenterOf(Doek.uitgang).add(0, 3, 0)));
        foto("27_uitgang");
        doe(() -> ga(Vec3.atBottomCenterOf(Doek.uitgang), Vec3.atBottomCenterOf(Doek.uitgang).add(0, 1, -5)));
        wacht("weer thuis", 200, () -> p.level() == l && Verhaal.fase == Verhaal.TERUG);
        doe(() -> kijk(Vec3.atCenterOf(huis[0].offset(0, 2, -4))));
        pauze(30);
        foto("30_zwart");
        doe(() -> ga(Vec3.atBottomCenterOf(huis[0].offset(0, 0, 8)), Vec3.atCenterOf(Verhaal.PLEKKEN.get("noordeur").pos())));
        wacht("pad", 100, () -> Verhaal.fase == Verhaal.PAD);
        pauze(70);
        foto("31_pad");
        doe(() -> voor(Verhaal.doelHuis() == 1 ? "noordeur" : "bramdeur", 7));
        pauze(20);
        foto("32_ander_huis");
        doe(() -> { Verhaal.Plek k = Verhaal.PLEKKEN.get(Verhaal.doelHuis() == 1 ? "noor" : "thuis"); ga(Vec3.atBottomCenterOf(k.pos().relative(k.kijkt(), 6)).add(0, -2, 0), k.midden()); });
        wacht("sprong", 200, () -> Verhaal.fase == Verhaal.SPRONG);
        foto("33_hij_staat_er");
        wacht("", 300, () -> Verhaal.t > 115);
        foto("34_einde");
        wacht("kick", 300, () -> Verhaal.fase == Verhaal.KLAAR);
    }
}

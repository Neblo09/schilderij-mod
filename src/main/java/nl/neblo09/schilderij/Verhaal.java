package nl.neblo09.schilderij;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Het verhaal, van binnenkomen tot de kick. */
final class Verhaal {
    record Plek(BlockPos pos, Direction kijkt) {
        Vec3 midden() { return Vec3.atCenterOf(pos); }
    }

    static final int UIT = 0, AANKOMST = 1, BUITEN = 2, LEEG = 3, WEGGEHAALD = 4, RENT = 5, ZOEKEN = 6, GALERIJ = 7, DOEK = 8, TERUG = 9, PAD = 10, SPRONG = 11, KLAAR = 12;
    static final String[] NAMEN = {"uit", "aankomst", "buiten", "leeg schilderij", "weggehaald", "hij rent", "zoeken", "galerij", "in het schilderij", "terug", "pad", "sprong", "klaar"};
    static final int NODIG = 6;

    static final Map<String, Plek> PLEKKEN = new HashMap<>();
    /** minX minZ maxX maxZ; 0 = huis van Bram, 1 = huis van Noor */
    static final List<int[]> GEBOUWEN = new ArrayList<>();
    static final List<String[]> OPHANGEN = new ArrayList<>();

    static int fase = UIT, t;
    static BlockPos spawn = BlockPos.ZERO;
    static UUID wie;
    static boolean binnen, gelezen, aangekomen;
    static int inHuis, laatstGeplaatst;
    static Vec3 galerij = Vec3.ZERO;
    static final Set<String> gezien = new HashSet<>();
    /** per vreemd schilderij: {stand, ticks aangekeken, ticks niet aangekeken} */
    private static final Map<String, int[]> STAND = new HashMap<>();
    private static Painting bezig;
    private static Geschilderde hij;
    private static final List<Painting> wand = new ArrayList<>();
    private static final List<BlockPos> palen = new ArrayList<>();
    private static int paal;
    private static int spookTimer = 20 * 40;

    static ServerPlayer speler(MinecraftServer s) {
        var lijst = s.getPlayerList().getPlayers();
        if (lijst.isEmpty()) return null;
        if (wie != null) return s.getPlayerList().getPlayer(wie);
        return lijst.get(0);
    }

    // ---------------- begin ----------------
    static void start(MinecraftServer s) {
        leegmaken();
        if (laden(s)) return;
        // alleen in een gloednieuwe wereld, zodat je andere werelden heel blijven
        if (s.overworld().getGameTime() < 200) bouwen(s);
    }

    static void bouwen(MinecraftServer s) {
        leegmaken();
        ServerLevel l = s.overworld();
        spawn = Basis.bouw(l);
        int mis = 0;
        for (String[] o : OPHANGEN) {
            BlockPos b = new BlockPos(Integer.parseInt(o[3]), Integer.parseInt(o[4]), Integer.parseInt(o[5]));
            if (Lijst.hang(l, b, Direction.byName(o[2]), o[0], o[1]) == null) {
                mis++;
                LogUtils.getLogger().info("schilderij: {} past niet op {}", o[0], b.toShortString());
            }
        }
        if (mis > 0) LogUtils.getLogger().info("schilderij: {} schilderijen pasten niet", mis);
        OPHANGEN.clear();
        commando(s, "setworldspawn " + spawn.getX() + " " + spawn.getY() + " " + spawn.getZ());
        l.setDayTime(1500);
        fase = AANKOMST;
        t = 0;
        opslaan(s);
    }

    private static void leegmaken() {
        fase = UIT;
        t = inHuis = paal = 0;
        wie = null;
        binnen = gelezen = aangekomen = false;
        PLEKKEN.clear();
        GEBOUWEN.clear();
        OPHANGEN.clear();
        gezien.clear();
        STAND.clear();
        wand.clear();
        palen.clear();
        bezig = null;
        hij = null;
        Doek.reset();
    }

    static void commando(MinecraftServer s, String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c);
    }

    static void chat(MinecraftServer s, String tekst) { s.getPlayerList().broadcastSystemMessage(Component.literal(tekst), false); }
    private static void geel(MinecraftServer s, String tekst) {
        s.getPlayerList().broadcastSystemMessage(Component.literal(tekst).withStyle(ChatFormatting.YELLOW), false);
    }

    static void naar(int f) {
        LogUtils.getLogger().info("schilderij: {} na {} ticks -> {}", NAMEN[fase], t, NAMEN[f]);
        fase = f;
        t = 0;
    }

    // ---------------- elke tick ----------------
    static void tick(MinecraftServer s) {
        if (fase == UIT || fase == KLAAR) return;
        ServerPlayer p = speler(s);
        if (p == null || !p.isAlive()) return;
        try {
            stap(s, p);
        } catch (RuntimeException e) { // een fout mag nooit je opname laten crashen
            LogUtils.getLogger().error("schilderij", e);
            Proef.fout();
        }
    }

    private static void stap(MinecraftServer s, ServerPlayer p) {
        ServerLevel l = s.overworld();
        t++;
        if (s.getTickCount() % 200 == 0) opslaan(s);
        if (fase == DOEK) {
            Doek.tick(s, p, t);
            return;
        }
        if (p.level() != l) return; // even in de nether: het verhaal wacht
        if (t % 20 == 0) {
            AABB box = new AABB(spawn).inflate(110, 300, 110).move(0, 0, 34);
            for (Monster m : l.getEntitiesOfClass(Monster.class, box)) if (!m.isPersistenceRequired()) m.discard();
        }
        switch (fase) {
            case AANKOMST -> aankomst(s, l, p);
            case BUITEN -> buiten(s, l, p);
            case LEEG -> leeg(s, l, p);
            case WEGGEHAALD -> weggehaald(s, l, p);
            case RENT -> rent(s, l, p);
            case ZOEKEN -> zoeken(s, l, p);
            case GALERIJ -> galerij(s, l, p);
            case TERUG -> terug(l, p);
            case PAD -> pad(l, p);
            case SPRONG -> sprong(s, l, p);
            default -> { }
        }
    }

    static boolean in(int huis, Vec3 at) {
        int[] g = GEBOUWEN.get(huis);
        return at.x > g[0] + 2 && at.x < g[2] - 1 && at.z > g[1] + 2 && at.z < g[3] - 1;
    }

    private static double buitenAfstand(int huis, Vec3 at) {
        int[] g = GEBOUWEN.get(huis);
        return Math.max(Math.max(g[0] - at.x, at.x - g[2] - 1), Math.max(g[1] - at.z, at.z - g[3] - 1));
    }

    private static void aankomst(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        if (!aangekomen) {
            aangekomen = true;
            wie = p.getUUID();
            t = 0;
            p.teleportTo(l, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), 0F, 0F, true);
        }
        switch (t) {
            case 60 -> chat(s, "<Bram> yooo je bent er!!");
            case 130 -> chat(s, "<Bram> ok luister. er LEEFT iets in een van mijn schilderijen");
            case 230 -> chat(s, "<Bram> nee echt. ik zweer het");
            case 330 -> chat(s, "<Bram> ik zit nu in de nether want ik durf niet meer thuis te zijn");
            case 440 -> chat(s, "<Bram> het is het huis met het rode dak. kijk jij ff?");
            default -> { }
        }
        if (in(0, p.position())) {
            inHuis++;
            if (inHuis == 1) binnen = true;
            if (inHuis == 90) chat(s, "<Bram> en?? zie je hem");
            if (inHuis == 260) chat(s, "<Bram> kijk anders bij dat grote op de achterwand");
        }
        if (binnen && inHuis > 80 && buitenAfstand(0, p.position()) > 3) naar(BUITEN);
    }

    private static void buiten(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        Plek k = PLEKKEN.get("thuis");
        if (t == 25) {
            Hulpjes.klank(l, k.midden(), SchilderijMod.BONS.get(), 3F, 0.9F);
            Painting g = Lijst.zoek(l, k.midden(), 4, "thuis");
            if (g == null) g = Lijst.hang(l, k.pos, k.kijkt, "leeg_4x3", "thuis");
            if (g != null) Lijst.verander(g, "leeg_4x3");
        }
        if (t == 50) Hulpjes.klank(l, k.midden(), SchilderijMod.GEKRAS.get(), 3F, 0.8F);
        if (t == 90) {
            chat(s, "<Bram> wat was dat");
            naar(LEEG);
        }
    }

    private static void leeg(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        Plek k = PLEKKEN.get("thuis");
        if (l.getChunkSource().getChunkNow(k.pos.getX() >> 4, k.pos.getZ() >> 4) == null) return;
        Painting g = Lijst.zoek(l, k.midden(), 4, "thuis");
        if (g != null) {
            if (!gezien.contains("leeg") && p.distanceTo(g) < 9 && Hulpjes.kijktNaar(p, Lijst.midden(g), 0.9)) {
                gezien.add("leeg");
                Hulpjes.klank(l, Lijst.midden(g), SchilderijMod.ADEM.get(), 1.2F, 0.8F);
                chat(s, "<Bram> LEEG?? hoezo leeg. haal hem weg en hang hem opnieuw op ofzo");
            }
            if (t % 900 == 0) Hulpjes.klank(l, k.midden(), SchilderijMod.GEKRAS.get(), 2.5F, 0.8F);
            return;
        }
        if (t < 3) return;
        Hulpjes.klank(l, k.midden(), SchilderijMod.SCHEUR.get(), 1.5F, 1F);
        if (p.isCreative() || !gezien.contains("item")) { // zeker weten dat je er een hebt
            gezien.add("item");
            if (p.isCreative()) p.getInventory().add(new ItemStack(Items.PAINTING));
        }
        naar(WEGGEHAALD);
    }

    private static Painting nieuw(ServerLevel l, ServerPlayer p) {
        for (Painting g : Lijst.rond(l, p.position(), 9)) if (!Lijst.vanMod(g)) return g;
        return null;
    }

    private static void weggehaald(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        Painting g = nieuw(l, p);
        if (g == null) {
            if (t == 700) Hulpjes.zin(p, "hang het schilderij terug");
            return;
        }
        g.addTag("s:rent");
        Lijst.verander(g, "ren_" + Lijst.maat(g) + "_0");
        bezig = g;
        naar(RENT);
    }

    private static void rent(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        if (bezig == null || bezig.isRemoved()) {
            Painting g = Lijst.zoek(l, p.position(), 20, "rent");
            if (g == null) {
                naar(WEGGEHAALD);
                return;
            }
            bezig = g;
        }
        String m = Lijst.maat(bezig);
        // pas rennen als je kijkt, anders mis je het
        if (t == 30 && !Hulpjes.kijktNaar(p, Lijst.midden(bezig), 0.75)) t = 29;
        int f = t - 30;
        if (f == 0) Hulpjes.klank(l, Lijst.midden(bezig), SchilderijMod.RENNEN.get(), 2F, 1F);
        if (f >= 0 && f < 36 && f % 3 == 0) Lijst.verander(bezig, "ren_" + m + "_" + f / 3);
        if (f == 36) Lijst.verander(bezig, "ren_" + m + "_0");
        if (f == 60) chat(s, "<Bram> ???? ik hoorde rennen door de call");
        if (f == 110) {
            Lijst.verander(bezig, "leeg_" + m);
            Hulpjes.klank(l, Lijst.midden(bezig), SchilderijMod.SLOK.get(), 1.6F, 0.8F);
        }
        if (f == 150) beginZoeken(s, l);
    }

    // ---------------- overal vreemde schilderijen ----------------
    static void beginZoeken(MinecraftServer s, ServerLevel l) {
        naar(ZOEKEN);
        String[][] vreemd = {{"tekst", "tekst"}, {"deur", "deur_0"}, {"groep", "groep_0"}, {"hand", "hand_0"}, {"basis", "basis_0"},
                {"dichtbij", "dichtbij_0"}, {"bos", "bos_0"}, {"jij", "jij_0"}, {"ogen", "ogen_1"}};
        for (String[] v : vreemd) {
            Plek k = PLEKKEN.get(v[0]);
            if (k == null) continue;
            l.getChunkAt(k.pos);
            for (Painting oud : Lijst.rond(l, k.midden(), 3)) if (Lijst.tag(oud).equals("gewoon")) oud.discard();
            if (Lijst.hang(l, k.pos, k.kijkt, v[1], v[0]) == null) {
                LogUtils.getLogger().warn("schilderij: {} past niet op {}", v[0], k.pos.toShortString());
                Proef.fout();
            }
        }
        opslaan(s);
    }

    private static void zoeken(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        switch (t) {
            case 60 -> chat(s, "<Bram> ok hij zit niet meer in dat ene");
            case 150 -> chat(s, "<Bram> volgens mij zit hij nu OVERAL. check de opslag. en de mijn");
            case 260 -> chat(s, "<Bram> ik ga ff kijken bij m'n schilderij in de");
            case 300 -> {
                geel(s, "Bram left the game");
                Hulpjes.klank(l, p.position(), SchilderijMod.SLOK.get(), 0.8F, 0.6F);
            }
            default -> { }
        }
        if (t % 2 == 0) for (Painting g : Lijst.rond(l, p.position(), 26)) vreemd(l, p, g);
        if (t % 5 == 0) nieuwInGalerij(s, l, p);
        if (!gelezen && gezien.size() >= 6 && t % 1200 == 0) Hulpjes.zin(p, "in de opslag hangt er een voor jou");
        if (--spookTimer <= 0) {
            spookTimer = 20 * (28 + p.getRandom().nextInt(25));
            Spook.doe(l, p);
        }
    }

    private static void vreemd(ServerLevel l, ServerPlayer p, Painting g) {
        String tag = Lijst.tag(g);
        if (tag.isEmpty() || tag.startsWith("gewoon") || tag.equals("galerij") || tag.equals("eigen") || tag.equals("rent") || tag.equals("thuis")) return;
        Vec3 m = Lijst.midden(g);
        double d = p.getEyePosition().distanceTo(m);
        boolean kijkt = d < 15 && Hulpjes.kijktNaar(p, m, 0.86) && Hulpjes.vrijZicht(p, m.add(Vec3.atLowerCornerOf(g.getDirection().getUnitVec3i()).scale(0.15)));
        int[] st = STAND.computeIfAbsent(tag, k -> new int[3]);
        if (kijkt) {
            st[1]++;
            st[2] = 0;
        } else st[2]++;
        if (kijkt && st[1] == 8 && gezien.add(tag)) Hulpjes.klank(l, m, SchilderijMod.FLUISTER.get(), 0.8F, 0.9F);
        switch (tag) {
            case "tekst" -> {
                if (kijkt && st[1] > 12 && d < 9 && !gelezen) {
                    gelezen = true;
                    Hulpjes.klank(l, m, SchilderijMod.VIOOL.get(), 1.2F, 0.9F);
                    Hulpjes.zin(p, "bouw een eigen huis en hang er " + NODIG + " schilderijen in");
                    opslaan(l.getServer());
                }
            }
            case "ogen" -> { // kijkt je na
                Direction rechts = g.getDirection().getClockWise();
                double opzij = p.position().subtract(m).dot(Vec3.atLowerCornerOf(rechts.getUnitVec3i()));
                wissel(g, "ogen_" + (opzij < -1.2 ? 2 : opzij > 1.2 ? 0 : 1));
            }
            case "dichtbij" -> {
                int n = d > 17 ? 0 : d > 11 ? 1 : d > 5.5 ? 2 : 3;
                if (st[0] == 9) return;
                if (n > st[0] || n == 0) wissel(g, "dichtbij_" + n);
                if (n == 3 && kijkt && st[0] < 3) Hulpjes.klank(l, m, SchilderijMod.GIL.get(), 1F, 0.8F);
                if (n == 3 && st[1] > 40 && st[2] > 10) { // en dan is hij eruit
                    wissel(g, "leeg_3x3");
                    Hulpjes.klank(l, p.position(), SchilderijMod.RENNEN.get(), 2F, 0.8F);
                    st[0] = 9;
                    return;
                }
                st[0] = Math.max(st[0], n);
            }
            default -> { // verandert als je even wegkijkt
                int max = switch (tag) { case "deur", "bram", "basis" -> 2; default -> 1; };
                if (st[1] > 12 && st[2] > 20 && st[0] < max) {
                    st[0]++;
                    st[1] = 0;
                    wissel(g, tag + "_" + st[0]);
                    Hulpjes.klank(l, m, st[0] == max ? SchilderijMod.ADEM.get() : SchilderijMod.GEKRAS.get(), 1.1F, 0.9F);
                } else if (kijkt && st[0] == max && st[1] == 5) {
                    Hulpjes.klank(l, m, SchilderijMod.VIOOL.get(), 0.9F, 1.1F);
                }
            }
        }
    }

    private static void wissel(Painting g, String naam) { if (!Lijst.naam(g).equals(naam)) Lijst.verander(g, naam); }

    static List<Painting> galerijRond(ServerLevel l, Vec3 at) {
        List<Painting> out = Lijst.rond(l, at, 16);
        out.removeIf(g -> !Lijst.tag(g).equals("galerij"));
        return out;
    }

    private static void nieuwInGalerij(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        Painting g = nieuw(l, p);
        if (g != null) {
            boolean vanHen = false;
            for (int[] b : GEBOUWEN) vanHen |= g.getX() > b[0] - 1 && g.getX() < b[2] + 2 && g.getZ() > b[1] - 1 && g.getZ() < b[3] + 2;
            g.addTag(vanHen ? "s:eigen" : "s:galerij");
            laatstGeplaatst = t;
            Hulpjes.klank(l, Lijst.midden(g), SchilderijMod.FLUISTER.get(), 1F, 0.8F + 0.05F * galerijRond(l, p.position()).size());
            if (vanHen) {
                Hulpjes.zin(p, "niet hier. bouw een EIGEN huis voor ons");
                return;
            }
            int n = galerijRond(l, p.position()).size();
            Hulpjes.zin(p, n < NODIG ? n + " van " + NODIG : "mooi. blijf binnen.");
        }
        int n = galerijRond(l, p.position()).size();
        if (n < NODIG || t - laatstGeplaatst < 160) return;
        if (!Hulpjes.dak(l, p.blockPosition())) {
            if (t % 200 == 0) Hulpjes.zin(p, "ga in de galerij staan. er moet een dak op");
            return;
        }
        gelezen = true;
        naar(GALERIJ);
    }

    // ---------------- de galerij komt tot leven ----------------
    private static void galerij(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        if (t == 1) {
            galerij = p.position();
            wand.clear();
            wand.addAll(galerijRond(l, galerij));
            wand.sort(java.util.Comparator.comparingDouble(g -> -p.distanceTo(g)));
            Hulpjes.effect(p, MobEffects.DARKNESS, 70, 0);
            Hulpjes.klank(l, galerij, SchilderijMod.SLOK.get(), 1.5F, 0.6F);
            l.setDayTime(l.getDayTime() - l.getDayTime() % 24000 + 14500);
            Doek.bouw(s);
        }
        if (wand.isEmpty()) wand.addAll(galerijRond(l, galerij)); // na opnieuw laden
        if (t >= 30 && t % 9 == 0) {
            int i = (t - 30) / 9;
            if (i < wand.size()) {
                Painting g = wand.get(i);
                Lijst.verander(g, "staar_" + Lijst.maat(g) + "_0");
                Hulpjes.klank(l, Lijst.midden(g), SchilderijMod.BONS.get(), 1F, 1.2F);
            }
        }
        int k = t - 40 - wand.size() * 9;
        if (k == 20) Hulpjes.zin(p, "dankjewel");
        if (k == 60 || k == 90) wand.forEach(g -> Lijst.verander(g, "staar_" + Lijst.maat(g) + "_1"));
        if (k == 63 || k == 93) wand.forEach(g -> Lijst.verander(g, "staar_" + Lijst.maat(g) + "_0"));
        if (k == 40) Hulpjes.klank(l, p.position(), SchilderijMod.VIOOL.get(), 1.4F, 0.8F);
        if (k == 130) { // uit het grootste schilderij
            bezig = wand.stream().max(java.util.Comparator.comparingDouble(g -> g.getVariant().value().area() * 10 - p.distanceTo(g))).orElse(null);
            if (bezig == null) {
                naar(ZOEKEN);
                return;
            }
            Lijst.verander(bezig, "leeg_" + Lijst.maat(bezig));
            Vec3 at = Lijst.midden(bezig);
            hij = Geschilderde.maak(l, new Vec3(at.x, voet(l, p, at), at.z), Geschilderde.KRUIPT_UIT);
            Hulpjes.klank(l, at, SchilderijMod.SCHEUR.get(), 2F, 0.8F);
        }
        if (k <= 130) return;
        if (bezig == null || hij == null || hij.isRemoved()) { // herladen midden in de scene
            t = 1;
            return;
        }
        Vec3 uit = Vec3.atLowerCornerOf(bezig.getDirection().getUnitVec3i());
        if (k <= 175) {
            hij.setPos(hij.position().add(uit.scale(0.03)));
            return;
        }
        if (k == 176) Hulpjes.klank(l, hij.position(), SchilderijMod.GIL.get(), 1.6F, 1F);
        if (k < 215) { // op je af
            hij.houding(Geschilderde.GRIJPT);
            Vec3 naar = p.position().subtract(hij.position());
            if (naar.length() > 1.3) hij.setPos(hij.position().add(naar.scale(Math.min(1, Math.max(0.25, 0.45 / naar.length())))));
            Hulpjes.effect(p, MobEffects.SLOWNESS, 40, 5);
            return;
        }
        // terug het schilderij in, met jou
        Vec3 doel = Lijst.midden(bezig).add(uit.scale(0.4));
        Vec3 trek = new Vec3(doel.x, p.getY(), doel.z).subtract(p.position());
        if (k == 215) Hulpjes.klank(l, p.position(), SchilderijMod.RENNEN.get(), 2F, 0.6F);
        if (trek.length() > 0.5) {
            Vec3 v = trek.normalize().scale(Math.min(0.55, trek.length()));
            p.setDeltaMovement(v.x, 0.02, v.z);
            p.hurtMarked = true;
        }
        Vec3 bij = p.position().add(trek.normalize().scale(0.9));
        hij.setPos(bij.x, p.getY(), bij.z);
        if (k == 235) Hulpjes.effect(p, MobEffects.BLINDNESS, 60, 0);
        if (trek.length() < 1 && k > 230 || k > 265) {
            Hulpjes.klank(l, p.position(), SchilderijMod.SLOK.get(), 2F, 0.8F);
            hij.discard();
            hij = null;
            opslaan(s);
            naar(DOEK);
            Doek.naarBinnen(s, p);
        }
    }

    private static double voet(ServerLevel l, ServerPlayer p, Vec3 at) { return Math.min(p.getY(), at.y - 0.5); }

    // ---------------- weer thuis ----------------
    static void uitDoek(MinecraftServer s, ServerPlayer p) {
        ServerLevel l = s.overworld();
        p.teleportTo(l, galerij.x, galerij.y, galerij.z, Set.of(), p.getYRot(), 0F, true);
        Hulpjes.effect(p, MobEffects.BLINDNESS, 30, 0);
        l.setDayTime(l.getDayTime() - l.getDayTime() % 24000 + 18000);
        naar(TERUG);
        opslaan(s);
    }

    private static void allesZwart(ServerLevel l, Vec3 rond) {
        for (Painting g : Lijst.rond(l, rond, 90)) {
            String tag = Lijst.tag(g);
            if (tag.equals("pad") || tag.equals("einde") || Lijst.naam(g).startsWith("zwart")) continue;
            Lijst.verander(g, "zwart_" + Lijst.maat(g));
        }
    }

    private static void terug(ServerLevel l, ServerPlayer p) {
        if (t < 60 ? t % 5 == 0 : t % 40 == 0) allesZwart(l, p.position());
        if (Proef.AAN && t % 40 == 1) LogUtils.getLogger().info("schilderij: terug t={} ver={} dak={} galerij={}", t, p.position().distanceTo(galerij), Hulpjes.dak(l, p.blockPosition()), galerij);
        if (t == 40) Hulpjes.klank(l, p.position(), SchilderijMod.ADEM.get(), 1F, 0.7F);
        double ver = p.position().distanceTo(galerij);
        if (t > 40 && (ver > 4 && !Hulpjes.dak(l, p.blockPosition()) || ver > 14)) {
            padMaken(l, p);
            naar(PAD);
        }
    }

    private static int doelHuis() {
        int[] n = GEBOUWEN.get(1);
        return Math.hypot(galerij.x - (n[0] + n[2]) / 2.0, galerij.z - (n[1] + n[3]) / 2.0) > 24 ? 1 : 0;
    }

    /** Palen met schilderijen, van de galerij naar het andere huis. */
    private static void padMaken(ServerLevel l, ServerPlayer p) {
        palen.clear();
        paal = 0;
        Plek deur = PLEKKEN.get(doelHuis() == 1 ? "noordeur" : "bramdeur");
        Vec3 van = p.position(), tot = Vec3.atBottomCenterOf(deur.pos.relative(deur.kijkt, 3));
        double len = van.distanceTo(tot);
        Vec3 r = tot.subtract(van).multiply(1, 0, 1).normalize();
        for (double a = 5; a < len; a += 4.5) {
            int kant = palen.size() % 2 == 0 ? 1 : -1;
            Vec3 at = van.add(r.scale(a)).add(new Vec3(-r.z, 0, r.x).scale(2.4 * kant));
            palen.add(BlockPos.containing(at.x, 0, at.z));
        }
        // het huis klaarmaken
        BlockState d = l.getBlockState(deur.pos);
        if (d.getBlock() instanceof DoorBlock b) b.setOpen(null, l, d, deur.pos, true);
        Plek muur = PLEKKEN.get(doelHuis() == 1 ? "noor" : "thuis");
        for (Painting g : Lijst.rond(l, muur.midden(), 3.2)) if (g.getDirection() == muur.kijkt) g.discard();
        Lijst.hang(l, muur.pos, muur.kijkt, "leeg_3x3", "einde");
        for (BlockPos b : BlockPos.betweenClosed(muur.pos.offset(-8, -3, -8), muur.pos.offset(8, 3, 8))) {
            if (l.getBlockState(b).is(net.minecraft.world.level.block.Blocks.LANTERN)) l.setBlock(b, net.minecraft.world.level.block.Blocks.SOUL_LANTERN.withPropertiesOf(l.getBlockState(b)), Kavel.STIL);
        }
    }

    private static void pad(ServerLevel l, ServerPlayer p) {
        if (palen.isEmpty()) padMaken(l, p); // na opnieuw laden
        if (t % 40 == 0) allesZwart(l, p.position());
        // één voor één, net voor je uit
        if (t % 7 == 0 && paal < palen.size()) {
            BlockPos b = palen.get(paal);
            double d = Math.hypot(b.getX() - p.getX(), b.getZ() - p.getZ());
            if (d < 19 || paal < 3) {
                paalZetten(l, p, b, paal);
                paal++;
            }
        }
        if (t == 30) Hulpjes.zin(p, "volg ons");
        Plek muur = PLEKKEN.get(doelHuis() == 1 ? "noor" : "thuis");
        double d = p.position().distanceTo(muur.midden());
        if (d < 40 && (hij == null || hij.isRemoved())) {
            Vec3 at = Vec3.atBottomCenterOf(muur.pos.relative(muur.kijkt, 2)).add(0, -2, 0);
            hij = Geschilderde.maak(l, at, Geschilderde.STIL);
            if (hij != null) hij.leeft = 20 * 600;
        }
        if (d < 40 && t % 90 == 0) Hulpjes.klank(l, muur.midden(), SchilderijMod.ADEM.get(), 2F, 0.7F);
        if (hij != null && in(doelHuis(), p.position()) && p.distanceTo(hij) < 7) naar(SPRONG);
    }

    private static void paalZetten(ServerLevel l, ServerPlayer p, BlockPos b, int nr) {
        for (int[] g : GEBOUWEN) if (b.getX() >= g[0] - 1 && b.getX() <= g[2] + 1 && b.getZ() >= g[1] - 1 && b.getZ() <= g[3] + 1) return;
        BlockPos at = Hulpjes.plek(l, b.getX(), p.getY(), b.getZ());
        if (at == null || Hulpjes.dak(l, at)) return;
        Vec3 naar = p.position().subtract(Vec3.atCenterOf(at));
        Direction kijkt = Math.abs(naar.x) > Math.abs(naar.z) ? (naar.x > 0 ? Direction.EAST : Direction.WEST) : (naar.z > 0 ? Direction.SOUTH : Direction.NORTH);
        Direction opzij = kijkt.getCounterClockWise();
        for (int i = -1; i <= 2; i++) for (int y = 0; y < 3; y++) {
            if (i < 0 || i > 1) continue;
            BlockPos q = at.relative(opzij, i).above(y);
            if (l.getBlockState(q).canBeReplaced() || y > 0) l.setBlock(q, Kavel.blok(l, "dark_oak_planks"), 3);
        }
        BlockPos voor = at.relative(kijkt).above(1);
        for (int i = 0; i <= 1; i++) for (int y = 0; y < 2; y++) {
            BlockPos q = voor.relative(opzij, i).above(y);
            if (!l.getBlockState(q).isAir() && l.getBlockState(q).canBeReplaced()) l.setBlock(q, Kavel.blok(l, "air"), 3);
        }
        String soort = nr % 3 == 2 ? "staar_2x2_0" : "wijs_" + (nr % 2);
        if (Lijst.hang(l, voor, kijkt, soort, "pad") == null) Lijst.hang(l, voor, kijkt, "staar_1x1_0", "pad");
        l.setBlock(at.above(3), Kavel.blok(l, "redstone_torch"), 3);
        l.setBlock(at.relative(opzij).above(3), Kavel.blok(l, "redstone_torch"), 3);
        Hulpjes.klank(l, Vec3.atCenterOf(at), SchilderijMod.BONS.get(), 1.5F, 0.9F);
    }

    // ---------------- en nu jij ----------------
    private static void sprong(MinecraftServer s, ServerLevel l, ServerPlayer p) {
        Plek muur = PLEKKEN.get(doelHuis() == 1 ? "noor" : "thuis");
        Painting g = Lijst.zoek(l, muur.midden(), 4, "einde");
        Vec3 in = Vec3.atLowerCornerOf(muur.kijkt.getOpposite().getUnitVec3i());
        if (t == 1) Hulpjes.klank(l, muur.midden(), SchilderijMod.VIOOL.get(), 1.6F, 1F);
        if (t == 45 && hij != null) {
            hij.houding(Geschilderde.KRUIPT_UIT);
            Hulpjes.klank(l, hij.position(), SchilderijMod.GIL.get(), 1.4F, 1.2F);
        }
        if (t >= 65 && t < 77 && hij != null) { // hij springt erin
            hij.houding(Geschilderde.RENT);
            hij.setPos(hij.position().add(in.scale(0.18)).add(0, t < 71 ? 0.14 : -0.02, 0));
        }
        if (t == 77) {
            if (hij != null) hij.discard();
            hij = null;
            Hulpjes.klank(l, muur.midden(), SchilderijMod.SLOK.get(), 2F, 1F);
            if (g != null) Lijst.verander(g, "einde_0");
        }
        if (t == 110) {
            if (g != null) Lijst.verander(g, "einde_1");
            Hulpjes.klank(l, p.position(), SchilderijMod.ADEM.get(), 1.6F, 0.8F);
        }
        if (t == 150) Hulpjes.klank(l, p.position(), SchilderijMod.GIL.get(), 2F, 0.9F);
        if (t == 160) {
            fase = KLAAR;
            opslaan(s);
            Proef.einde();
            p.connection.disconnect(Component.literal("Je hangt nu ook aan de muur."));
        }
    }

    // ---------------- opslaan ----------------
    private static Path bestand(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("schilderij.properties"); }
    private static String tekst(BlockPos b) { return b.getX() + "," + b.getY() + "," + b.getZ(); }
    private static BlockPos pos(String s) {
        int[] i = Arrays.stream(s.split(",")).mapToInt(Integer::parseInt).toArray();
        return new BlockPos(i[0], i[1], i[2]);
    }

    static void opslaan(MinecraftServer s) {
        if (fase == UIT) return;
        Properties q = new Properties();
        q.setProperty("fase", "" + fase);
        q.setProperty("t", "" + t);
        q.setProperty("spawn", tekst(spawn));
        if (wie != null) q.setProperty("wie", wie.toString());
        q.setProperty("vlag", binnen + "," + gelezen + "," + aangekomen + "," + inHuis);
        q.setProperty("galerij", galerij.x + "," + galerij.y + "," + galerij.z);
        q.setProperty("gezien", String.join(",", gezien));
        q.setProperty("gebouwen", GEBOUWEN.stream().map(b -> Arrays.stream(b).mapToObj(String::valueOf).collect(Collectors.joining(","))).collect(Collectors.joining("/")));
        PLEKKEN.forEach((k, v) -> q.setProperty("plek." + k, tekst(v.pos) + ";" + v.kijkt.getName()));
        STAND.forEach((k, v) -> q.setProperty("stand." + k, "" + v[0]));
        try (Writer w = Files.newBufferedWriter(bestand(s))) {
            q.store(w, "In Het Schilderij");
        } catch (IOException e) {
            LogUtils.getLogger().warn("schilderij: opslaan mislukt", e);
        }
    }

    private static boolean laden(MinecraftServer s) {
        if (!Files.exists(bestand(s))) return false;
        Properties q = new Properties();
        try (Reader r = Files.newBufferedReader(bestand(s))) {
            q.load(r);
            for (String k : q.stringPropertyNames()) {
                if (k.startsWith("plek.")) {
                    String[] d = q.getProperty(k).split(";");
                    PLEKKEN.put(k.substring(5), new Plek(pos(d[0]), Direction.byName(d[1])));
                } else if (k.startsWith("stand.")) STAND.put(k.substring(6), new int[] {Integer.parseInt(q.getProperty(k)), 0, 0});
            }
            for (String g : q.getProperty("gebouwen").split("/")) GEBOUWEN.add(Arrays.stream(g.split(",")).mapToInt(Integer::parseInt).toArray());
            spawn = pos(q.getProperty("spawn"));
            if (q.containsKey("wie")) wie = UUID.fromString(q.getProperty("wie"));
            String[] v = q.getProperty("vlag").split(",");
            binnen = Boolean.parseBoolean(v[0]);
            gelezen = Boolean.parseBoolean(v[1]);
            aangekomen = Boolean.parseBoolean(v[2]);
            inHuis = Integer.parseInt(v[3]);
            double[] g = Arrays.stream(q.getProperty("galerij").split(",")).mapToDouble(Double::parseDouble).toArray();
            galerij = new Vec3(g[0], g[1], g[2]);
            if (!q.getProperty("gezien").isEmpty()) gezien.addAll(List.of(q.getProperty("gezien").split(",")));
            fase = Integer.parseInt(q.getProperty("fase"));
            t = Integer.parseInt(q.getProperty("t"));
            if (fase == GALERIJ || fase == SPRONG || fase == BUITEN) t = 0;
            if (fase == SPRONG) fase = PAD;
            laatstGeplaatst = 0;
            if (fase == DOEK) Doek.hervat(s, t);
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().error("schilderij: laden mislukt", e);
            fase = UIT;
        }
        return true;
    }

    static Geschilderde hij() { return hij; }
    static void hij(Geschilderde g) { hij = g; }
}

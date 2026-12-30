package nl.neblo09.schilderij2;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Deel 2: zijn verleden, zijn huis, en Bram eruit halen. */
final class Verhaal {
    record Plek(BlockPos pos, Direction kijkt) {
        Vec3 midden() { return Vec3.atCenterOf(pos); }
    }

    static final int UIT = 0, GANG = 1, HUIS = 2, CEL = 3, THUIS = 4, KLAAR = 5;
    static final String[] NAMEN = {"uit", "gang", "oude huis", "bij Bram", "thuis", "klaar"};

    static final Map<String, Plek> PLEKKEN = new HashMap<>();
    static final List<int[]> GEBOUWEN = new ArrayList<>();
    static final List<String[]> OPHANGEN = new ArrayList<>();

    static int fase = UIT, t;
    static BlockPos spawn = BlockPos.ZERO, thuis = BlockPos.ZERO;
    static UUID wie;
    private static boolean aangekomen;

    static ServerPlayer speler(MinecraftServer s) {
        var lijst = s.getPlayerList().getPlayers();
        if (lijst.isEmpty()) return null;
        return wie != null ? s.getPlayerList().getPlayer(wie) : lijst.get(0);
    }

    // ---------------- begin ----------------
    static void start(MinecraftServer s) {
        leeg();
        if (laden(s)) return;
        if (s.overworld().getGameTime() < 200) bouwen(s); // alleen in een gloednieuwe wereld
    }

    private static void leeg() {
        fase = UIT;
        t = 0;
        wie = null;
        aangekomen = false;
        PLEKKEN.clear();
        GEBOUWEN.clear();
        OPHANGEN.clear();
        Gang.reset();
        OudHuis.reset();
        Cel.reset();
    }

    static void bouwen(MinecraftServer s) {
        leeg();
        ServerLevel l = s.overworld();
        if (Gang.wereld(s) == null || OudHuis.wereld(s) == null || Cel.wereld(s) == null) {
            LogUtils.getLogger().error("schilderij2: de extra werelden ontbreken");
            Proef.fout();
            return;
        }
        spawn = Basis.bouw(l);
        ophangen(l);
        Plek d = PLEKKEN.get("bramdeur");
        BlockPos v = d.pos.relative(d.kijkt, 6);
        thuis = new BlockPos(v.getX(), Kavel.grond(l, v.getX(), v.getZ()) + 1, v.getZ());
        OudHuis.bouw(OudHuis.wereld(s));
        ophangen(OudHuis.wereld(s));
        Gang.bouw(Gang.wereld(s));
        Cel.bouw(Cel.wereld(s));
        commando(s, "execute in schilderij2:gang run setworldspawn 0 65 0"); // je begint meteen in de gang
        commando(s, "weather clear 1000000");
        l.setDayTime(3000);
        naar(GANG);
        opslaan(s);
    }

    private static void ophangen(ServerLevel l) {
        for (String[] o : OPHANGEN) {
            BlockPos b = new BlockPos(Integer.parseInt(o[3]), Integer.parseInt(o[4]), Integer.parseInt(o[5]));
            if (Lijst.hang(l, b, Direction.byName(o[2]), o[0], o[1]) == null) LogUtils.getLogger().info("schilderij2: {} past niet op {}", o[0], b.toShortString());
        }
        OPHANGEN.clear();
    }

    static void commando(MinecraftServer s, String c) { s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c); }
    static void chat(MinecraftServer s, String tekst) { s.getPlayerList().broadcastSystemMessage(Component.literal(tekst), false); }

    static void naar(int f) {
        LogUtils.getLogger().info("schilderij2: {} na {} ticks -> {}", NAMEN[fase], t, NAMEN[f]);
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
            LogUtils.getLogger().error("schilderij2", e);
            Proef.fout();
        }
    }

    private static void stap(MinecraftServer s, ServerPlayer p) {
        t++;
        if (s.getTickCount() % 200 == 0) opslaan(s);
        if (!aangekomen) {
            aangekomen = true;
            wie = p.getUUID();
            if (ModList.get().isLoaded("schilderij")) {
                s.getPlayerList().broadcastSystemMessage(Component.literal("Haal deel 1 (schilderij-1.0.0.jar) uit je mods-map en maak een nieuwe wereld, anders lopen de twee verhalen door elkaar.").withStyle(ChatFormatting.RED), false);
            }
            zet(p, Gang.wereld(s), Gang.BEGIN, 0F);
            Hulpjes.effect(p, MobEffects.BLINDNESS, 50, 0);
            return;
        }
        ServerLevel moet = switch (fase) {
            case GANG -> Gang.wereld(s);
            case HUIS -> OudHuis.wereld(s);
            case CEL -> Cel.wereld(s);
            default -> s.overworld();
        };
        if (p.level() != moet) { // doodgegaan of ergens anders beland: terug naar waar je was
            if (fase != THUIS && t > 20) {
                switch (fase) {
                    case GANG -> zet(p, moet, Gang.BEGIN, 0F);
                    case HUIS -> zet(p, moet, Vec3.atBottomCenterOf(OudHuis.begin), 0F);
                    default -> zet(p, moet, Cel.BEGIN, 0F);
                }
                t = 0;
            }
            return;
        }
        switch (fase) {
            case GANG -> Gang.tick(moet, p, t);
            case HUIS -> OudHuis.tick(moet, p, t);
            case CEL -> Cel.tick(moet, p, t);
            case THUIS -> thuis(s, p);
            default -> { }
        }
    }

    private static void zet(ServerPlayer p, ServerLevel l, Vec3 at, float yaw) { p.teleportTo(l, at.x, at.y, at.z, Set.of(), yaw, 0F, true); }

    static void naarHuis(MinecraftServer s, ServerPlayer p) {
        naar(HUIS);
        s.overworld().setDayTime(s.overworld().getDayTime() - s.overworld().getDayTime() % 24000 + 3000);
        zet(p, OudHuis.wereld(s), Vec3.atBottomCenterOf(OudHuis.begin), 0F);
        p.removeEffect(MobEffects.SLOWNESS);
        Hulpjes.effect(p, MobEffects.BLINDNESS, 25, 0);
        opslaan(s);
    }

    static void naarCel(MinecraftServer s, ServerPlayer p) {
        Hulpjes.klank(p.level(), p.position(), SchilderijMod.SLOK.get(), 1.6F, 1F);
        naar(CEL);
        zet(p, Cel.wereld(s), Cel.BEGIN, 0F);
        Hulpjes.effect(p, MobEffects.BLINDNESS, 30, 0);
        opslaan(s);
    }

    /** Alles weer normaal. */
    static void naarThuis(MinecraftServer s, ServerPlayer p) {
        ServerLevel l = s.overworld();
        naar(THUIS);
        l.setDayTime(l.getDayTime() - l.getDayTime() % 24000 + 24000 + 1000);
        commando(s, "setworldspawn " + thuis.getX() + " " + thuis.getY() + " " + thuis.getZ());
        zet(p, l, Vec3.atBottomCenterOf(thuis), 0F);
        p.removeEffect(MobEffects.DARKNESS);
        Hulpjes.effect(p, MobEffects.BLINDNESS, 25, 0);
        opslaan(s);
    }

    private static void thuis(MinecraftServer s, ServerPlayer p) {
        ServerLevel l = s.overworld();
        if (t == 5) {
            l.getChunk(p.blockPosition());
            BlockPos b = Hulpjes.rond(p, 20, 4);
            Vec3 at = Vec3.atBottomCenterOf(b == null ? thuis.relative(Direction.SOUTH, 3) : b);
            Bram.maak(l, at, Hulpjes.hoek(at, p.position()), false);
            Cel.wereld(s).getEntitiesOfClass(Bram.class, new net.minecraft.world.phys.AABB(-5, 0, -5, 5, 100, 5)).forEach(net.minecraft.world.entity.Entity::discard);
        }
        if (t == 30) s.getPlayerList().broadcastSystemMessage(Component.literal("Bram joined the game").withStyle(ChatFormatting.YELLOW), false);
        if (t == 40) l.playSound(null, p.blockPosition(), SchilderijMod.VREDE.get(), SoundSource.RECORDS, 1F, 1F);
        if (t == 70) chat(s, "<Bram> ik ben eruit??");
        if (t == 140) chat(s, "<Bram> dankjewel man");
        if (t == 200) {
            naar(KLAAR);
            opslaan(s);
            Proef.einde();
        }
    }

    // ---------------- opslaan ----------------
    private static Path bestand(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("schilderij2.properties"); }
    private static String tekst(BlockPos b) { return b.getX() + "," + b.getY() + "," + b.getZ(); }
    private static int[] getallen(String s) { return Arrays.stream(s.split(",")).mapToInt(Integer::parseInt).toArray(); }
    private static BlockPos pos(String s) {
        int[] i = getallen(s);
        return new BlockPos(i[0], i[1], i[2]);
    }

    static void opslaan(MinecraftServer s) {
        if (fase == UIT) return;
        Properties q = new Properties();
        q.setProperty("fase", "" + fase);
        q.setProperty("t", "" + t);
        q.setProperty("aangekomen", "" + aangekomen);
        if (wie != null) q.setProperty("wie", wie.toString());
        q.setProperty("spawn", tekst(spawn));
        q.setProperty("thuis", tekst(thuis));
        q.setProperty("begin", tekst(OudHuis.begin));
        q.setProperty("graf", tekst(OudHuis.graf));
        q.setProperty("deur", tekst(OudHuis.deur));
        q.setProperty("zolder", tekst(OudHuis.zolder));
        q.setProperty("huis", Arrays.stream(OudHuis.huis).mapToObj(String::valueOf).collect(Collectors.joining(",")));
        try (Writer w = Files.newBufferedWriter(bestand(s))) {
            q.store(w, "In Het Schilderij 2");
        } catch (IOException e) {
            LogUtils.getLogger().warn("schilderij2: opslaan mislukt", e);
        }
    }

    private static boolean laden(MinecraftServer s) {
        if (!Files.exists(bestand(s))) return false;
        Properties q = new Properties();
        try (Reader r = Files.newBufferedReader(bestand(s))) {
            q.load(r);
            spawn = pos(q.getProperty("spawn"));
            thuis = pos(q.getProperty("thuis"));
            OudHuis.begin = pos(q.getProperty("begin"));
            OudHuis.graf = pos(q.getProperty("graf"));
            OudHuis.deur = pos(q.getProperty("deur"));
            OudHuis.zolder = pos(q.getProperty("zolder"));
            OudHuis.huis = getallen(q.getProperty("huis"));
            aangekomen = Boolean.parseBoolean(q.getProperty("aangekomen"));
            if (q.containsKey("wie")) wie = UUID.fromString(q.getProperty("wie"));
            fase = Integer.parseInt(q.getProperty("fase"));
            t = fase == THUIS ? 6 : Integer.parseInt(q.getProperty("t"));
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().error("schilderij2: laden mislukt", e);
            fase = UIT;
        }
        return true;
    }
}

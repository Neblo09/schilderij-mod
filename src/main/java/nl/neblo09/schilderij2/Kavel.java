package nl.neblo09.schilderij2;

import com.mojang.logging.LogUtils;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Een stuk grond met eigen coördinaten. De voorkant is z = 0 en kijkt (lokaal) naar het noorden.
 * y = 0 is de vloer (op grondhoogte), y = 1 is waar je voeten staan.
 */
final class Kavel {
    static final int STIL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final Map<String, BlockState> CACHE = new HashMap<>();
    /** alles wat gezet is, om hekken, ramen en trappen achteraf te laten aansluiten */
    static final Map<BlockPos, BlockState> GEZET = new LinkedHashMap<>();
    static final Random R = new Random(77);
    /** kavels die al bestaan; een nieuwe kavel blijft daar met zijn helling van af */
    static final java.util.List<int[]> BEZET = new java.util.ArrayList<>();

    final ServerLevel level;
    final int x0, z0, w, d;
    final Rotation draai;
    int y0;

    Kavel(ServerLevel level, int x0, int z0, int w, int d, Rotation draai) {
        this.level = level;
        this.x0 = x0;
        this.z0 = z0;
        this.w = w;
        this.d = d;
        this.draai = draai;
    }

    static BlockState blok(ServerLevel l, String s) {
        return CACHE.computeIfAbsent(s, k -> {
            try {
                return BlockStateParser.parseForBlock(l.registryAccess().lookupOrThrow(Registries.BLOCK), k, false).blockState();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new IllegalArgumentException("blok " + k, e);
            }
        });
    }

    BlockPos pos(int x, int y, int z) {
        int a, b;
        switch (draai) {
            case CLOCKWISE_90 -> { a = d - 1 - z; b = x; }
            case CLOCKWISE_180 -> { a = w - 1 - x; b = d - 1 - z; }
            case COUNTERCLOCKWISE_90 -> { a = z; b = w - 1 - x; }
            default -> { a = x; b = z; }
        }
        return new BlockPos(x0 + a, y0 + y, z0 + b);
    }

    Direction richting(Direction lokaal) { return draai.rotate(lokaal); }
    int breedte() { return draai == Rotation.NONE || draai == Rotation.CLOCKWISE_180 ? w : d; }
    int diepte() { return draai == Rotation.NONE || draai == Rotation.CLOCKWISE_180 ? d : w; }

    /** Bomen weg, terrein vlak, en rondom een natuurlijke helling. */
    Kavel vlak(int rand) {
        int B = breedte(), D = diepte();
        for (int x = -4; x < B + 4; x++) for (int z = -4; z < D + 4; z++) if (!bezet(x0 + x, z0 + z)) kap(level, x0 + x, z0 + z);
        int[] h = new int[B * D];
        for (int x = 0; x < B; x++) for (int z = 0; z < D; z++) h[x * D + z] = grond(level, x0 + x, z0 + z);
        Arrays.sort(h);
        y0 = h[h.length / 2];
        for (int x = -rand; x < B + rand; x++) {
            for (int z = -rand; z < D + rand; z++) {
                if (bezet(x0 + x, z0 + z)) continue;
                int ring = Math.max(Math.max(-x, x - B + 1), Math.max(-z, z - D + 1));
                int nu = grond(level, x0 + x, z0 + z), wil = ring <= 1 ? y0 : Math.max(y0 - ring + 1, Math.min(y0 + ring - 1, nu));
                hoogte(level, x0 + x, z0 + z, nu, wil);
            }
        }
        BEZET.add(new int[] {x0, z0, x0 + B - 1, z0 + D - 1});
        return this;
    }

    private static boolean bezet(int x, int z) {
        for (int[] g : BEZET) if (x >= g[0] && x <= g[2] && z >= g[1] && z <= g[3]) return true;
        return false;
    }

    static int grond(ServerLevel l, int x, int z) {
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        while (y > l.getMinY() && (l.getBlockState(new BlockPos(x, y, z)).is(BlockTags.LOGS) || l.getBlockState(new BlockPos(x, y, z)).canBeReplaced())
                && l.getFluidState(new BlockPos(x, y, z)).isEmpty()) y--;
        return y;
    }

    private static void hoogte(ServerLevel l, int x, int z, int nu, int wil) {
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        for (int y = Math.max(nu, wil) + 12; y > wil; y--) {
            b.set(x, y, z);
            if (!l.getBlockState(b).isAir()) l.setBlock(b, Blocks.AIR.defaultBlockState(), STIL);
        }
        for (int y = wil; y > wil - 14; y--) {
            b.set(x, y, z);
            boolean top = y == wil;
            if (!top && y <= nu && l.getBlockState(b).isCollisionShapeFullBlock(l, b)) break;
            if (top || !l.getBlockState(b).isCollisionShapeFullBlock(l, b)) l.setBlock(b, (top ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), STIL);
        }
    }

    static void kap(ServerLevel l, int x, int z) {
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        for (int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y > l.getMinY(); y--) {
            b.set(x, y, z);
            BlockState s = l.getBlockState(b);
            if (s.isAir()) continue;
            if (!s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !(s.canBeReplaced() && s.getFluidState().isEmpty()) && s.isCollisionShapeFullBlock(l, b)) break;
            if (!s.getFluidState().isEmpty()) break;
            l.setBlock(b, Blocks.AIR.defaultBlockState(), STIL);
        }
    }

    static void zet(ServerLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, STIL);
        GEZET.put(p.immutable(), s);
    }

    /** Eén blok, bijvoorbeeld "oak_stairs[facing=south]". Meerdere namen met | = willekeurig. */
    Kavel b(int x, int y, int z, String s) {
        if (s.indexOf('|') >= 0) {
            String[] k = s.split("\\|");
            s = k[R.nextInt(k.length)];
        }
        zet(level, pos(x, y, z), blok(level, s).rotate(draai));
        return this;
    }

    Kavel vul(int x1, int y1, int z1, int x2, int y2, int z2, String s) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) b(x, y, z, s);
        return this;
    }

    /** Vier muren zonder vloer en dak. */
    Kavel muren(int x1, int y1, int z1, int x2, int y2, int z2, String s) {
        vul(x1, y1, z1, x2, y2, z1, s);
        vul(x1, y1, z2, x2, y2, z2, s);
        vul(x1, y1, z1, x1, y2, z2, s);
        return vul(x2, y1, z1, x2, y2, z2, s);
    }

    Kavel hoeken(int x1, int y1, int z1, int x2, int y2, int z2, String s) {
        for (int[] c : new int[][] {{x1, z1}, {x1, z2}, {x2, z1}, {x2, z2}}) vul(c[0], y1, c[1], c[0], y2, c[1], s);
        return this;
    }

    /** Zadeldak met de nok langs x. */
    Kavel zadeldak(int x1, int x2, int z1, int z2, int y, String hout, String gevel) {
        for (int i = 0; z1 + i <= z2 - i; i++) {
            int a = z1 + i, c = z2 - i;
            for (int x = x1; x <= x2; x++) {
                if (a == c) b(x, y + i, a, hout + "_slab");
                else {
                    b(x, y + i, a, hout + "_stairs[facing=south]");
                    b(x, y + i, c, hout + "_stairs[facing=north]");
                }
            }
            if (c - a > 1) for (int x : new int[] {x1 + 1, x2 - 1}) vul(x, y + i, a + 1, x, y + i, c - 1, gevel);
        }
        return this;
    }

    Kavel deur(int x, int y, int z, String soort, String kijkt) {
        b(x, y, z, soort + "[facing=" + kijkt + ",half=lower]");
        return b(x, y + 1, z, soort + "[facing=" + kijkt + ",half=upper]");
    }

    /** voet op (x,z), hoofd één blok in de kijkrichting */
    Kavel bed(int x, int y, int z, String kleur, Direction kijkt) {
        b(x, y, z, kleur + "_bed[part=foot,facing=" + kijkt.getName() + "]");
        return b(x + kijkt.getStepX(), y, z + kijkt.getStepZ(), kleur + "_bed[part=head,facing=" + kijkt.getName() + "]");
    }

    /** "oak_log 40", "iron_pickaxe:180" (gebruikt), "paper 1 'briefje'" */
    static ItemStack spul(String s) {
        String naam = null;
        int q = s.indexOf('\'');
        if (q >= 0) {
            naam = s.substring(q + 1, s.lastIndexOf('\''));
            s = s.substring(0, q).trim();
        }
        String[] k = s.split(" ");
        String[] id = k[0].split(":");
        ItemStack st = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id[0])), k.length > 1 ? Integer.parseInt(k[1]) : 1);
        if (st.isEmpty()) throw new IllegalArgumentException("item " + s);
        if (id.length > 1) st.setDamageValue(Integer.parseInt(id[1]));
        if (naam != null) st.set(DataComponents.CUSTOM_NAME, Component.literal(naam));
        return st;
    }

    Kavel inhoud(int x, int y, int z, String... spullen) {
        if (level.getBlockEntity(pos(x, y, z)) instanceof Container c) {
            for (String s : spullen) {
                int slot = R.nextInt(c.getContainerSize());
                for (int i = 0; i < c.getContainerSize() && !c.getItem(slot).isEmpty(); i++) slot = (slot + 1) % c.getContainerSize();
                c.setItem(slot, spul(s));
            }
        } else {
            LogUtils.getLogger().warn("schilderij2: geen kist op {}", pos(x, y, z));
        }
        return this;
    }

    Kavel kist(int x, int y, int z, String kijkt, String... spullen) {
        b(x, y, z, "chest[facing=" + kijkt + "]");
        return inhoud(x, y, z, spullen);
    }

    /** Dubbele kist; het tweede deel komt rechts als je ervoor staat te kijken. */
    Kavel dubbel(int x, int y, int z, Direction kijkt, String... spullen) {
        Direction kant = kijkt.getCounterClockWise();
        b(x, y, z, "chest[facing=" + kijkt.getName() + ",type=right]");
        b(x + kant.getStepX(), y, z + kant.getStepZ(), "chest[facing=" + kijkt.getName() + ",type=left]");
        int half = (spullen.length + 1) / 2;
        inhoud(x, y, z, Arrays.copyOfRange(spullen, 0, half));
        return inhoud(x + kant.getStepX(), y, z + kant.getStepZ(), Arrays.copyOfRange(spullen, half, spullen.length));
    }

    Kavel bord(int x, int y, int z, String soort, String tekst) {
        b(x, y, z, soort);
        schrijf(level, pos(x, y, z), tekst);
        return this;
    }

    static void schrijfBord(ServerLevel level, BlockPos at, String soort, String tekst) {
        level.setBlock(at, blok(level, soort), STIL);
        schrijf(level, at, tekst);
    }

    /** lichte, leesbare letters voor op donker hout */
    static void schrijfWit(ServerLevel level, BlockPos at, String tekst) {
        schrijf(level, at, tekst);
        if (level.getBlockEntity(at) instanceof SignBlockEntity s) s.updateText(t -> t.setColor(net.minecraft.world.item.DyeColor.WHITE).setHasGlowingText(true), true);
    }

    static void schrijf(ServerLevel level, BlockPos at, String tekst) {
        String[] r = tekst.split("\\|", -1);
        int start = r.length <= 2 ? 1 : 0;
        if (level.getBlockEntity(at) instanceof SignBlockEntity s) {
            s.updateText(t -> {
                for (int i = 0; i < 4; i++) t = t.setMessage(i, Component.literal(i - start >= 0 && i - start < r.length ? r[i - start] : ""));
                return t;
            }, true);
        }
    }

    Kavel dier(int x, int y, int z, EntityType<? extends Mob> soort, int aantal) {
        for (int i = 0; i < aantal; i++) {
            Mob m = soort.create(level, EntitySpawnReason.STRUCTURE);
            if (m == null) continue;
            BlockPos b = pos(x, y, z);
            m.snapTo(b.getX() + 0.3 + R.nextDouble() * 0.4, b.getY(), b.getZ() + 0.3 + R.nextDouble() * 0.4, R.nextInt(360), 0F);
            m.setPersistenceRequired();
            level.addFreshEntity(m);
        }
        return this;
    }

    /** Hekken, ramen, trappen en muurtjes laten aansluiten. Geeft terug hoeveel blokken geen steun hadden. */
    static int aansluiten(ServerLevel l) {
        int los = 0;
        for (int ronde = 0; ronde < 2; ronde++) {
            for (var e : GEZET.entrySet()) {
                BlockPos p = e.getKey();
                BlockState nu = l.getBlockState(p);
                if (nu.isAir() || !nu.getFluidState().isEmpty()) continue;
                BlockState n = Block.updateFromNeighbourShapes(nu, l, p);
                if (n == nu) continue;
                if (n.isAir()) {
                    los++;
                    LogUtils.getLogger().info("schilderij2: {} zonder steun op {}", nu, p.toShortString());
                }
                l.setBlock(p, n, STIL);
            }
        }
        GEZET.clear();
        return los;
    }
}

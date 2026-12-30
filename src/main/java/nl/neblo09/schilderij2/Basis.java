package nl.neblo09.schilderij2;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Bouwt de survivalbasis van Bram en Noor, alsof er maanden gespeeld is. */
final class Basis {
    private static final Set<ResourceKey<Biome>> FIJN = Set.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.FLOWER_FOREST);

    private final ServerLevel l;
    private final BlockPos c;

    private Basis(ServerLevel l, BlockPos c) {
        this.l = l;
        this.c = c;
    }

    // ---------------- een mooie vlakke plek zoeken ----------------
    static BlockPos zoekPlek(ServerLevel l) {
        var gen = l.getChunkSource().getGenerator();
        var rs = l.getChunkSource().randomState();
        BlockPos start = l.getRespawnData().pos();
        List<double[]> kandidaten = new ArrayList<>();
        int goed = 0;
        for (int ring = 0; ring <= 14 && goed < 3; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int j = -ring; j <= ring; j++) {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
                    int x = start.getX() + i * 80, z = start.getZ() + j * 80;
                    int min = 999, max = -999;
                    boolean nat = false;
                    for (int a = -3; a <= 3 && !nat; a++) {
                        for (int b = -3; b <= 3 && !nat; b++) {
                            int h = gen.getBaseHeight(x + a * 14, z + b * 14, Heightmap.Types.OCEAN_FLOOR_WG, l, rs);
                            min = Math.min(min, h);
                            max = Math.max(max, h);
                            nat = h <= l.getSeaLevel() || max - min > 26;
                        }
                    }
                    if (nat) continue;
                    boolean fijn = l.getUncachedNoiseBiome(x >> 2, max >> 2, z >> 2).unwrapKey().map(FIJN::contains).orElse(false);
                    double score = (max - min) + (fijn ? 0 : 12) + ring * 0.5;
                    if (score < 10) goed++;
                    kandidaten.add(new double[] {score, x, z});
                }
            }
        }
        kandidaten.sort(java.util.Comparator.comparingDouble(k -> k[0]));
        for (double[] k : kandidaten.subList(0, Math.min(5, kandidaten.size()))) {
            BlockPos p = new BlockPos((int) k[1], 0, (int) k[2]);
            if (laad(l, p)) {
                LogUtils.getLogger().info("schilderij2: plek {} score {}", p.toShortString(), k[0]);
                return p;
            }
        }
        BlockPos p = kandidaten.isEmpty() ? start : new BlockPos((int) kandidaten.get(0)[1], 0, (int) kandidaten.get(0)[2]);
        laad(l, p);
        return p;
    }

    /** false als er al een village staat */
    static boolean laad(ServerLevel l, BlockPos p) {
        var reg = l.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        boolean vrij = true;
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                var chunk = l.getChunk((p.getX() >> 4) + x, (p.getZ() >> 4) + z);
                for (var e : chunk.getAllStarts().entrySet()) {
                    if (e.getValue().isValid() && reg.wrapAsHolder(e.getKey()).is(StructureTags.VILLAGE)) vrij = false;
                }
                if (!vrij) return false;
            }
        }
        return true;
    }

    static BlockPos bouw(ServerLevel l) {
        long t = System.currentTimeMillis();
        BlockPos p = zoekPlek(l);
        Kavel.GEZET.clear();
        Kavel.BEZET.clear();
        Basis b = new Basis(l, p);
        b.alles();
        int los = Kavel.aansluiten(l);
        LogUtils.getLogger().info("schilderij2: basis klaar in {} ms, {} blokken zonder steun", System.currentTimeMillis() - t, los);
        return new BlockPos(p.getX(), Kavel.grond(l, p.getX(), p.getZ() - 34) + 1, p.getZ() - 34);
    }

    private Kavel k(int x, int z, int w, int d, Rotation r) {
        return new Kavel(l, c.getX() + x, c.getZ() + z, w, d, r).vlak(4);
    }

    private void plek(String naam, Kavel k, int x, int y, int z, Direction kijkt) {
        Verhaal.PLEKKEN.put(naam, new Verhaal.Plek(k.pos(x, y, z), k.richting(kijkt)));
    }

    private void gebouw(Kavel k) {
        Verhaal.GEBOUWEN.add(new int[] {k.x0, k.z0, k.x0 + k.breedte() - 1, k.z0 + k.diepte() - 1});
    }

    private void alles() {
        plein();
        huisBram();
        huisNoor();
        opslag();
        smelterij();
        betover();
        akkers();
        weiden();
        ijzerfarm();
        mijn();
        portaal();
        toren();
        bouwplaats();
        boomkwekerij();
        graven();
        paden();
        rommel();
        String[][] gewoon = {{"tekst", "minecraft:donkey_kong"}, {"deur", "minecraft:backyard"}, {"groep", "minecraft:earth"}, {"hand", "minecraft:wind"}, {"basis", "minecraft:donkey_kong"},
                {"dichtbij", "minecraft:owlemons"}, {"bos", "minecraft:lowmist"}, {"jij", "minecraft:sunflowers"}, {"ogen", "minecraft:humble"}};
        for (String[] g : gewoon) {
            Verhaal.Plek p = Verhaal.PLEKKEN.get(g[0]);
            Verhaal.OPHANGEN.add(new String[] {g[1], "gewoon", p.kijkt().getName(), p.pos().getX() + "", p.pos().getY() + "", p.pos().getZ() + ""});
        }
    }

    // ---------------- plein ----------------
    private void plein() {
        Kavel k = k(-5, -5, 11, 11, Rotation.NONE);
        for (int x = 0; x < 11; x++) for (int z = 0; z < 11; z++) if (Math.hypot(x - 5, z - 5) < 5.4) k.b(x, 0, z, "gravel|gravel|cobblestone|dirt_path|dirt_path|andesite|coarse_dirt");
        k.muren(3, 1, 3, 7, 1, 7, "cobblestone_wall|cobblestone_wall|mossy_cobblestone_wall").vul(4, 0, 4, 6, 0, 6, "water").vul(4, -1, 4, 6, -1, 6, "cobblestone");
        k.vul(4, 1, 4, 6, 1, 6, "air").b(5, 0, 5, "cobblestone").b(5, 1, 5, "cobblestone_wall").b(5, 2, 5, "cobblestone_wall").b(5, 3, 5, "lantern");
        k.hoeken(3, 2, 3, 7, 3, 7, "oak_fence");
        k.vul(3, 4, 3, 7, 4, 7, "spruce_slab").vul(4, 4, 4, 6, 4, 6, "spruce_planks");
        k.b(1, 1, 4, "oak_stairs[facing=west]").b(1, 1, 6, "oak_stairs[facing=west]").b(9, 1, 5, "oak_stairs[facing=east]");
        k.b(8, 1, 1, "crafting_table").b(2, 1, 1, "composter").bord(5, 1, 0, "oak_sign[rotation=8]", "WELKOM|bram & noor|dag 412");
        k.bord(3, 1, 9, "spruce_sign[rotation=8]", "TO DO|- dak noor|- creepergat|- schapen!!");
        k.b(1, 1, 9, "torch").b(9, 1, 9, "torch").b(0, 1, 2, "torch");
    }

    // ---------------- huis van Bram: rood dak, veel schilderijen ----------------
    private void huisBram() {
        Kavel k = k(-7, 13, 15, 13, Rotation.NONE);
        gebouw(k);
        k.vul(1, 0, 1, 13, 0, 11, "cobblestone").vul(2, 0, 2, 12, 0, 10, "spruce_planks|spruce_planks|spruce_planks|oak_planks");
        k.muren(1, 1, 1, 13, 1, 11, "cobblestone|cobblestone|cobblestone|mossy_cobblestone|stone_bricks").muren(1, 2, 1, 13, 4, 11, "oak_planks");
        k.vul(1, 5, 1, 13, 5, 11, "spruce_planks").hoeken(1, 1, 1, 13, 5, 11, "spruce_log");
        k.vul(1, 5, 1, 13, 5, 1, "spruce_log[axis=x]").vul(1, 5, 11, 13, 5, 11, "spruce_log[axis=x]").vul(5, 1, 1, 5, 4, 1, "spruce_log").vul(9, 1, 1, 9, 4, 1, "spruce_log");
        k.zadeldak(0, 14, 0, 12, 5, "mangrove", "oak_planks").b(1, 8, 6, "glass_pane").b(13, 8, 6, "glass_pane");
        k.deur(7, 1, 1, "spruce_door", "south").b(6, 3, 1, "oak_planks").b(7, 0, 0, "stone_brick_slab[type=top]").b(6, 3, 0, "wall_torch[facing=north]").b(8, 3, 0, "wall_torch[facing=north]");
        k.vul(3, 2, 1, 4, 3, 1, "glass_pane").vul(10, 2, 1, 11, 3, 1, "glass_pane").vul(1, 2, 3, 1, 3, 4, "glass_pane").vul(13, 2, 3, 13, 3, 4, "glass_pane");
        k.b(3, 1, 0, "oak_trapdoor[facing=north,half=top,open=true]").b(2, 1, 0, "barrel[facing=up]").b(11, 1, 0, "flower_pot").b(12, 1, 0, "potted_poppy").b(4, 1, 0, "potted_cornflower");
        // binnen
        k.b(2, 1, 2, "crafting_table").b(3, 1, 2, "furnace[facing=south]").b(4, 1, 2, "furnace[facing=south]").b(3, 2, 2, "air");
        k.inhoud(3, 1, 2, "coal 7").inhoud(4, 1, 2, "charcoal 3");
        k.bed(11, 1, 3, "red", Direction.NORTH).b(12, 1, 2, "barrel[facing=up]").b(12, 2, 2, "lantern").inhoud(12, 1, 2, "book 1 'dagboek (leeg)'", "compass", "clock", "cookie 5");
        k.dubbel(9, 1, 2, Direction.SOUTH, "bread 14", "cooked_beef 9", "iron_sword:140", "bow:200", "arrow 37", "torch 41", "oak_planks 23", "cobblestone 58", "string 6", "lead", "shears:90", "bucket", "leather_boots:20", "ender_pearl 3", "gold_ingot 5");
        k.vul(5, 1, 5, 9, 1, 8, "red_carpet").vul(6, 1, 6, 8, 1, 7, "white_carpet").b(7, 1, 6, "oak_fence").b(7, 2, 6, "oak_pressure_plate").b(6, 1, 6, "oak_stairs[facing=west]").b(8, 1, 6, "oak_stairs[facing=east]");
        k.b(2, 1, 10, "bookshelf").b(2, 2, 10, "bookshelf").b(2, 3, 10, "potted_azure_bluet").b(12, 1, 10, "bookshelf").b(12, 2, 10, "jukebox").b(12, 3, 10, "lantern");
        for (int x : new int[] {4, 10}) k.b(x, 4, 5, "lantern[hanging=true]");
        k.b(7, 4, 4, "lantern[hanging=true]");
        // zolder
        k.vul(2, 5, 5, 12, 5, 7, "spruce_planks").kist(3, 6, 6, "east", "white_wool 12", "painting 2", "flower_pot 3", "paper 1 'niet naar kijken'");
        // schilderijen: het grote op de achterwand is HET schilderij
        plek("thuis", k, 7, 3, 10, Direction.NORTH);
        hang(k, 7, 3, 10, Direction.NORTH, "samen", "samen");
        plek("bram", k, 2, 3, 7, Direction.EAST);
        hang(k, 2, 3, 7, Direction.EAST, "bram_0", "bram");
        hang(k, 12, 3, 7, Direction.WEST, "minecraft:match", "gewoon");
        hang(k, 12, 2, 5, Direction.WEST, "minecraft:kebab", "gewoon");
        hang(k, 12, 4, 5, Direction.WEST, "minecraft:alban", "gewoon");
        hang(k, 4, 3, 10, Direction.NORTH, "minecraft:wanderer", "gewoon");
        hang(k, 10, 3, 10, Direction.NORTH, "minecraft:sea", "gewoon");
        hang(k, 10, 2, 10, Direction.NORTH, "minecraft:pool", "gewoon");
        hang(k, 6, 4, 2, Direction.SOUTH, "minecraft:plant", "gewoon");
        plek("bramdeur", k, 7, 1, 1, Direction.NORTH);
        plek("brambuiten", k, 0, 3, 6, Direction.WEST);
    }

    private void hang(Kavel k, int x, int y, int z, Direction kijkt, String soort, String tag) {
        // pas na het aansluiten bestaat de muur echt; daarom via een lijst
        Verhaal.OPHANGEN.add(new String[] {soort, tag, k.richting(kijkt).getName(), k.pos(x, y, z).getX() + "", k.pos(x, y, z).getY() + "", k.pos(x, y, z).getZ() + ""});
    }

    // ---------------- huis van Noor: klein, steen en donker dak, half dicht ----------------
    private void huisNoor() {
        Kavel k = k(-33, -5, 12, 12, Rotation.CLOCKWISE_90);
        gebouw(k);
        k.vul(1, 0, 1, 10, 0, 10, "stone_bricks").vul(2, 0, 2, 9, 0, 9, "birch_planks").muren(1, 1, 1, 10, 4, 10, "cobblestone|stone_bricks|stone_bricks|cobblestone|andesite");
        k.vul(2, 1, 10, 9, 4, 10, "birch_planks").vul(1, 5, 1, 10, 5, 10, "birch_planks").hoeken(1, 1, 1, 10, 5, 10, "stripped_birch_log");
        k.zadeldak(0, 11, 0, 11, 5, "dark_oak", "birch_planks");
        // gat in het dak dat al weken gemaakt moet worden
        k.b(3, 6, 1, "air").b(4, 6, 1, "air").b(4, 7, 2, "air").b(3, 7, 2, "scaffolding[distance=0]");
        k.deur(5, 1, 1, "birch_door", "south").b(4, 3, 0, "wall_torch[facing=north]").vul(7, 2, 1, 8, 3, 1, "glass_pane").vul(10, 2, 4, 10, 3, 6, "glass_pane").vul(1, 2, 4, 1, 3, 5, "glass_pane");
        k.b(7, 1, 0, "sweet_berry_bush[age=2]").b(8, 1, 0, "sweet_berry_bush[age=3]").bord(3, 2, 0, "birch_wall_sign[facing=north]", "NOOR|eerst|kloppen!!");
        k.bed(9, 1, 3, "light_blue", Direction.NORTH).b(8, 1, 2, "loom").b(2, 1, 2, "crafting_table").b(2, 1, 3, "smoker[facing=east]").b(2, 1, 4, "blast_furnace[facing=east]").b(2, 1, 6, "cartography_table");
        k.kist(3, 1, 2, "south", "white_wool 21", "blue_dye 4", "lapis_lazuli 11", "potato 17", "baked_potato 6", "stone_axe:60", "paper 1 'bram hoort weer dingen'", "leather 5");
        k.kist(9, 1, 5, "west", "painting 3", "stick 28", "light_blue_wool 9", "gray_wool 14", "glass 11");
        k.vul(4, 1, 5, 7, 1, 7, "light_blue_carpet|light_blue_carpet|light_blue_carpet|white_carpet").b(4, 4, 5, "lantern[hanging=true]").b(7, 4, 7, "lantern[hanging=true]");
        k.b(2, 1, 9, "bookshelf").b(9, 1, 9, "potted_fern");
        plek("noor", k, 5, 3, 9, Direction.NORTH);
        hang(k, 5, 3, 9, Direction.NORTH, "minecraft:stage", "gewoon_noor");
        plek("ogen", k, 2, 3, 8, Direction.EAST);
        plek("noordeur", k, 5, 1, 1, Direction.NORTH);
    }

    // ---------------- grote opslag ----------------
    private void opslag() {
        Kavel k = k(15, -7, 17, 13, Rotation.COUNTERCLOCKWISE_90);
        gebouw(k);
        k.vul(1, 0, 1, 15, 0, 11, "cobblestone").vul(2, 0, 2, 14, 0, 10, "oak_planks|spruce_planks|oak_planks").muren(1, 1, 1, 15, 5, 11, "spruce_planks|spruce_planks|spruce_planks|spruce_planks|dark_oak_planks");
        k.vul(1, 6, 1, 15, 6, 11, "oak_planks").hoeken(1, 1, 1, 15, 6, 11, "oak_log");
        for (int z : new int[] {4, 8}) k.vul(1, 1, z, 1, 5, z, "oak_log").vul(15, 1, z, 15, 5, z, "oak_log");
        k.zadeldak(0, 16, 0, 12, 6, "cobblestone", "spruce_planks");
        k.vul(7, 1, 1, 9, 3, 1, "air").b(6, 4, 0, "lantern[hanging=false]").b(6, 3, 0, "spruce_trapdoor[facing=north,half=top]").b(6, 4, 0, "lantern").b(10, 3, 0, "spruce_trapdoor[facing=north,half=top]").b(10, 4, 0, "lantern");
        k.bord(8, 4, 0, "oak_wall_sign[facing=north]", "OPSLAG|netjes houden|aub (bram)");
        String[] namen = {"HOUT", "STEEN", "ERTS", "ETEN"}, namen2 = {"MOBS", "WOL", "REDSTONE", "TROEP"};
        String[][] in = {
                {"oak_log 64", "oak_log 64", "spruce_log 51", "oak_planks 64", "stick 33", "birch_log 22", "dark_oak_log 17", "oak_sapling 12", "spruce_planks 64"},
                {"cobblestone 64", "cobblestone 64", "cobblestone 64", "stone 64", "andesite 47", "diorite 60", "granite 31", "gravel 64", "deepslate 22"},
                {"raw_iron 23", "iron_ingot 44", "coal 64", "coal 38", "raw_gold 6", "redstone 57", "lapis_lazuli 29", "diamond 2", "raw_copper 64", "iron_nugget 8"},
                {"wheat 64", "bread 22", "carrot 41", "potato 37", "beetroot 9", "cooked_porkchop 12", "apple 7", "sugar_cane 30", "egg 11", "pumpkin 3"}};
        String[][] in2 = {
                {"rotten_flesh 48", "bone 35", "string 27", "gunpowder 19", "spider_eye 8", "arrow 60", "ender_pearl 5", "slime_ball 3"},
                {"white_wool 64", "white_wool 23", "gray_wool 12", "black_wool 18", "red_dye 6", "leather 14", "feather 21", "stick 40"},
                {"redstone_torch 14", "repeater 6", "piston 5", "hopper 2", "rail 48", "powered_rail 7", "lever 4", "observer 3", "comparator"},
                {"dirt 64", "sand 40", "flint 13", "wooden_pickaxe:40", "stone_sword:100", "golden_helmet:50", "kelp 5", "glass_bottle 3", "map", "iron_pickaxe:231"}};
        for (int i = 0; i < 4; i++) {
            int z = 3 + i * 2;
            k.dubbel(2, 1, z + 1, Direction.EAST, in[i]).b(2, 2, z, "oak_planks").b(2, 2, z + 1, "barrel[facing=east]").bord(2, 3, z, "oak_wall_sign[facing=east]", namen[i]);
            k.dubbel(14, 1, z, Direction.WEST, in2[i]).b(14, 2, z, "barrel[facing=west]").b(14, 2, z + 1, "oak_planks").bord(14, 3, z, "oak_wall_sign[facing=west]", namen2[i]);
        }
        k.b(7, 1, 6, "crafting_table").b(8, 1, 6, "crafting_table").b(9, 1, 6, "stonecutter[facing=north]").b(7, 1, 5, "anvil[facing=east]").b(9, 1, 5, "grindstone[face=floor,facing=north]");
        k.b(4, 5, 4, "lantern[hanging=true]").b(12, 5, 4, "lantern[hanging=true]").b(8, 5, 7, "lantern[hanging=true]").b(4, 5, 9, "lantern[hanging=true]").b(12, 5, 9, "lantern[hanging=true]");
        // de kist die je nodig hebt voor je galerij
        k.dubbel(4, 1, 10, Direction.NORTH, "painting 16 'van bram. blijf af'", "white_wool 48", "stick 64", "oak_planks 64", "oak_planks 64", "oak_log 48", "torch 32", "oak_door 3", "glass 24", "cooked_beef 16");
        k.bord(4, 2, 10, "oak_wall_sign[facing=north]", "SCHILDERIJEN|(niet meer|ophangen!!)");
        plek("tekst", k, 8, 3, 10, Direction.NORTH);
        plek("deur", k, 16, 3, 6, Direction.EAST);
    }

    private void smelterij() {
        Kavel k = k(17, 12, 11, 6, Rotation.CLOCKWISE_180);
        gebouw(k);
        k.vul(0, 0, 0, 10, 0, 5, "cobblestone|stone|cobblestone|gravel").vul(0, 1, 5, 10, 4, 5, "bricks|bricks|cobblestone|bricks").hoeken(0, 1, 0, 10, 4, 5, "spruce_log");
        k.vul(-0, 5, 0, 10, 5, 5, "spruce_slab").vul(3, 5, 4, 3, 8, 4, "bricks").b(3, 9, 4, "campfire[lit=true]");
        for (int x = 1; x <= 3; x++) k.b(x, 1, 4, "furnace[facing=north]").b(x, 2, 4, "furnace[facing=north" + (x == 2 ? ",lit=true]" : "]")).inhoud(x, 1, 4, "coal " + (3 + x * 4));
        k.b(3, 3, 4, "bricks").b(3, 4, 4, "bricks").b(9, 1, 4, "blast_furnace[facing=north]").b(9, 2, 4, "smoker[facing=north]").b(8, 1, 1, "cauldron").b(1, 1, 1, "lava_cauldron").b(2, 1, 1, "smithing_table");
        k.kist(9, 1, 2, "west", "iron_ingot 31", "charcoal 20", "raw_iron 12", "glass 40", "sand 22", "lava_bucket").b(4, 1, 1, "coal_block").b(4, 1, 2, "coal_block").b(4, 2, 1, "coal_block").b(6, 4, 2, "lantern[hanging=true]");
        plek("groep", k, 6, 3, 4, Direction.NORTH);
    }

    private void betover() {
        Kavel k = k(16, 20, 11, 11, Rotation.COUNTERCLOCKWISE_90);
        gebouw(k);
        k.vul(1, 0, 1, 9, 0, 9, "polished_andesite|stone_bricks").muren(1, 1, 1, 9, 4, 9, "dark_oak_planks").hoeken(1, 1, 1, 9, 5, 9, "dark_oak_log").vul(1, 5, 1, 9, 5, 9, "dark_oak_planks");
        k.zadeldak(0, 10, 0, 10, 5, "deepslate_tile", "dark_oak_planks").deur(5, 1, 1, "dark_oak_door", "south").b(4, 3, 0, "soul_wall_torch[facing=north]").b(6, 3, 0, "soul_wall_torch[facing=north]");
        k.vul(1, 2, 4, 1, 3, 6, "purple_stained_glass_pane").vul(9, 2, 4, 9, 3, 6, "purple_stained_glass_pane");
        k.b(5, 1, 5, "enchanting_table");
        for (int y = 1; y <= 2; y++) k.vul(3, y, 7, 7, y, 7, "bookshelf").vul(3, y, 4, 3, y, 6, "bookshelf").vul(7, y, 4, 7, y, 6, "bookshelf");
        k.b(3, 3, 7, "candle[candles=3,lit=true]").b(7, 3, 7, "candle[candles=2,lit=true]").b(5, 4, 5, "soul_lantern[hanging=true]").b(8, 1, 2, "anvil[facing=west]").b(2, 1, 2, "lectern[facing=south]");
        k.kist(2, 1, 8, "north", "lapis_lazuli 33", "book 6", "experience_bottle 4", "diamond_pickaxe:900", "paper 1 'hij kan niet tegen lege muren'");
        plek("hand", k, 5, 3, 8, Direction.NORTH);
        k.vul(4, 3, 7, 6, 3, 7, "air");
    }

    private void akkers() {
        String[][] gewas = {{"wheat[age=7]|wheat[age=7]|wheat[age=5]|wheat[age=3]", "carrots[age=7]|carrots[age=4]|carrots[age=7]"}, {"potatoes[age=7]|potatoes[age=6]", "wheat[age=7]|wheat[age=2]|wheat[age=7]"}, {"beetroots[age=3]|beetroots[age=1]", "carrots[age=7]|carrots[age=2]"}};
        for (int i = 0; i < 2; i++) {
            Kavel k = k(-33 + i * 12, 13 + i, 11, 11, Rotation.NONE);
            k.muren(0, 1, 0, 10, 1, 10, "oak_fence").b(5, 1, 0, "oak_fence_gate[facing=north]");
            for (int x = 1; x < 10; x++) for (int z = 1; z < 10; z++) {
                boolean water = x == 5 && z == 5;
                k.b(x, 0, z, water ? "water" : "farmland[moisture=7]");
                if (!water && Kavel.R.nextInt(14) > 0) k.b(x, 1, z, gewas[(x + i) % 3 == 0 ? 2 : i][z > 5 ? 1 : 0]);
            }
            k.b(5, -1, 5, "dirt").b(5, 1, 5, "lily_pad").b(0, 2, 0, "torch").b(10, 2, 0, "torch").b(0, 2, 10, "torch").b(10, 2, 10, "torch").b(3, 1, 11, "composter[level=4]").b(1, 1, 11, "hay_block").b(2, 1, 11, "hay_block");
        }
        // vogelverschrikker tussen de akkers
        Kavel k = k(-27, 26, 5, 3, Rotation.NONE);
        k.b(2, 1, 1, "oak_fence").b(2, 2, 1, "hay_block").b(1, 2, 1, "oak_fence").b(3, 2, 1, "oak_fence").b(2, 3, 1, "carved_pumpkin[facing=north]");
        k.bord(0, 1, 1, "oak_sign[rotation=8]", "NIET over de|akker rennen|(ja jij noor)");
        // suikerriet
        Kavel s = k(-34, 30, 12, 4, Rotation.NONE);
        s.vul(0, 0, 1, 11, 0, 1, "water").vul(0, -1, 0, 11, -1, 3, "dirt").vul(0, 0, 2, 11, 0, 2, "sand").b(0, 0, 0, "dirt");
        for (int x = 0; x < 12; x++) for (int y = 1; y <= 1 + Kavel.R.nextInt(3); y++) s.b(x, y, 2, "sugar_cane");
    }

    private void weiden() {
        List<EntityType<? extends net.minecraft.world.entity.Mob>> soorten = List.of(EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.PIG);
        String[] naam = {"KOEIEN", "SCHAPEN|(1 is weg)", "KIPPEN", "VARKENS"};
        for (int i = 0; i < 4; i++) {
            Kavel k = k(14 + (i % 2) * 9, -30 + (i / 2) * 9, 9, 9, Rotation.NONE);
            k.muren(0, 1, 0, 8, 1, 8, "spruce_fence").b(4, 1, 0, "spruce_fence_gate[facing=north]").b(0, 2, 0, "torch").b(8, 2, 8, "torch").b(6, 1, 6, "hay_block").b(2, 1, 6, "water_cauldron[level=3]");
            for (int j = 0; j < 14; j++) k.b(1 + Kavel.R.nextInt(7), 0, 1 + Kavel.R.nextInt(7), "coarse_dirt|dirt|rooted_dirt");
            k.bord(5, 2, 0, "oak_sign[rotation=8]", naam[i]).dier(4, 1, 3, soorten.get(i), i == 1 ? 3 : 4);
        }
    }

    // ---------------- ijzerfarm ----------------
    private void ijzerfarm() {
        Kavel k = k(36, 10, 13, 13, Rotation.COUNTERCLOCKWISE_90);
        gebouw(k);
        k.vul(1, 0, 1, 11, 0, 11, "stone_bricks|cobblestone|stone");
        k.hoeken(1, 1, 1, 11, 8, 11, "cobblestone");
        // opvang: golems vallen in het midden naar beneden op de lava
        k.vul(1, 8, 1, 11, 8, 11, "smooth_stone").muren(1, 9, 1, 11, 10, 11, "glass").vul(5, 8, 5, 7, 8, 7, "air");
        k.muren(4, 2, 4, 8, 7, 8, "glass").hoeken(4, 1, 4, 8, 7, 8, "stone_bricks").vul(5, 1, 5, 7, 1, 7, "hopper[facing=north]").vul(5, 4, 5, 7, 4, 7, "lava").vul(5, 3, 5, 7, 3, 7, "iron_trapdoor[half=top,facing=north]");
        k.kist(6, 1, 4, "north", "iron_ingot 64", "iron_ingot 64", "iron_ingot 19", "poppy 27").b(5, 1, 4, "stone_bricks").b(7, 1, 4, "stone_bricks").vul(4, 1, 5, 4, 1, 7, "stone_bricks").vul(8, 1, 5, 8, 1, 7, "stone_bricks").vul(5, 1, 8, 7, 1, 8, "stone_bricks");
        // villagers boven, met een zombie die ze bang houdt
        k.vul(2, 11, 2, 10, 11, 4, "smooth_stone").muren(2, 12, 2, 10, 13, 4, "glass").vul(2, 14, 2, 10, 14, 4, "smooth_stone_slab");
        for (int x : new int[] {3, 5, 7}) k.b(x, 12, 3, "air").b(x + 1, 12, 3, "oak_planks").b(x + 1, 13, 3, "glass").dier(x, 12, 3, EntityType.VILLAGER, 1);
        k.dier(9, 12, 3, EntityType.ZOMBIE, 1).b(9, 14, 3, "smooth_stone");
        for (int y = 1; y <= 13; y++) k.b(1, y, 0, "ladder[facing=north]");
        k.vul(1, 9, 1, 1, 13, 1, "cobblestone").b(3, 1, 1, "lever[face=floor]").bord(5, 1, 1, "oak_sign[rotation=8]", "IJZERFARM|bram z'n trots|NIKS SLOPEN").b(11, 1, 0, "torch").b(11, 9, 0, "stone_bricks").b(9, 1, 1, "crafting_table").b(10, 1, 1, "barrel[facing=up]");
        k.inhoud(10, 1, 1, "oak_sign 3", "glass 17", "smooth_stone 30", "bucket", "bread 5");
        // schuurtje naast de farm met een blinde muur
        k.vul(9, 1, 11, 5, 4, 11, "cobblestone|stone_bricks|cobblestone");
        plek("basis", k, 7, 3, 12, Direction.SOUTH);
    }

    // ---------------- mijn ----------------
    private void mijn() {
        Kavel k = k(-13, -31, 7, 7, Rotation.CLOCKWISE_180);
        gebouw(k);
        k.vul(1, 0, 1, 5, 0, 5, "cobblestone").hoeken(1, 1, 1, 5, 3, 5, "oak_log").vul(0, 4, 0, 6, 4, 6, "oak_slab").vul(1, 1, 5, 1, 3, 2, "oak_planks|cobblestone").vul(5, 1, 5, 5, 3, 2, "oak_planks|cobblestone");
        k.bord(3, 3, 0, "oak_hanging_sign[rotation=0]", "MIJN").b(1, 1, 0, "barrel[facing=up]").inhoud(1, 1, 0, "stone_pickaxe:80", "torch 12", "cobblestone 40").b(5, 1, 0, "cobblestone_wall").b(5, 2, 0, "torch");
        int diep = Math.min(30, k.y0 - l.getMinY() - 12);
        for (int i = 0; i < diep; i++) {
            int z = 3 + i;
            for (int x = 1; x <= 5; x++) for (int y = -i - 2; y <= -i + 3; y++) if (z > 5 || y < 1) schil(k, x, y, z);
            k.vul(2, -i, z, 4, -i + 2, z, "air").b(3, -i - 1, z, "cobblestone_stairs[facing=north]").b(2, -i - 1, z, "cobblestone_stairs[facing=north]").b(4, -i - 1, z, "cobblestone_stairs[facing=north]");
            if (i % 6 == 4) k.b(2, -i + 1, z, "wall_torch[facing=east]");
        }
        int y = -diep, z0 = 3 + diep, lang = 30;
        for (int z = z0; z <= z0 + lang + 1; z++) {
            for (int x = 1; x <= 5; x++) for (int h = y - 1; h <= y + 3; h++) schil(k, x, h, z);
            if (z <= z0 + lang) {
                k.vul(2, y, z, 4, y + 2, z, "air");
                if (z < z0 + lang - 4) k.b(3, y, z, "rail[shape=north_south]");
                if ((z - z0) % 7 == 3) k.b(2, y, z, "oak_fence").b(2, y + 1, z, "oak_fence").b(4, y, z, "oak_fence").b(4, y + 1, z, "oak_fence").vul(2, y + 2, z, 4, y + 2, z, "oak_planks");
                else if ((z - z0) % 7 == 0 && z < z0 + lang - 5) k.b(4, y + 1, z, "wall_torch[facing=west]");
            }
        }
        k.vul(2, y - 1, z0 + lang + 1, 4, y + 3, z0 + lang + 1, "stone");
        for (int z = z0 + 5; z < z0 + lang - 6; z += 5) {
            for (int s : new int[] {-1, 1}) {
                int len = 5 + Kavel.R.nextInt(6);
                for (int i = 0; i <= len + 1; i++) {
                    int x = s < 0 ? 1 - i : 5 + i;
                    for (int a = -1; a <= 1; a++) for (int h = y - 1; h <= y + 2; h++) if (a != 0 || h < y || h > y + 1 || i == len + 1) schil(k, x, h, z + a);
                    if (i <= len) k.vul(x, y, z, x, y + 1, z, "air");
                    if (Kavel.R.nextInt(6) == 0) k.b(x, y + 2, z, "coal_ore|iron_ore|coal_ore|copper_ore|redstone_ore");
                }
                if (Kavel.R.nextInt(2) == 0) k.b(s < 0 ? -2 : 8, y, z, "torch");
            }
        }
        k.kist(2, y, z0 + 1, "east", "raw_iron 17", "coal 33", "cobbled_deepslate 40", "iron_pickaxe:210", "bread 3", "torch 9", "paper 1 'er hangt iets achterin'");
        k.b(4, y, z0 + 1, "furnace[facing=west]").b(4, y, z0 + 2, "crafting_table");
        k.b(3, y + 2, z0 + lang - 4, "lantern[hanging=true]");
        plek("dichtbij", k, 3, y + 1, z0 + lang, Direction.NORTH);
    }

    /** Wand van een tunnel: natuurlijke steen blijft, gaten worden dichtgezet. */
    private void schil(Kavel k, int x, int y, int z) {
        BlockPos p = k.pos(x, y, z);
        BlockState s = l.getBlockState(p);
        if (!s.isCollisionShapeFullBlock(l, p) || s.is(Blocks.GRAVEL) || s.is(Blocks.SAND) || !s.getFluidState().isEmpty()) k.b(x, y, z, "cobblestone|cobblestone|stone");
    }

    private void portaal() {
        Kavel k = k(-32, -29, 9, 7, Rotation.CLOCKWISE_90);
        k.vul(0, 0, 0, 8, 0, 6, "netherrack|cobblestone|stone_bricks|grass_block|netherrack|gravel|blackstone");
        k.vul(2, 1, 3, 5, 5, 3, "obsidian").vul(3, 2, 3, 4, 4, 3, "nether_portal[axis=x]").b(2, 5, 3, "crying_obsidian").b(1, 1, 3, "stone_brick_stairs[facing=east]").b(6, 1, 3, "stone_brick_stairs[facing=west]").b(1, 1, 4, "netherrack").b(7, 1, 2, "netherrack").b(7, 2, 2, "fire");
        k.kist(7, 1, 5, "north", "gold_ingot 9", "flint_and_steel:30", "netherrack 64", "quartz 26", "soul_sand 12", "golden_boots:40", "blaze_rod 2").bord(0, 1, 1, "oak_sign[rotation=8]", "goud aan!!|anders dood");
    }

    private void toren() {
        Kavel k = k(-15, 31, 7, 7, Rotation.CLOCKWISE_180);
        gebouw(k);
        k.vul(1, 0, 1, 5, 0, 5, "cobblestone").muren(1, 1, 1, 5, 12, 5, "cobblestone|cobblestone|stone_bricks|mossy_cobblestone|andesite").vul(2, 1, 2, 4, 12, 4, "air").hoeken(1, 1, 1, 5, 12, 5, "spruce_log");
        k.deur(3, 1, 1, "oak_door", "south").vul(0, 13, 0, 6, 13, 6, "spruce_planks").muren(0, 14, 0, 6, 14, 6, "spruce_fence").hoeken(0, 15, 0, 6, 16, 6, "spruce_fence").vul(-1, 17, -1, 7, 17, 7, "spruce_slab").b(3, 13, 4, "ladder[facing=north]");
        for (int y = 1; y <= 12; y++) k.b(3, y, 4, "ladder[facing=north]");
        k.b(3, 16, 3, "lantern[hanging=true]").b(3, 17, 3, "spruce_planks").b(5, 14, 5, "barrel[facing=up]").inhoud(5, 14, 5, "spyglass", "arrow 64", "bow:300", "paper 1 'hij stond bij de bomen. plat.'").b(1, 6, 3, "glass_pane").b(5, 9, 3, "glass_pane");
    }

    // ---------------- iets dat nooit af is gekomen ----------------
    private void bouwplaats() {
        Kavel k = k(2, 31, 13, 11, Rotation.CLOCKWISE_180);
        gebouw(k);
        k.vul(0, 0, 0, 12, 0, 10, "stone_bricks|stone_bricks|cobblestone|gravel|coarse_dirt").vul(0, 1, 10, 12, 5, 10, "stone_bricks|stone_bricks|stone_bricks|cracked_stone_bricks").vul(0, 1, 5, 0, 3, 10, "stone_bricks").vul(12, 1, 7, 12, 2, 10, "stone_bricks");
        k.vul(0, 1, 0, 0, 2, 0, "stone_bricks").vul(12, 1, 0, 12, 4, 0, "stone_bricks").b(5, 1, 3, "scaffolding[distance=0]").b(5, 2, 3, "scaffolding[distance=0]").b(5, 3, 3, "scaffolding[distance=0]").b(9, 1, 8, "scaffolding[distance=0]").b(9, 2, 8, "scaffolding[distance=0]");
        k.kist(2, 1, 2, "north", "stone_bricks 64", "stone_bricks 64", "stone_brick_stairs 22", "chiseled_stone_bricks 8", "paper 1 'galerij?? idee van hem'").b(3, 1, 2, "crafting_table").b(10, 1, 3, "stone").b(10, 1, 4, "stone").b(11, 1, 3, "stone").b(10, 2, 3, "stone").b(6, 1, 7, "torch");
        k.bord(6, 1, 0, "oak_sign[rotation=8]", "KASTEEL|coming soon|(al 200 dagen)");
        plek("jij", k, 6, 3, 9, Direction.NORTH);
    }

    private void boomkwekerij() {
        Kavel k = k(32, 28, 13, 13, Rotation.NONE);
        for (int x = 1; x < 12; x += 4) for (int z = 1; z < 12; z += 4) {
            int s = Kavel.R.nextInt(4);
            if (s == 0) k.b(x, 1, z, "oak_sapling|birch_sapling");
            else if (s == 1) k.b(x, 1, z, "oak_log");
            else boom(k, x, z, s == 2 ? "oak" : "birch");
            k.b(x + 1, 1, z + 1, "torch|short_grass|short_grass");
        }
        k.kist(0, 1, 0, "north", "bone_meal 30", "oak_sapling 9", "iron_axe:120", "apple 3").b(1, 1, 0, "oak_log[axis=x]").b(2, 1, 0, "oak_log[axis=x]").b(1, 2, 0, "oak_log[axis=x]");
        Kavel m = k(37, -4, 8, 4, Rotation.COUNTERCLOCKWISE_90); // afdak voor hout bij de kwekerij/ijzerfarm
        gebouw(m);
        m.vul(0, 1, 3, 7, 3, 3, "oak_planks|spruce_planks").vul(0, 4, 0, 7, 4, 3, "oak_slab").b(0, 1, 0, "oak_fence").b(0, 2, 0, "oak_fence").b(0, 3, 0, "oak_fence").b(7, 1, 0, "oak_fence").b(7, 2, 0, "oak_fence").b(7, 3, 0, "oak_fence");
        m.b(1, 1, 1, "oak_log[axis=x]").b(6, 1, 1, "spruce_log[axis=x]").b(3, 3, 1, "lantern[hanging=true]");
        plek("bos", m, 4, 2, 2, Direction.NORTH);
    }

    private void boom(Kavel k, int x, int z, String soort) {
        int h = 4 + Kavel.R.nextInt(2);
        for (int y = h - 1; y <= h + 2; y++) {
            int r = y > h ? 1 : 2;
            for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) if (Math.abs(a) + Math.abs(b) < 2 * r || Kavel.R.nextInt(3) == 0 && y <= h) k.b(x + a, y, z + b, soort + "_leaves[persistent=true]");
        }
        k.vul(x, 1, z, x, h + 1, z, soort + "_log");
    }

    private void graven() {
        Kavel k = k(-4, 45, 8, 5, Rotation.CLOCKWISE_180);
        String[] t = {"PLUISJE|kat|2021", "TOBBIE|viel in lava", "SCHAAP 4|gewoon weg|geen botten"};
        for (int i = 0; i < 3; i++) k.b(1 + i * 3, 0, 2, "coarse_dirt").b(1 + i * 3, 0, 1, "coarse_dirt").b(1 + i * 3, 1, 3, "mossy_cobblestone").bord(1 + i * 3, 1, 2, "oak_wall_sign[facing=north]", t[i]).b(1 + i * 3, 1, 1, "poppy|dandelion|cornflower");
    }

    // ---------------- paden en rommel ----------------
    private void pad(int x1, int z1, int x2, int z2) {
        double len = Math.hypot(x2 - x1, z2 - z1);
        for (double t = 0; t <= len; t += 0.5) {
            double f = t / len, zw = Math.sin(t * 0.35) * 0.9;
            double x = c.getX() + x1 + (x2 - x1) * f + zw * (z2 - z1) / len, z = c.getZ() + z1 + (z2 - z1) * f - zw * (x2 - x1) / len;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                if (Math.abs(a) + Math.abs(b) == 2 && Kavel.R.nextInt(3) > 0) continue;
                int px = (int) Math.floor(x) + a, pz = (int) Math.floor(z) + b, y = Kavel.grond(l, px, pz);
                BlockPos p = new BlockPos(px, y, pz);
                BlockState s = l.getBlockState(p);
                if (!s.is(Blocks.GRASS_BLOCK) && !s.is(Blocks.DIRT) && !s.is(Blocks.PODZOL) && !s.is(Blocks.SAND)) continue;
                if (!l.getBlockState(p.above()).isAir()) {
                    if (!l.getBlockState(p.above()).canBeReplaced()) continue;
                    l.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Kavel.STIL);
                }
                String[] k = {"dirt_path", "dirt_path", "dirt_path", "dirt_path", "gravel", "coarse_dirt", "cobblestone"};
                Kavel.zet(l, p, Kavel.blok(l, k[Kavel.R.nextInt(k.length)]));
            }
            if (Math.floor(t) == t && (int) t % 9 == 5) {
                int px = (int) Math.floor(x + 2.6 * (z2 - z1) / len), pz = (int) Math.floor(z - 2.6 * (x2 - x1) / len);
                BlockPos p = new BlockPos(px, Kavel.grond(l, px, pz) + 1, pz);
                if (l.getBlockState(p.below()).is(Blocks.GRASS_BLOCK) && l.getBlockState(p).canBeReplaced()) {
                    if (Kavel.R.nextInt(3) == 0) {
                        Kavel.zet(l, p, Kavel.blok(l, "oak_fence"));
                        Kavel.zet(l, p.above(), Kavel.blok(l, "lantern"));
                    } else Kavel.zet(l, p, Kavel.blok(l, "torch"));
                }
            }
        }
    }

    private void paden() {
        pad(0, -40, 0, -6);
        pad(0, 6, 0, 12);
        pad(-5, 1, -20, 1);
        pad(6, 0, 14, 0);
        pad(5, 5, 14, 24);
        pad(-6, 4, -20, 12);
        pad(-4, -6, -10, -23);
        pad(-10, -14, -22, -25);
        pad(4, -8, 13, -18);
        pad(10, 19, 27, 19);
        pad(27, 19, 35, 16);
        pad(9, 14, 9, 30);
        pad(-9, 20, -11, 30);
        pad(29, 17, 33, 27);
    }

    private void rommel() {
        // creepergat, half dichtgegooid
        int gx = c.getX() + 8, gz = c.getZ() - 14, gy = Kavel.grond(l, gx, gz);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -2; y <= 2; y++) {
            if (x * x + y * y * 2 + z * z > 9) continue;
            BlockPos p = new BlockPos(gx + x, gy + y, gz + z);
            l.setBlock(p, y < -1 || x < -1 && y < 0 ? Kavel.blok(l, "dirt") : Blocks.AIR.defaultBlockState(), Kavel.STIL);
        }
        // losse fakkels, afgezaagde bomen, vergeten blokken
        for (int i = 0; i < 90; i++) {
            int x = c.getX() - 44 + Kavel.R.nextInt(89), z = c.getZ() - 40 + Kavel.R.nextInt(84);
            boolean bezet = false;
            for (int[] g : Verhaal.GEBOUWEN) bezet |= x >= g[0] - 1 && x <= g[2] + 1 && z >= g[1] - 1 && z <= g[3] + 1;
            if (bezet) continue;
            BlockPos p = new BlockPos(x, Kavel.grond(l, x, z) + 1, z);
            if (!l.getBlockState(p.below()).is(Blocks.GRASS_BLOCK) || !l.getBlockState(p).canBeReplaced()) continue;
            String[] k = {"torch", "torch", "torch", "torch", "oak_log", "cobblestone", "dirt", "crafting_table"};
            Kavel.zet(l, p, Kavel.blok(l, k[Kavel.R.nextInt(i < 60 ? 4 : k.length)]));
        }
    }
}

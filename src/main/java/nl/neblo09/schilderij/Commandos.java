package nl.neblo09.schilderij;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;

/** /schilderij ... voor tijdens het opnemen (cheats aan). */
final class Commandos {
    static void register(RegisterCommandsEvent e) {
        List<String> eng = new ArrayList<>(List.of(Spook.NAMEN));
        eng.addAll(List.of(Doek.NAMEN));
        e.getDispatcher().register(Commands.literal("schilderij").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("status").executes(c -> zeg(c.getSource(), "Fase: " + Verhaal.NAMEN[Verhaal.fase] + ", vreemde schilderijen gezien: " + Verhaal.gezien.size()
                        + (Verhaal.fase == Verhaal.DOEK ? ", nog " + Math.max(0, (Doek.EXIT_NA - Verhaal.t) / 20) + " seconden tot de uitgang" : ""))))
                .then(Commands.literal("bouw").executes(c -> {
                    if (Verhaal.fase != Verhaal.UIT) return zeg(c.getSource(), "Er staat al een basis in deze wereld.");
                    zeg(c.getSource(), "Bouwen... dit duurt even.");
                    Verhaal.bouwen(c.getSource().getServer());
                    return zeg(c.getSource(), "Klaar.");
                }))
                .then(Commands.literal("basis").executes(c -> {
                    if (Verhaal.fase == Verhaal.UIT) return zeg(c.getSource(), "Er is hier geen basis. Maak een nieuwe wereld of doe /schilderij bouw.");
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.teleportTo(c.getSource().getServer().overworld(), Verhaal.spawn.getX() + 0.5, Verhaal.spawn.getY(), Verhaal.spawn.getZ() + 0.5, Set.of(), 0F, 0F, true);
                    return 1;
                }))
                .then(Commands.literal("verder").executes(c -> {
                    switch (Verhaal.fase) {
                        case Verhaal.AANKOMST -> Verhaal.naar(Verhaal.BUITEN);
                        case Verhaal.LEEG, Verhaal.WEGGEHAALD, Verhaal.RENT -> Verhaal.beginZoeken(c.getSource().getServer(), c.getSource().getServer().overworld());
                        case Verhaal.ZOEKEN -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Verhaal.gelezen = true;
                            p.getInventory().add(new ItemStack(Items.PAINTING, 16));
                            return zeg(c.getSource(), "Hang er " + Verhaal.NODIG + " op in je eigen huis (met dak) en wacht even binnen.");
                        }
                        case Verhaal.DOEK -> Verhaal.t = Math.max(Verhaal.t, Doek.EXIT_NA - 20);
                        default -> { return zeg(c.getSource(), "Dit stuk gaat vanzelf verder."); }
                    }
                    return zeg(c.getSource(), "Verder.");
                }))
                .then(Commands.literal("eng").then(Commands.argument("wat", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(eng, b)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String w = StringArgumentType.getString(c, "wat");
                    boolean ok = Verhaal.fase == Verhaal.DOEK ? Doek.doe(w, p.level(), p) : Spook.doe(w, p.level(), p);
                    return zeg(c.getSource(), ok ? "Gedaan." : "Dat kan hier nu niet.");
                }))));
    }

    private static int zeg(CommandSourceStack s, String tekst) {
        s.sendSuccess(() -> Component.literal(tekst), false);
        return 1;
    }
}

package nl.neblo09.schilderij2;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;

/** /schilderij2 ... voor tijdens het opnemen (cheats aan). */
final class Commandos {
    static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("schilderij2").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("status").executes(c -> zeg(c.getSource(), "Je bent bij: " + Verhaal.NAMEN[Verhaal.fase])))
                .then(Commands.literal("verder").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var s = c.getSource().getServer();
                    switch (Verhaal.fase) {
                        case Verhaal.GANG -> Verhaal.naarHuis(s, p);
                        case Verhaal.HUIS -> Verhaal.naarCel(s, p);
                        case Verhaal.CEL -> Verhaal.naarThuis(s, p);
                        default -> { return zeg(c.getSource(), "Er is geen volgend stuk."); }
                    }
                    return zeg(c.getSource(), "Verder.");
                })));
    }

    private static int zeg(CommandSourceStack s, String tekst) {
        s.sendSuccess(() -> Component.literal(tekst), false);
        return 1;
    }
}

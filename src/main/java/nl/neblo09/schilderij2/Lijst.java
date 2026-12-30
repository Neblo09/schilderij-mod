package nl.neblo09.schilderij2;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariant;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Alles met schilderijen. Schilderijen van de mod herken je aan een tag "s:naam". */
final class Lijst {
    static Holder<PaintingVariant> soort(ServerLevel l, String naam) {
        Identifier id = naam.contains(":") ? Identifier.parse(naam) : SchilderijMod.id(naam);
        return l.registryAccess().lookupOrThrow(Registries.PAINTING_VARIANT).getOrThrow(ResourceKey.create(Registries.PAINTING_VARIANT, id));
    }

    static void verander(Painting p, String naam) {
        if (p.level() instanceof ServerLevel l) p.setComponent(DataComponents.PAINTING_VARIANT, soort(l, naam));
    }

    static String maat(Painting p) {
        PaintingVariant v = p.getVariant().value();
        return v.width() + "x" + v.height();
    }

    static String naam(Painting p) {
        return p.getVariant().unwrapKey().map(k -> k.identifier().getPath()).orElse("");
    }

    /** at = een blok lucht tegen de muur (linksonder van het midden), kijkt = van de muur af. */
    static Painting hang(ServerLevel l, BlockPos at, Direction kijkt, String soort, String tag) {
        Painting p = new Painting(l, at, kijkt, soort(l, soort));
        p.addTag("s:" + tag);
        if (!p.survives()) return null;
        l.addFreshEntity(p);
        return p;
    }

    static boolean vanMod(Painting p) { return p.getTags().stream().anyMatch(t -> t.startsWith("s:")); }

    static String tag(Painting p) {
        return p.getTags().stream().filter(t -> t.startsWith("s:")).map(t -> t.substring(2)).findFirst().orElse("");
    }

    static List<Painting> rond(ServerLevel l, Vec3 at, double r) {
        return l.getEntitiesOfClass(Painting.class, new AABB(at, at).inflate(r));
    }

    static Painting zoek(ServerLevel l, Vec3 rond, double r, String tag) {
        for (Painting p : rond(l, rond, r)) if (p.getTags().contains("s:" + tag)) return p;
        return null;
    }

    static Vec3 midden(Painting p) { return p.getBoundingBox().getCenter(); }
}

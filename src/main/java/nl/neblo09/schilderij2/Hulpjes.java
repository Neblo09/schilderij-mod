package nl.neblo09.schilderij2;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class Hulpjes {
    static void klank(ServerLevel l, Vec3 at, SoundEvent s, float volume, float toon) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, toon);
    }

    static void effect(ServerPlayer p, Holder<MobEffect> e, int ticks, int sterk) {
        p.addEffect(new MobEffectInstance(e, ticks, sterk, false, false, false));
    }

    /** Tekst onderin beeld. */
    static void zin(ServerPlayer p, String tekst) {
        p.displayClientMessage(Component.literal(tekst).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
    }

    static float hoek(Vec3 van, Vec3 naar) {
        return (float) Math.toDegrees(Math.atan2(naar.z - van.z, naar.x - van.x)) - 90F;
    }

    static void draai(Mob m, Entity naar) {
        float y = hoek(m.position(), naar.position());
        m.setYRot(y);
        m.setYHeadRot(y);
        m.setYBodyRot(y);
    }

    static boolean kijktNaar(ServerPlayer p, Vec3 punt, double minDot) {
        return p.getViewVector(1F).dot(punt.subtract(p.getEyePosition()).normalize()) > minDot;
    }

    static boolean vrijZicht(ServerPlayer p, Vec3 punt) {
        return p.level().clip(new ClipContext(p.getEyePosition(), punt, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    static boolean ziet(ServerPlayer p, Entity e, double minDot) {
        return kijktNaar(p, e.getEyePosition(), minDot) && vrijZicht(p, e.getEyePosition());
    }

    static boolean staanbaar(ServerLevel l, BlockPos b) {
        return l.getBlockState(b.below()).isFaceSturdy(l, b.below(), Direction.UP)
                && l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getFluidState(b).isEmpty()
                && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty();
    }

    /** Rekent het licht opnieuw uit; na grootschalig bouwen klopt dat anders niet. */
    static void licht(ServerLevel l, int x1, int z1, int x2, int z2) {
        var motor = l.getChunkSource().getLightEngine();
        for (int x = x1 >> 4; x <= x2 >> 4; x++) for (int z = z1 >> 4; z <= z2 >> 4; z++) {
            var c = l.getChunk(x, z);
            motor.initializeLight(c, true).thenCompose(k -> motor.lightChunk(k, false));
        }
    }

    static BlockPos plek(ServerLevel l, double x, double y, double z) {
        BlockPos b = BlockPos.containing(x, y, z);
        if (l.getChunkSource().getChunkNow(b.getX() >> 4, b.getZ() >> 4) == null) return null;
        for (int d = 0; d < 9; d++) {
            if (staanbaar(l, b.above(d))) return b.above(d);
            if (staanbaar(l, b.below(d))) return b.below(d);
        }
        return null;
    }

    /** 0 = recht voor de speler, 180 = achter hem. */
    static BlockPos rond(ServerPlayer p, double hoek, double afstand) {
        Vec3 d = Vec3.directionFromRotation(0F, (float) (p.getYRot() + hoek));
        return plek(p.level(), p.getX() + d.x * afstand, p.getY(), p.getZ() + d.z * afstand);
    }

    static boolean dak(ServerLevel l, BlockPos b) {
        for (int i = 2; i < 12; i++) {
            var s = l.getBlockState(b.above(i)); // een boom is geen dak
            if (!s.is(net.minecraft.tags.BlockTags.LEAVES) && !s.is(net.minecraft.tags.BlockTags.LOGS) && !s.getCollisionShape(l, b.above(i)).isEmpty()) return true;
        }
        return false;
    }
}

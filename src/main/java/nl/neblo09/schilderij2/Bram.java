package nl.neblo09.schilderij2;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Bram: eerst een stilstaand schilderij, daarna loopt hij weer met je mee. */
public class Bram extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> VAST = SynchedEntityData.defineId(Bram.class, EntityDataSerializers.BOOLEAN);

    public Bram(EntityType<? extends Bram> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        getNavigation().setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 48);
    }

    static Bram maak(ServerLevel l, Vec3 at, float yaw, boolean vast) {
        Bram b = SchilderijMod.BRAM.get().create(l, EntitySpawnReason.EVENT);
        if (b == null) return null;
        b.snapTo(at.x, at.y, at.z, yaw, 0F);
        b.setYHeadRot(yaw);
        b.setYBodyRot(yaw);
        b.entityData.set(VAST, vast);
        b.setNoAi(vast);
        b.setNoGravity(vast);
        b.setCustomName(Component.literal("Bram"));
        b.setCustomNameVisible(!vast);
        l.addFreshEntity(b);
        return b;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(VAST, false);
    }

    public boolean vast() { return entityData.get(VAST); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    @Override
    protected void customServerAiStep(ServerLevel l) {
        super.customServerAiStep(l);
        Player p = l.getNearestPlayer(this, 40);
        if (p == null || p.isSpectator()) return;
        double d = distanceTo(p);
        if (d < 14) getLookControl().setLookAt(p, 30, 30);
        if (tickCount % 10 == 0) {
            if (d > 6) getNavigation().moveTo(p, d > 14 ? 1.5 : 1.05);
            else if (d < 4) getNavigation().stop();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel l, DamageSource s, float n) {
        return s.is(DamageTypes.GENERIC_KILL) && super.hurtServer(l, s, n);
    }

    @Override public boolean isPushable() { return !vast(); }
    @Override public void push(Entity e) { if (!vast()) super.push(e); }
}

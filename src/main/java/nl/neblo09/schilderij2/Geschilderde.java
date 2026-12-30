package nl.neblo09.schilderij2;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** De entiteit: van verf, zo plat als een schilderij. Het verhaal bestuurt hem, hij denkt zelf niet na. */
public class Geschilderde extends Mob {
    public static final int STIL = 0, RENT = 1, GRIJPT = 2, KRUIPT_UIT = 3, HUILT = 4;
    private static final EntityDataAccessor<Integer> HOUDING = SynchedEntityData.defineId(Geschilderde.class, EntityDataSerializers.INT);

    /** verdwijnt als je hem aankijkt */
    boolean schuw;
    int leeft = 20 * 60, gezien;
    double kijkhoek = 0.97;
    Runnable bijGezien;
    /** rechtdoor rennen: snelheid per tick, null = stil */
    Vec3 koers;
    boolean kijktNaarSpeler = true;

    public Geschilderde(EntityType<? extends Geschilderde> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attributes() { return Mob.createMobAttributes(); }

    static Geschilderde maak(ServerLevel level, Vec3 at, int houding) {
        Geschilderde g = SchilderijMod.GESCHILDERDE.get().create(level, EntitySpawnReason.EVENT);
        if (g == null) return null;
        ServerPlayer p = Verhaal.speler(level.getServer());
        float yaw = p == null ? 0 : Hulpjes.hoek(at, p.position());
        g.snapTo(at.x, at.y, at.z, yaw, 0F);
        g.setYHeadRot(yaw);
        g.setYBodyRot(yaw);
        g.houding(houding);
        level.addFreshEntity(g);
        return g;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(HOUDING, STIL);
    }

    public int houding() { return entityData.get(HOUDING); }
    void houding(int h) { entityData.set(HOUDING, h); }

    @Override public void travel(Vec3 v) { }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        ServerPlayer p = Verhaal.speler(level.getServer());
        if (p == null || p.level() != level || --leeft < 0) {
            discard();
            return;
        }
        if (kijktNaarSpeler) Hulpjes.draai(this, p);
        if (koers != null) setPos(position().add(koers));
        if (schuw && Hulpjes.ziet(p, this, kijkhoek) && ++gezien > 7) {
            Runnable r = bijGezien;
            weg(level);
            if (r != null) r.run();
        }
    }

    void weg(ServerLevel level) {
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SQUID_INK, getX(), getY() + 1.3, getZ(), 40, 0.25, 0.8, 0.25, 0.02);
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurtServer(level, source, amount);
        if (schuw) gezien = 99;
        return false;
    }

    @Override public boolean isPushable() { return false; }
    @Override public void push(Entity e) { }
    @Override protected void pushEntities() { }
}

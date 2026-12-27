package com.example.coupmod;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SoldierEntity extends PathfinderMob implements RangedAttackMob {
    public static final int GUARD = 0, MINE = 1, RAIDER = 2, ALLY = 3, NEUTRAL = 4;
    private static final EntityDataAccessor<Integer> SIDE =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);

    public UUID boss; // игрок, за которого или против которого воюет
    public int village, gen, kind;
    public static final String[] KINDS = {"Стрелок", "Снайпер", "Пулемётчик", "Медик", "Гранатомётчик"};
    private Goal attackGoal;
    private int reload;

    public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.ARMOR, 4);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SIDE, NEUTRAL);
    }

    public int side() { return entityData.get(SIDE); }
    private boolean friendly() { return side() == MINE || side() == ALLY; }
    private boolean hostile() { return side() == GUARD || side() == RAIDER; }

    public void setup(int side, UUID boss, int village, int gen, int kind) {
        this.kind = kind;
        entityData.set(SIDE, side);
        this.boss = boss;
        this.village = village;
        this.gen = gen;
        arm();
        setCustomName(net.minecraft.network.chat.Component.literal(KINDS[kind]));
        setDropChance(EquipmentSlot.MAINHAND, 0f);
        setPersistenceRequired();
    }

    private void arm() {
        var weapon = switch (kind) {
            case 1 -> CoupMod.SNIPER;
            case 2 -> CoupMod.MACHINE_GUN;
            case 3 -> CoupMod.MEDKIT;
            case 4 -> CoupMod.ROCKET;
            default -> CoupMod.RIFLE;
        };
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon.get()));
        if (attackGoal != null) goalSelector.removeGoal(attackGoal);
        attackGoal = new RangedAttackGoal(this, 1.0, kind == 1 ? 50 : kind == 2 ? 6 : kind == 4 ? 70 : 20,
                kind == 1 ? 32f : 18f);
        goalSelector.addGoal(2, attackGoal);
    }

    public boolean isFriendOf(Player p) { return friendly() && p.getUUID().equals(boss); }

    private boolean isEnemy(LivingEntity e) {
        if (e instanceof SoldierEntity s)
            return boss != null && boss.equals(s.boss) && (friendly() && s.hostile() || hostile() && s.friendly());
        if (e instanceof Player p) return hostile() && p.getUUID().equals(boss);
        return !hostile() && e instanceof Enemy && !(e instanceof Creeper);
    }

    @Override
    public boolean canAttack(LivingEntity target) { return isEnemy(target) && super.canAttack(target); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new FollowBoss());
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::isEnemy));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(level() instanceof ServerLevel level) || !hasLineOfSight(target)) return;
        Vec3 from = getEyePosition();
        Vec3 step = target.getEyePosition().subtract(from);
        for (int i = 2; i < 20; i++) {
            Vec3 at = from.add(step.scale(i / 20.0));
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 1f, kind == 1 ? 0.5f : 0.7f);
        if (kind == 4) {
            level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 1, target.getZ(), 3, 1, 0.5, 1, 0);
            target.playSound(SoundEvents.GENERIC_EXPLODE, 1f, 1f);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3), this::isEnemy))
                e.hurt(level.damageSources().mobAttack(this), 8f);
            return;
        }
        float damage = kind == 1 ? 10f : kind == 2 ? 2.5f : kind == 3 ? 2f : 4f;
        if (random.nextFloat() < (kind == 1 ? 0.9f : 0.75f)) {
            target.invulnerableTime = 0;
            target.hurt(level.damageSources().mobAttack(this), damage);
        }
    }

    /** Медик лечит своих рядом. */
    private void heal(ServerLevel level) {
        for (SoldierEntity s : level.getEntitiesOfClass(SoldierEntity.class, getBoundingBox().inflate(10)))
            if (s.side() == side() && java.util.Objects.equals(s.boss, boss)) s.heal(4);
        Player p = boss == null || !friendly() ? null : level.getPlayerByUUID(boss);
        if (p != null && p.distanceToSqr(this) < 100) p.heal(2);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // убираем старые копии после сбора армии
        if (!(level() instanceof ServerLevel l)) return;
        setAggressive(getTarget() != null); // поднимает оружие
        if (kind == 3 && tickCount % 60 == 0) heal(l);
        if (tickCount % 20 != 0 || side() != MINE || boss == null) return;
        VillageData data = VillageData.get(l.getServer());
        if (village == 0) {
            if (data.player(boss).gen != gen) discard();
        } else {
            Village home = data.byId(village);
            if (home == null || !boss.equals(home.owner)) discard();
            else restrictTo(home.center, 32);
        }
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("Side", side());
        t.putInt("Village", village);
        t.putInt("Gen", gen);
        t.putInt("Kind", kind);
        if (boss != null) t.putUUID("Boss", boss);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(SIDE, t.getInt("Side"));
        village = t.getInt("Village");
        gen = t.getInt("Gen");
        kind = t.getInt("Kind");
        arm();
        if (t.hasUUID("Boss")) boss = t.getUUID("Boss");
    }

    private class FollowBoss extends Goal {
        FollowBoss() { setFlags(EnumSet.of(Goal.Flag.MOVE)); }

        private Player bossPlayer() { return boss == null ? null : level().getPlayerByUUID(boss); }

        @Override
        public boolean canUse() {
            Player p = bossPlayer();
            if (side() != MINE || village != 0 || p == null || !(level() instanceof ServerLevel l)) return false;
            return VillageData.get(l.getServer()).player(boss).follow && distanceToSqr(p) > 36;
        }

        @Override
        public void tick() {
            Player p = bossPlayer();
            if (p == null) return;
            if (distanceToSqr(p) > 24 * 24 && p.onGround()) teleportTo(p.getX(), p.getY(), p.getZ());
            else getNavigation().moveTo(p, 1.2);
        }
    }
}

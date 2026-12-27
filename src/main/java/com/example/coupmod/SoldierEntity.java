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
    public int village, gen;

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

    public void setup(int side, UUID boss, int village, int gen) {
        entityData.set(SIDE, side);
        this.boss = boss;
        this.village = village;
        this.gen = gen;
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(CoupMod.RIFLE.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0f);
        setPersistenceRequired();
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
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 20, 18f));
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
        playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 1f, 0.7f);
        if (random.nextFloat() < 0.75f) target.hurt(level.damageSources().mobAttack(this), 4f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // убираем старые копии после сбора армии
        if (!(level() instanceof ServerLevel l)) return;
        setAggressive(getTarget() != null); // поднимает оружие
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
        if (boss != null) t.putUUID("Boss", boss);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(SIDE, t.getInt("Side"));
        village = t.getInt("Village");
        gen = t.getInt("Gen");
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

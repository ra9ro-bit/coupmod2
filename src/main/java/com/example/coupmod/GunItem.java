package com.example.coupmod;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class GunItem extends Item {
    private final float damage;
    private final int cooldown, pellets, range;
    private final double spread;
    private final boolean rocket;

    public GunItem(float damage, int cooldown, int pellets, double spread, int range, boolean rocket) {
        super(new Item.Properties().stacksTo(1));
        this.damage = damage;
        this.cooldown = cooldown;
        this.pellets = pellets;
        this.spread = spread;
        this.range = range;
        this.rocket = rocket;
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(
                    net.minecraft.world.entity.LivingEntity e, InteractionHand hand, ItemStack stack) {
                return net.minecraft.client.model.HumanoidModel.ArmPose.BOW_AND_ARROW;
            }
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            player.getCooldowns().addCooldown(this, cooldown);
            level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1f, 0.6f);
            for (int i = 0; i < pellets; i++) shoot(server, player);
        }
        return InteractionResultHolder.consume(stack);
    }

    private void shoot(ServerLevel level, Player player) {
        Vec3 dir = player.getLookAngle().add(level.random.nextGaussian() * spread,
                level.random.nextGaussian() * spread, level.random.nextGaussian() * spread).normalize();
        Vec3 pos = player.getEyePosition();
        for (double d = 0.5; d < range; d += 0.4) {
            Vec3 at = pos.add(dir.scale(d));
            boolean wall = !level.getBlockState(net.minecraft.core.BlockPos.containing(at))
                    .getCollisionShape(level, net.minecraft.core.BlockPos.containing(at)).isEmpty();
            LivingEntity hit = null;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(0.2))) {
                if (e == player || !e.isAlive()) continue;
                if (e instanceof SoldierEntity s && s.isFriendOf(player)) continue;
                hit = e;
                break;
            }
            if (wall || hit != null) {
                if (rocket) level.explode(player, at.x, at.y, at.z, 3.5f, Level.ExplosionInteraction.NONE);
                else if (hit != null) {
                    hit.invulnerableTime = 0;
                    hit.hurt(level.damageSources().playerAttack(player), damage);
                }
                return;
            }
            if (d > 1.5) level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }
}

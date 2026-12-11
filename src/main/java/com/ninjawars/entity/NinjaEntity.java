package com.ninjawars.entity;

import com.ninjawars.Rank;
import com.ninjawars.Village;
import com.ninjawars.util.Compat;
import com.ninjawars.util.PlayerData;
import com.ninjawars.war.NinjaWarsData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public class NinjaEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> DATA_VILLAGE = SynchedEntityData.defineId(NinjaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RANK = SynchedEntityData.defineId(NinjaEntity.class, EntityDataSerializers.INT);

    private Role role = Role.PATROL;
    private BlockPos home = BlockPos.ZERO;
    private int warTarget = -1;
    private float chakra;
    public int jutsuCooldown;

    public NinjaEntity(EntityType<? extends NinjaEntity> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation g) g.setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.ATTACK_KNOCKBACK, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VILLAGE, 0);
        entityData.define(DATA_RANK, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new NinjaGoals.Jutsu(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(3, new NinjaGoals.March(this));
        goalSelector.addGoal(4, new NinjaGoals.Post(this));
        goalSelector.addGoal(5, new OpenDoorGoal(this, true));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::isEnemy));
    }

    // ---------- dados ----------
    public Village getVillage() { return Village.byIndex(entityData.get(DATA_VILLAGE)); }
    public Rank getRank() { return Rank.byIndex(entityData.get(DATA_RANK)); }
    public Role getRole() { return role; }
    public void setRole(Role r) { this.role = r; }
    public BlockPos getHome() { return home; }
    public Village getWarTarget() { return warTarget < 0 ? null : Village.byIndex(warTarget); }
    public void setWarTarget(Village v) { warTarget = v == null ? -1 : v.ordinal(); }
    public float getChakra() { return chakra; }
    public void useChakra(float c) { chakra = Math.max(0, chakra - c); }

    public void setup(Village v, Rank r, Role role, BlockPos home) {
        entityData.set(DATA_VILLAGE, v.ordinal());
        entityData.set(DATA_RANK, r.ordinal());
        this.role = role;
        this.home = home;
        applyRank();
        setHealth(getMaxHealth());
        chakra = r.chakra;
        equipGear();
        String name = r == Rank.KAGE ? v.kageName : v.randomName(random);
        setCustomName(Component.literal("[" + v.fullName.replace("gakure", "") + "] ").withStyle(v.color)
                .append(Component.literal(r == Rank.KAGE ? v.kageTitle + " " + name : r.label + " " + name).withStyle(net.minecraft.ChatFormatting.WHITE)));
        setCustomNameVisible(r.ordinal() >= Rank.JONIN.ordinal());
        setPersistenceRequired();
        this.xpReward = r.strength * 2;
    }

    private void applyRank() {
        Rank r = getRank();
        set(Attributes.MAX_HEALTH, r.health);
        set(Attributes.ATTACK_DAMAGE, r.damage);
        set(Attributes.MOVEMENT_SPEED, r.speed);
        set(Attributes.ARMOR, r.armor);
        set(Attributes.KNOCKBACK_RESISTANCE, r == Rank.KAGE ? 0.6 : r.ordinal() >= Rank.JONIN.ordinal() ? 0.2 : 0);
    }

    private void set(net.minecraft.world.entity.ai.attributes.Attribute a, double v) {
        AttributeInstance i = getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    private void equipGear() {
        Village v = getVillage();
        Rank r = getRank();
        for (EquipmentSlot s : EquipmentSlot.values()) { setItemSlot(s, ItemStack.EMPTY); setDropChance(s, 0f); }
        int o = r.ordinal();
        if (o >= Rank.GENIN.ordinal()) {
            setItemSlot(EquipmentSlot.HEAD, Compat.gear(v.helmet, Items.LEATHER_HELMET, v.rgb));
            setItemSlot(EquipmentSlot.MAINHAND, Compat.stack("kunai_weapon", Items.IRON_SWORD));
        }
        if (o >= Rank.CHUNIN.ordinal()) {
            setItemSlot(EquipmentSlot.CHEST, Compat.gear(v.chest, Items.LEATHER_CHESTPLATE, v.rgb));
            setItemSlot(EquipmentSlot.LEGS, Compat.gear(v.legs, Items.LEATHER_LEGGINGS, v.rgb));
        }
        if (o >= Rank.JONIN.ordinal()) setItemSlot(EquipmentSlot.FEET, Compat.gear(v.boots, Items.LEATHER_BOOTS, 0x282832));
    }

    // ---------- diplomacia / combate ----------
    public boolean isEnemy(LivingEntity e) { return NinjaInfo.isEnemy(this, e); }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (NinjaInfo.sameVillage(this, target)) return false;
        return super.canAttack(target);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.getEntity() != null && NinjaInfo.sameVillage(this, src.getEntity())) return false;
        boolean r = super.hurt(src, amount);
        if (r && !level().isClientSide && src.getEntity() instanceof LivingEntity attacker && attacker != this) {
            for (NinjaEntity ally : level().getEntitiesOfClass(NinjaEntity.class, new AABB(blockPosition()).inflate(18),
                    n -> n != this && n.getVillage() == getVillage() && n.getTarget() == null)) {
                if (ally.canAttack(attacker)) ally.setTarget(attacker);
            }
        }
        return r;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) {
            if (jutsuCooldown > 0) jutsuCooldown--;
            if (tickCount % 20 == 0) chakra = Math.min(getRank().chakra, chakra + getRank().regen);
        }
    }

    @Override
    public boolean removeWhenFarAway(double d) { return false; }

    @Override
    protected void dropCustomDeathLoot(DamageSource src, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(src, looting, recentlyHit);
        int copper = switch (getRank()) {
            case STUDENT -> 0;
            case GENIN -> 1 + random.nextInt(3);
            case CHUNIN -> 3 + random.nextInt(5);
            case JONIN -> 8 + random.nextInt(8);
            case SPECIAL_JONIN -> 14 + random.nextInt(10);
            case ANBU -> 22 + random.nextInt(14);
            case KAGE -> 120;
        };
        if (copper > 0) for (ItemStack s : Compat.coins(copper)) spawnAtLocation(s);
    }

    // ---------- movimento ----------
    /** Anda em direção a um ponto distante em passos de até 22 blocos. Retorna true se já chegou. */
    public boolean walkToward(BlockPos target, double speed) {
        double dx = target.getX() + 0.5 - getX(), dz = target.getZ() + 0.5 - getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 2) return true;
        double step = Math.min(d, 22);
        int tx = (int) Math.floor(getX() + dx / d * step), tz = (int) Math.floor(getZ() + dz / d * step);
        if (!level().hasChunkAt(new BlockPos(tx, 64, tz))) return false;
        BlockPos g = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(tx, 0, tz));
        double y = d < 24 ? target.getY() : g.getY();
        getNavigation().moveTo(tx + 0.5, y, tz + 0.5, speed);
        return false;
    }

    public void roam(BlockPos c, int radius, double speed) {
        if (!getNavigation().isDone()) return;
        int x = c.getX() + random.nextInt(radius * 2 + 1) - radius, z = c.getZ() + random.nextInt(radius * 2 + 1) - radius;
        if (!level().hasChunkAt(new BlockPos(x, 64, z))) return;
        boolean nearHq = Math.abs(x - c.getX()) <= 7 && Math.abs(z - c.getZ()) <= 7;
        int y = nearHq ? c.getY() : level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).getY();
        getNavigation().moveTo(x + 0.5, y, z + 0.5, speed);
    }

    // ---------- NBT ----------
    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("NwVillage", entityData.get(DATA_VILLAGE));
        t.putInt("NwRank", entityData.get(DATA_RANK));
        t.putInt("NwRole", role.ordinal());
        t.putLong("NwHome", home.asLong());
        t.putInt("NwWar", warTarget);
        t.putFloat("NwChakra", chakra);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(DATA_VILLAGE, t.getInt("NwVillage"));
        entityData.set(DATA_RANK, t.getInt("NwRank"));
        role = Role.values()[Math.floorMod(t.getInt("NwRole"), Role.values().length)];
        home = BlockPos.of(t.getLong("NwHome"));
        warTarget = t.contains("NwWar") ? t.getInt("NwWar") : -1;
        chakra = t.getFloat("NwChakra");
        applyRank();
        if (t.contains("Health", 99)) setHealth(t.getFloat("Health"));
        setPersistenceRequired();
    }
}

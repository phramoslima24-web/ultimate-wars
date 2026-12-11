package com.ninjawars.entity;

import com.ninjawars.Rank;
import com.ninjawars.Village;
import com.ninjawars.util.Compat;
import com.ninjawars.util.PlayerData;
import com.ninjawars.war.NinjaWarsData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/** Dados e lógica comuns a QUALQUER ninja de vila: nossa NinjaEntity ou personagens do mod Narutoto marcados por nós. */
public final class NinjaInfo {
    private NinjaInfo() {}

    public static final String V = "nw_v", R = "nw_r", ROLE = "nw_role", HOME = "nw_home", WAR = "nw_war", JCD = "nw_jcd";

    public static boolean isActor(Entity e) {
        return e instanceof NinjaEntity || (e instanceof Mob && e.getPersistentData().contains(V));
    }

    public static Village village(Entity e) {
        if (e instanceof NinjaEntity n) return n.getVillage();
        return Village.byIndex(e.getPersistentData().getInt(V));
    }

    public static Rank rank(Entity e) {
        if (e instanceof NinjaEntity n) return n.getRank();
        return Rank.byIndex(e.getPersistentData().getInt(R));
    }

    public static Role role(Entity e) {
        if (e instanceof NinjaEntity n) return n.getRole();
        return Role.values()[Math.floorMod(e.getPersistentData().getInt(ROLE), Role.values().length)];
    }

    public static void setRole(Mob m, Role r) {
        if (m instanceof NinjaEntity n) n.setRole(r); else m.getPersistentData().putInt(ROLE, r.ordinal());
    }

    public static BlockPos home(Mob m) {
        if (m instanceof NinjaEntity n) return n.getHome();
        return BlockPos.of(m.getPersistentData().getLong(HOME));
    }

    public static Village warTarget(Mob m) {
        if (m instanceof NinjaEntity n) return n.getWarTarget();
        CompoundTag t = m.getPersistentData();
        return t.contains(WAR) && t.getInt(WAR) >= 0 ? Village.byIndex(t.getInt(WAR)) : null;
    }

    public static void setWarTarget(Mob m, Village v) {
        if (m instanceof NinjaEntity n) n.setWarTarget(v); else m.getPersistentData().putInt(WAR, v == null ? -1 : v.ordinal());
    }

    /** Marca um personagem do mod Narutoto como ninja de vila. */
    public static void tag(Mob m, Village v, Rank r, Role role, BlockPos home) {
        CompoundTag t = m.getPersistentData();
        t.putInt(V, v.ordinal()); t.putInt(R, r.ordinal()); t.putInt(ROLE, role.ordinal());
        t.putLong(HOME, home.asLong()); t.putInt(WAR, -1);
    }

    public static boolean sameVillage(Entity a, Entity b) {
        return a != null && b != null && isActor(a) && isActor(b) && village(a) == village(b);
    }

    public static boolean isEnemy(Mob self, LivingEntity e) {
        if (e == self || !e.isAlive() || !(self.level() instanceof ServerLevel sl)) return false;
        Village me = village(self);
        NinjaWarsData d = NinjaWarsData.get(sl.getServer());
        if (isActor(e)) { Village o = village(e); return o != me && d.atWar(me, o); }
        if (e instanceof ServerPlayer p) {
            if (PlayerData.wanted(p, me, sl.getGameTime())) return true;
            Village a = PlayerData.village(p);
            return a != null && a != me && d.atWar(me, a);
        }
        return e instanceof Enemy;
    }

    public static int coinValue(Rank r, int roll) {
        return switch (r) {
            case STUDENT -> 0;
            case GENIN -> 1 + roll % 3;
            case CHUNIN -> 3 + roll % 5;
            case JONIN -> 8 + roll % 8;
            case SPECIAL_JONIN -> 14 + roll % 10;
            case ANBU -> 22 + roll % 14;
            case KAGE -> 120;
        };
    }

    public static void dropCoins(Mob m) {
        int copper = coinValue(rank(m), m.getRandom().nextInt(1000));
        if (copper <= 0) return;
        for (ItemStack s : Compat.coins(copper)) m.level().addFreshEntity(new ItemEntity(m.level(), m.getX(), m.getY() + 0.5, m.getZ(), s));
    }

    // ---------- movimento ----------
    public static boolean walkToward(Mob m, BlockPos target, double speed) {
        double dx = target.getX() + 0.5 - m.getX(), dz = target.getZ() + 0.5 - m.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 2) return true;
        double step = Math.min(d, 22);
        int tx = (int) Math.floor(m.getX() + dx / d * step), tz = (int) Math.floor(m.getZ() + dz / d * step);
        if (!m.level().hasChunkAt(new BlockPos(tx, 64, tz))) return false;
        BlockPos g = m.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(tx, 0, tz));
        double y = d < 24 ? target.getY() : g.getY();
        m.getNavigation().moveTo(tx + 0.5, y, tz + 0.5, speed);
        return false;
    }

    public static void roam(Mob m, BlockPos c, int radius, double speed) {
        if (!m.getNavigation().isDone()) return;
        int x = c.getX() + m.getRandom().nextInt(radius * 2 + 1) - radius, z = c.getZ() + m.getRandom().nextInt(radius * 2 + 1) - radius;
        if (!m.level().hasChunkAt(new BlockPos(x, 64, z))) return;
        boolean nearHq = Math.abs(x - c.getX()) <= 7 && Math.abs(z - c.getZ()) <= 7;
        int y = nearHq ? c.getY() : m.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).getY();
        m.getNavigation().moveTo(x + 0.5, y, z + 0.5, speed);
    }
}

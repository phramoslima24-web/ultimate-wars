package com.ninjawars.entity;

import com.ninjawars.Rank;
import com.ninjawars.war.NinjaWarsData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Objetivos de IA genéricos: funcionam na NinjaEntity e nos personagens do mod Narutoto. */
public final class NinjaGoals {
    private NinjaGoals() {}

    /** Exército invasor marcha até a vila inimiga. */
    public static class March extends Goal {
        private final Mob n;
        private int cd;

        public March(Mob n) { this.n = n; setFlags(EnumSet.of(Flag.MOVE)); }

        private BlockPos center() {
            if (!(n.level() instanceof ServerLevel sl) || NinjaInfo.warTarget(n) == null) return null;
            return NinjaWarsData.get(sl.getServer()).center(NinjaInfo.warTarget(n));
        }

        @Override public boolean canUse() { return NinjaInfo.role(n) == Role.ATTACKER && n.getTarget() == null && center() != null; }
        @Override public boolean canContinueToUse() { return canUse(); }

        @Override
        public void tick() {
            if (--cd > 0) return;
            cd = 20;
            BlockPos c = center();
            if (c == null) return;
            if (n.distanceToSqr(c.getX() + 0.5, n.getY(), c.getZ() + 0.5) < 18 * 18) NinjaInfo.roam(n, c, 14, 1.0);
            else NinjaInfo.walkToward(n, c, 1.15);
        }
    }

    /** Guardas ficam no posto, patrulhas circulam, defensores protegem a vila. */
    public static class Post extends Goal {
        private final Mob n;
        private int cd;

        public Post(Mob n) { this.n = n; setFlags(EnumSet.of(Flag.MOVE)); }

        @Override public boolean canUse() { return NinjaInfo.role(n) != Role.ATTACKER && n.getTarget() == null; }
        @Override public boolean canContinueToUse() { return canUse(); }

        @Override
        public void tick() {
            if (--cd > 0) return;
            cd = 40 + n.getRandom().nextInt(40);
            BlockPos h = NinjaInfo.home(n);
            double d = Math.sqrt(n.distanceToSqr(h.getX() + 0.5, n.getY(), h.getZ() + 0.5));
            switch (NinjaInfo.role(n)) {
                case GUARD -> { if (d > 3) NinjaInfo.walkToward(n, h, 1.0); }
                case PATROL -> { if (d > 45) NinjaInfo.walkToward(n, h, 1.0); else NinjaInfo.roam(n, h, 25, 0.9); }
                default -> { if (d > 40) NinjaInfo.walkToward(n, h, 1.1); else NinjaInfo.roam(n, h, 18, 1.1); }
            }
        }
    }

    /** Ataque corpo a corpo próprio, para personagens do mod que talvez não tenham atributo de dano. */
    public static class WarMelee extends Goal {
        private final Mob n;
        private int cd;

        public WarMelee(Mob n) { this.n = n; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { LivingEntity t = n.getTarget(); return t != null && t.isAlive(); }
        @Override public boolean canContinueToUse() { return canUse(); }

        @Override
        public void tick() {
            LivingEntity t = n.getTarget();
            if (t == null) return;
            n.getLookControl().setLookAt(t, 30f, 30f);
            double reach = n.getBbWidth() * 2.0 + t.getBbWidth();
            if (n.distanceToSqr(t) > reach * reach) {
                if (n.tickCount % 10 == 0) n.getNavigation().moveTo(t, 1.25);
            } else if (--cd <= 0) {
                cd = 20;
                n.swing(InteractionHand.MAIN_HAND);
                t.hurt(n.damageSources().mobAttack(n), (float) NinjaInfo.rank(n).damage);
            }
        }
    }

    /** Jutsu elemental à distância (dano determinístico, sem destruir blocos). */
    public static class Jutsu extends Goal {
        private final Mob n;

        public Jutsu(Mob n) { this.n = n; }

        @Override
        public boolean canUse() {
            LivingEntity t = n.getTarget();
            Rank r = NinjaInfo.rank(n);
            if (t == null || !t.isAlive() || r == Rank.STUDENT) return false;
            if (n.level().getGameTime() < n.getPersistentData().getLong(NinjaInfo.JCD)) return false;
            if (n instanceof NinjaEntity ne && ne.getChakra() < r.jutsuCost) return false;
            double d = n.distanceTo(t);
            return d > 3.5 && d < 14 && n.getSensing().hasLineOfSight(t);
        }

        @Override public boolean canContinueToUse() { return false; }

        @Override
        public void start() {
            LivingEntity t = n.getTarget();
            if (t == null) return;
            Rank r = NinjaInfo.rank(n);
            JutsuHelper.cast(n, NinjaInfo.village(n), (float) (r.damage * 1.5), t);
            if (n instanceof NinjaEntity ne) ne.useChakra(r.jutsuCost);
            n.getPersistentData().putLong(NinjaInfo.JCD, n.level().getGameTime() + r.jutsuCooldown);
        }
    }

    /** Anexa a IA de guerra a um personagem do mod Narutoto marcado como ninja de vila. */
    public static final java.util.Set<Mob> ATTACHED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static void attach(Mob m) {
        if (m instanceof NinjaEntity || !ATTACHED.add(m)) return;
        if (m instanceof net.minecraft.world.entity.PathfinderMob pm)
            m.targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal(pm));
        m.targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(m, LivingEntity.class, 10, true, false, e -> NinjaInfo.isEnemy(m, e)));
        m.goalSelector.addGoal(1, new Jutsu(m));
        m.goalSelector.addGoal(2, new WarMelee(m));
        m.goalSelector.addGoal(3, new March(m));
        m.goalSelector.addGoal(4, new Post(m));
    }
}

package com.ninjawars;

import com.ninjawars.command.NwCommands;
import com.ninjawars.entity.NinjaEntity;
import com.ninjawars.entity.NinjaGoals;
import com.ninjawars.entity.NinjaInfo;
import com.ninjawars.mission.MissionManager;
import com.ninjawars.war.NinjaWarsData;
import com.ninjawars.war.WarManager;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

public final class ModEvents {
    private ModEvents() {}

    @Mod.EventBusSubscriber(modid = NinjaWarsMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent e) {
            e.put(ModRegistry.NINJA.get(), NinjaEntity.createAttributes().build());
        }

        @SubscribeEvent
        public static void tabs(BuildCreativeModeTabContentsEvent e) {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(ModRegistry.MISSION_BOARD_ITEM);
        }
    }

    @Mod.EventBusSubscriber(modid = NinjaWarsMod.MODID)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void commands(RegisterCommandsEvent e) { NwCommands.register(e.getDispatcher()); }

        @SubscribeEvent
        public static void tick(TickEvent.ServerTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
            if (s != null) WarManager.tick(s);
        }

        /** Personagens do mod Narutoto marcados como ninjas de vila ganham a nossa IA de guerra ao entrar no mundo. */
        @SubscribeEvent
        public static void join(EntityJoinLevelEvent e) {
            if (e.getLevel().isClientSide || !(e.getEntity() instanceof Mob m) || m instanceof NinjaEntity) return;
            if (NinjaInfo.isActor(m)) NinjaGoals.attach(m);
        }

        /** Ninjas da mesma vila nunca miram um no outro. */
        @SubscribeEvent
        public static void retarget(LivingChangeTargetEvent e) {
            LivingEntity t = e.getNewTarget();
            if (t != null && NinjaInfo.sameVillage(e.getEntity(), t)) e.setCanceled(true);
        }

        @SubscribeEvent
        public static void attack(LivingAttackEvent e) {
            LivingEntity victim = e.getEntity();
            if (victim.level().isClientSide || !(victim instanceof Mob m) || !NinjaInfo.isActor(m)) return;
            Entity src = e.getSource().getEntity();
            if (src != null && NinjaInfo.sameVillage(src, victim)) { e.setCanceled(true); return; }
            if (src instanceof ServerPlayer p) MissionManager.onAttack(p, m);
        }

        @SubscribeEvent
        public static void death(LivingDeathEvent e) {
            if (e.getEntity().level().isClientSide || !(e.getEntity() instanceof Mob m) || !NinjaInfo.isActor(m)) return;
            MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
            if (s == null) return;
            WarManager.onNinjaDeath(s, m);
            if (!(m instanceof NinjaEntity)) NinjaInfo.dropCoins(m);
            if (e.getSource().getEntity() instanceof ServerPlayer p) MissionManager.onKill(p, m);
        }

        /** Quebrar o Quadro de Missões do quartel-general faz a vila parar de gerar ninjas. */
        @SubscribeEvent
        public static void breakBlock(BlockEvent.BreakEvent e) {
            if (!(e.getLevel() instanceof ServerLevel sl) || !e.getState().is(ModRegistry.MISSION_BOARD.get())) return;
            NinjaWarsData d = NinjaWarsData.get(sl.getServer());
            for (Village v : Village.values()) {
                int o = v.ordinal();
                if (d.boards[o] != null && d.boards[o].equals(e.getPos()) && !d.fallen[o]) {
                    d.fallen[o] = true;
                    d.setDirty();
                    WarManager.broadcast(sl.getServer(), "[VILA] O Quadro de Missões de " + v.fullName + " foi destruído! A vila não gera mais ninjas.", ChatFormatting.DARK_RED);
                }
            }
        }
    }
}

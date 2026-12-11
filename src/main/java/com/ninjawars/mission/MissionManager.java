package com.ninjawars.mission;

import com.ninjawars.Rank;
import com.ninjawars.Village;
import com.ninjawars.entity.NinjaInfo;
import net.minecraft.world.entity.Mob;
import com.ninjawars.entity.Role;
import com.ninjawars.util.Compat;
import com.ninjawars.util.PlayerData;
import com.ninjawars.war.NinjaWarsData;
import com.ninjawars.war.WarManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class MissionManager {
    private MissionManager() {}

    public static final int HUNT = 1, DEFEND = 2, SCOUT = 3, KAGE = 4;

    private static void msg(ServerPlayer p, String s, ChatFormatting c) { p.sendSystemMessage(Component.literal(s).withStyle(c)); }

    public static String describe(CompoundTag m) {
        Village t = Village.byIndex(m.getInt("Target"));
        int prog = m.getInt("Prog"), need = m.getInt("Need");
        return switch (m.getInt("Type")) {
            case HUNT -> "Caçada: derrote " + need + " ninjas de " + t.fullName + " (" + prog + "/" + need + ")";
            case DEFEND -> "Defesa: derrote " + need + " invasores de " + t.fullName + " durante a guerra (" + prog + "/" + need + ")";
            case SCOUT -> "Reconhecimento: aproxime-se de " + t.fullName + " (" + prog + "/" + need + ")";
            default -> "Assassinato: elimine o " + t.kageTitle + " de " + t.fullName + " (" + prog + "/" + need + ")";
        } + " | Recompensa: " + m.getInt("Reward") + " ryo";
    }

    public static void interact(ServerPlayer p) {
        MinecraftServer server = p.server;
        NinjaWarsData d = NinjaWarsData.get(server);
        Village home = PlayerData.village(p);
        if (home == null) { msg(p, "Você não pertence a nenhuma vila. Use /nw join <vila>.", ChatFormatting.RED); return; }
        CompoundTag m = PlayerData.mission(p);
        if (m != null) {
            if (m.getInt("Prog") >= m.getInt("Need")) reward(p, m);
            else msg(p, "Missão atual -> " + describe(m) + " (use /nw mission abandon para desistir)", ChatFormatting.YELLOW);
            return;
        }
        int done = PlayerData.done(p);
        NinjaWarsData.War war = d.warInvolving(home);
        List<Integer> types = new ArrayList<>();
        List<Village> rivals = new ArrayList<>();
        for (Village v : Village.values()) if (v != home && d.center(v) != null) rivals.add(v);
        if (!rivals.isEmpty()) { types.add(HUNT); types.add(SCOUT); if (done >= 5) types.add(KAGE); }
        if (war != null && war.phase >= 1) { types.add(DEFEND); types.add(DEFEND); }
        if (types.isEmpty()) { msg(p, "Nenhuma vila rival foi registrada ainda (admin: /nw setvillage).", ChatFormatting.RED); return; }
        int type = types.get(p.getRandom().nextInt(types.size()));
        Village target;
        if (type == DEFEND) target = war.attSide.contains(home) ? war.defender : war.attacker;
        else target = rivals.get(p.getRandom().nextInt(rivals.size()));
        int need = switch (type) { case HUNT -> Math.min(15, 3 + done / 2); case DEFEND -> Math.min(20, 4 + done / 2); default -> 1; };
        int reward = switch (type) { case HUNT -> need * 3; case DEFEND -> need * 5; case SCOUT -> 20 + done; default -> 150; };
        CompoundTag nm = new CompoundTag();
        nm.putInt("Type", type); nm.putInt("Target", target.ordinal()); nm.putInt("Need", need); nm.putInt("Prog", 0); nm.putInt("Reward", reward);
        PlayerData.setMission(p, nm);
        msg(p, "Nova missão aceita -> " + describe(nm), ChatFormatting.GREEN);
    }

    private static void reward(ServerPlayer p, CompoundTag m) {
        int reward = m.getInt("Reward");
        for (ItemStack s : Compat.coins(reward)) if (!p.getInventory().add(s)) p.drop(s, false);
        p.giveExperiencePoints(reward);
        PlayerData.addDone(p);
        PlayerData.setMission(p, null);
        msg(p, "Missão concluída! +" + reward + " ryo. Rank shinobi: " + PlayerData.rankName(PlayerData.done(p)), ChatFormatting.GOLD);
    }

    private static void progress(ServerPlayer p, CompoundTag m, int add) {
        int prog = Math.min(m.getInt("Need"), m.getInt("Prog") + add);
        m.putInt("Prog", prog);
        p.displayClientMessage(Component.literal("Missão: " + prog + "/" + m.getInt("Need")
                + (prog >= m.getInt("Need") ? " - volte ao Quadro de Missões!" : "")).withStyle(ChatFormatting.YELLOW), true);
    }

    /** Jogador atacou um ninja de vila: perde a amizade com aquela vila (ela passa a atacá-lo). */
    public static void onAttack(ServerPlayer p, Mob victim) {
        MinecraftServer server = p.server;
        NinjaWarsData d = NinjaWarsData.get(server);
        Village v = NinjaInfo.village(victim), mine = PlayerData.village(p);
        long now = server.overworld().getGameTime();
        if (mine != null && mine != v && d.atWar(mine, v)) return;
        if (!PlayerData.wanted(p, v, now))
            msg(p, "Você atacou um ninja de " + v.fullName + " e perdeu a amizade da vila! Eles agora te atacam.", ChatFormatting.DARK_RED);
        PlayerData.setWanted(p, v, Math.max(now + 24000, 0));
    }

    /** Chamado quando um jogador mata um ninja: missões e provocação diplomática. */
    public static void onKill(ServerPlayer p, Mob n) {
        MinecraftServer server = p.server;
        NinjaWarsData d = NinjaWarsData.get(server);
        Village mine = PlayerData.village(p), dead = NinjaInfo.village(n);
        Rank rank = NinjaInfo.rank(n);
        long now = server.overworld().getGameTime();
        boolean atWar = mine != null && mine != dead && d.atWar(mine, dead);
        if (!atWar) {
            PlayerData.setWanted(p, dead, now + 72000);
            if (mine != null && mine != dead) { d.addRel(dead, mine, -8); d.addRel(mine, dead, -3); }
        }
        CompoundTag m = PlayerData.mission(p);
        if (m == null || m.getInt("Prog") >= m.getInt("Need") || m.getInt("Target") != dead.ordinal()) return;
        switch (m.getInt("Type")) {
            case HUNT -> progress(p, m, 1);
            case DEFEND -> { if (NinjaInfo.role(n) == Role.ATTACKER) progress(p, m, 1); }
            case KAGE -> {
                if (rank == Rank.KAGE) {
                    progress(p, m, 1);
                    if (mine != null) {
                        d.addRel(dead, mine, -40);
                        WarManager.startWar(server, dead, mine, "assassinato do " + dead.kageTitle);
                    }
                }
            }
            default -> {}
        }
    }

    public static void tickScout(MinecraftServer server, NinjaWarsData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            CompoundTag m = PlayerData.mission(p);
            if (m == null || m.getInt("Type") != SCOUT || m.getInt("Prog") >= m.getInt("Need")) continue;
            BlockPos c = d.center(Village.byIndex(m.getInt("Target")));
            if (c == null || p.level() != server.overworld()) continue;
            double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
            if (dx * dx + dz * dz < 12 * 12) progress(p, m, 1);
        }
    }
}

package com.ninjawars.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.ninjawars.Rank;
import com.ninjawars.Village;
import com.ninjawars.entity.NinjaEntity;
import com.ninjawars.entity.Role;
import com.ninjawars.mission.MissionManager;
import com.ninjawars.util.PlayerData;
import com.ninjawars.war.HqBuilder;
import com.ninjawars.war.NinjaWarsData;
import com.ninjawars.war.WarManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.Locale;

public final class NwCommands {
    private NwCommands() {}

    private static final SuggestionProvider<CommandSourceStack> VILLAGES =
            (c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Village.values()).map(v -> v.id), b);
    private static final SuggestionProvider<CommandSourceStack> RANKS =
            (c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Rank.values()).map(r -> r.name().toLowerCase(Locale.ROOT)), b);

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> vArg(String n) {
        return Commands.argument(n, StringArgumentType.word()).suggests(VILLAGES);
    }

    private static Village village(CommandContext<CommandSourceStack> c, String n) {
        Village v = Village.byId(StringArgumentType.getString(c, n));
        if (v == null) c.getSource().sendFailure(Component.literal("Vila inválida. Use: konoha, suna, kiri, kumo, iwa."));
        return v;
    }

    private static int ok(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Component.literal(s), false);
        return 1;
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("nw")
                .then(Commands.literal("villages").executes(c -> villages(c)))
                .then(Commands.literal("status").executes(c -> status(c)))
                .then(Commands.literal("join").then(vArg("village").executes(c -> join(c))))
                .then(Commands.literal("leave").executes(c -> leave(c)))
                .then(Commands.literal("mission").then(Commands.literal("abandon").executes(c -> abandon(c))))
                .then(Commands.literal("setvillage").requires(s -> s.hasPermission(2)).then(vArg("village").executes(c -> setVillage(c))))
                .then(Commands.literal("spawn").requires(s -> s.hasPermission(2)).then(vArg("village")
                        .then(Commands.argument("rank", StringArgumentType.word()).suggests(RANKS).executes(c -> spawn(c, 1))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 30)).executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "count")))))))
                .then(Commands.literal("war").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("start").then(vArg("attacker").then(vArg("defender").executes(c -> warStart(c)))))
                        .then(Commands.literal("stop").executes(c -> { WarManager.endAll(c.getSource().getServer()); return 1; }))
                        .then(Commands.literal("list").executes(c -> warList(c))))
                .then(Commands.literal("relation").requires(s -> s.hasPermission(2)).then(vArg("a").then(vArg("b")
                        .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100)).executes(c -> relation(c)))))));
    }

    private static int villages(CommandContext<CommandSourceStack> c) {
        NinjaWarsData d = NinjaWarsData.get(c.getSource().getServer());
        for (Village v : Village.values()) {
            int o = v.ordinal();
            BlockPos p = d.center(v) != null ? d.center(v) : d.planned[o];
            String where = p == null ? "ainda não planejada" : p.getX() + " " + (d.center(v) != null ? p.getY() : "?") + " " + p.getZ();
            ok(c, v.fullName + " (" + v.id + ") - " + v.description + " | " + v.kageTitle + ": " + v.kageName + " | " + where
                    + " | obra " + d.stage[o] + "/" + com.ninjawars.war.HqBuilder.TOTAL + (d.fallen[o] ? " | CAÍDA (quadro destruído)" : ""));
        }
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        NinjaWarsData d = NinjaWarsData.get(c.getSource().getServer());
        if (c.getSource().getEntity() instanceof ServerPlayer p) {
            Village v = PlayerData.village(p);
            ok(c, "Sua vila: " + (v == null ? "nenhuma" : v.fullName) + " | Missões: " + PlayerData.done(p) + " | Rank: " + PlayerData.rankName(PlayerData.done(p)));
            if (PlayerData.mission(p) != null) ok(c, "Missão: " + MissionManager.describe(PlayerData.mission(p)));
        }
        for (Village a : Village.values()) {
            StringBuilder sb = new StringBuilder(a.id + ": ");
            for (Village b : Village.values()) if (a != b) sb.append(b.id).append('=').append(d.rel(a, b)).append(' ');
            ok(c, sb.toString());
        }
        return warList(c);
    }

    private static int warList(CommandContext<CommandSourceStack> c) {
        NinjaWarsData d = NinjaWarsData.get(c.getSource().getServer());
        if (d.wars.isEmpty()) return ok(c, "Nenhuma guerra em andamento.");
        for (NinjaWarsData.War w : d.wars)
            ok(c, w.attacker.fullName + " vs " + w.defender.fullName + " | fase " + (w.phase == 0 ? "preparação" : "invasão")
                    + " | força " + w.attStrength + " x " + w.defStrength + " | " + w.reason);
        return 1;
    }

    private static int join(CommandContext<CommandSourceStack> c) {
        if (!(c.getSource().getEntity() instanceof ServerPlayer p)) return 0;
        Village v = village(c, "village");
        if (v == null) return 0;
        if (PlayerData.village(p) != null) { c.getSource().sendFailure(Component.literal("Use /nw leave antes de trocar de vila.")); return 0; }
        PlayerData.setVillage(p, v);
        return ok(c, "Você agora é um shinobi de " + v.fullName + "!");
    }

    private static int leave(CommandContext<CommandSourceStack> c) {
        if (!(c.getSource().getEntity() instanceof ServerPlayer p)) return 0;
        PlayerData.setVillage(p, null);
        PlayerData.setMission(p, null);
        return ok(c, "Você deixou sua vila (ninja renegado).");
    }

    private static int abandon(CommandContext<CommandSourceStack> c) {
        if (!(c.getSource().getEntity() instanceof ServerPlayer p)) return 0;
        PlayerData.setMission(p, null);
        return ok(c, "Missão abandonada.");
    }

    private static int setVillage(CommandContext<CommandSourceStack> c) {
        Village v = village(c, "village");
        if (v == null) return 0;
        ServerLevel l = c.getSource().getLevel();
        if (l != c.getSource().getServer().overworld()) { c.getSource().sendFailure(Component.literal("Use no Overworld.")); return 0; }
        BlockPos p = BlockPos.containing(c.getSource().getPosition());
        NinjaWarsData d = NinjaWarsData.get(c.getSource().getServer());
        int o = v.ordinal();
        d.planned[o] = p; d.exact[o] = true; d.centers[o] = null; d.boards[o] = null;
        d.stage[o] = 0; d.fallen[o] = false; d.kageRespawn[o] = 0;
        d.setDirty();
        return ok(c, v.fullName + " será construída aqui (etapa por etapa, enquanto você estiver por perto).");
    }

    private static int spawn(CommandContext<CommandSourceStack> c, int count) {
        Village v = village(c, "village");
        Rank r = Rank.byName(StringArgumentType.getString(c, "rank"));
        if (v == null) return 0;
        if (r == null) { c.getSource().sendFailure(Component.literal("Rank inválido.")); return 0; }
        BlockPos p = BlockPos.containing(c.getSource().getPosition());
        for (int i = 0; i < count; i++) WarManager.spawn(c.getSource().getLevel(), v, r, Role.PATROL, p, p);
        return ok(c, count + "x " + r.label + " de " + v.fullName + " criados.");
    }

    private static int warStart(CommandContext<CommandSourceStack> c) {
        Village a = village(c, "attacker"), b = village(c, "defender");
        if (a == null || b == null) return 0;
        if (!WarManager.startWar(c.getSource().getServer(), a, b, "ordem da administração")) {
            c.getSource().sendFailure(Component.literal("Não foi possível iniciar (vilas iguais ou já em guerra)."));
            return 0;
        }
        return 1;
    }

    private static int relation(CommandContext<CommandSourceStack> c) {
        Village a = village(c, "a"), b = village(c, "b");
        if (a == null || b == null) return 0;
        NinjaWarsData d = NinjaWarsData.get(c.getSource().getServer());
        int val = IntegerArgumentType.getInteger(c, "value");
        d.setRel(a, b, val); d.setRel(b, a, val);
        return ok(c, "Relação " + a.id + " <-> " + b.id + " = " + val);
    }
}

package com.ninjawars.war;

import com.ninjawars.ModRegistry;
import com.ninjawars.Rank;
import com.ninjawars.Village;
import com.ninjawars.entity.NinjaEntity;
import com.ninjawars.entity.NinjaInfo;
import com.ninjawars.entity.Role;
import com.ninjawars.mission.MissionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class WarManager {
    private WarManager() {}

    public static final int PREP_TICKS = 2400, WAVE_TICKS = 1200, MAX_WAR_TICKS = 24000, MAX_WARS = 1, RING_RADIUS = 450;
    private static final int[][] GATES = {{30, 0}, {-30, 0}, {0, 30}, {0, -30}};

    public static void broadcast(MinecraftServer s, String msg, ChatFormatting color) {
        s.getPlayerList().broadcastSystemMessage(Component.literal(msg).withStyle(color), false);
    }

    public static BlockPos gate(BlockPos c, int i) { return new BlockPos(c.getX() + GATES[i][0], c.getY(), c.getZ() + GATES[i][1]); }

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long t = level.getGameTime();
        if (t % 20 != 0) return;
        NinjaWarsData d = NinjaWarsData.get(server);
        if (!d.autoInit && t >= 100) autoPlan(level, d);
        if (t % 40 == 0) tickBuild(level, d, t);
        boolean any = false;
        for (BlockPos c : d.centers) if (c != null) any = true;
        if (!any) return;
        RandomSource rnd = level.random;

        if (t % 100 == 0) for (Village v : Village.values()) ensureGarrison(level, d, v);
        if (t % 1200 == 0) drift(d);
        if (t % 6000 == 0) incidentsAndTriggers(server, level, d, t, rnd);
        tickWars(server, level, d, t, rnd);
        if (t % 40 == 0) MissionManager.tickScout(server, d);
    }

    // ------------------------------------------------------------------ vilas automáticas
    /** Só calcula coordenadas (nenhum chunk é carregado): leve e seguro ao iniciar o mundo. */
    private static void autoPlan(ServerLevel level, NinjaWarsData d) {
        BlockPos sp = level.getSharedSpawnPos();
        double base = (level.getSeed() & 1023) / 1024.0 * Math.PI * 2;
        for (int i = 0; i < 5; i++) {
            if (d.planned[i] != null || d.centers[i] != null) continue;
            double a = base + i * Math.PI * 2 / 5;
            d.planned[i] = new BlockPos(sp.getX() + (int) (Math.cos(a) * RING_RADIUS), 0, sp.getZ() + (int) (Math.sin(a) * RING_RADIUS));
        }
        d.autoInit = true;
        d.setDirty();
    }

    /** Uma etapa de obra por vez, e só quando há jogador por perto (chunks já carregados). */
    private static void tickBuild(ServerLevel level, NinjaWarsData d, long t) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        int start = (int) ((t / 40) % 5);
        for (int k = 0; k < 5; k++) {
            int o = (start + k) % 5;
            BlockPos p = d.planned[o];
            if (p == null || d.stage[o] >= HqBuilder.TOTAL) continue;
            boolean near = false;
            for (ServerPlayer pl : players) {
                double dx = pl.getX() - p.getX(), dz = pl.getZ() - p.getZ();
                if (dx * dx + dz * dz < 96 * 96) { near = true; break; }
            }
            if (!near) continue;
            if (HqBuilder.buildStage(level, d, Village.values()[o], d.stage[o])) { d.stage[o]++; d.setDirty(); }
            return;
        }
    }

    private static final boolean[] NOTIFIED = new boolean[5];

    /** A vila só gera ninjas enquanto o Quadro de Missões do quartel-general existir. */
    public static boolean boardAlive(ServerLevel level, NinjaWarsData d, Village v) {
        int o = v.ordinal();
        BlockPos b = d.boards[o];
        if (b == null) return true;
        if (!level.hasChunkAt(b)) return !d.fallen[o];
        boolean ok = level.getBlockState(b).is(ModRegistry.MISSION_BOARD.get());
        if (ok == d.fallen[o]) { d.fallen[o] = !ok; d.setDirty(); }
        if (!ok && !NOTIFIED[o]) {
            NOTIFIED[o] = true;
            broadcast(level.getServer(), "[VILA] O Quadro de Missões de " + v.fullName + " foi destruído! A vila não gera mais ninjas.", ChatFormatting.DARK_RED);
        }
        if (ok) NOTIFIED[o] = false;
        return ok;
    }

    // ------------------------------------------------------------------ diplomacia
    private static void drift(NinjaWarsData d) {
        for (Village a : Village.values()) for (Village b : Village.values()) {
            if (a == b) continue;
            int cur = d.rel(a, b), def = NinjaWarsData.defaultRel(a, b);
            if (cur < def) d.addRel(a, b, 1); else if (cur > def) d.addRel(a, b, -1);
        }
    }

    private static void incidentsAndTriggers(MinecraftServer server, ServerLevel level, NinjaWarsData d, long t, RandomSource rnd) {
        List<Village> reg = new ArrayList<>();
        for (Village v : Village.values()) if (d.center(v) != null) reg.add(v);
        if (reg.size() < 2) return;
        Collections.shuffle(reg, new java.util.Random(rnd.nextLong()));
        Village a = reg.get(0), b = reg.get(1);
        d.addRel(a, b, -(3 + rnd.nextInt(8)));
        d.addRel(b, a, -(3 + rnd.nextInt(8)));
        if (d.wars.size() >= MAX_WARS) return;
        List<Village[]> cands = new ArrayList<>();
        for (Village x : reg) for (Village y : reg) {
            if (x == y || x.ordinal() > y.ordinal()) continue;
            if (d.fallen[x.ordinal()] || d.fallen[y.ordinal()]) continue;
            if (Math.min(d.rel(x, y), d.rel(y, x)) <= -30 && t - d.lastWarEnd[x.ordinal()][y.ordinal()] >= 72000) cands.add(new Village[]{x, y});
        }
        if (cands.isEmpty() || rnd.nextFloat() > 0.35f) return;
        Village[] p = cands.get(rnd.nextInt(cands.size()));
        boolean xAttacks = d.rel(p[0], p[1]) <= d.rel(p[1], p[0]);
        startWar(server, xAttacks ? p[0] : p[1], xAttacks ? p[1] : p[0], "Tensão diplomática insustentável");
    }

    // ------------------------------------------------------------------ guerra
    public static boolean startWar(MinecraftServer server, Village a, Village b, String reason) {
        NinjaWarsData d = NinjaWarsData.get(server);
        if (a == b || d.warInvolving(a) != null || d.warInvolving(b) != null) return false;
        NinjaWarsData.War w = new NinjaWarsData.War();
        w.attacker = a; w.defender = b; w.reason = reason;
        w.attSide.add(a); w.defSide.add(b);
        for (Village v : Village.values()) {
            if (v == a || v == b || d.center(v) == null || d.warInvolving(v) != null) continue;
            if (d.rel(v, b) >= 50 && d.rel(v, a) < 20) w.defSide.add(v);
            else if (d.rel(v, a) >= 50 && d.rel(v, b) < 20) w.attSide.add(v);
        }
        w.startTick = server.overworld().getGameTime();
        d.addRel(a, b, -20); d.addRel(b, a, -20);
        d.wars.add(w);
        d.setDirty();
        broadcast(server, "[GUERRA] " + a.fullName + " declarou guerra contra " + b.fullName + "! Motivo: " + reason
                + ". A invasão começa em 2 minutos.", ChatFormatting.RED);
        for (Village v : w.attSide) if (v != a) broadcast(server, "[GUERRA] " + v.fullName + " apoia " + a.fullName + ".", ChatFormatting.GOLD);
        for (Village v : w.defSide) if (v != b) broadcast(server, "[GUERRA] " + v.fullName + " apoia " + b.fullName + ".", ChatFormatting.AQUA);
        return true;
    }

    private static void tickWars(MinecraftServer server, ServerLevel level, NinjaWarsData d, long t, RandomSource rnd) {
        for (NinjaWarsData.War w : new ArrayList<>(d.wars)) {
            BlockPos defC = d.center(w.defender);
            if (w.phase == 0) {
                if (t >= w.startTick + PREP_TICKS) {
                    w.phase = 1; w.phaseTick = t; w.lastWave = t - WAVE_TICKS; d.setDirty();
                    broadcast(server, "[GUERRA] A invasão de " + w.defender.fullName + " começou!", ChatFormatting.DARK_RED);
                }
                continue;
            }
            if (defC == null) { endWar(server, level, d, w, true, "vila defensora sem centro"); continue; }
            boolean loaded = level.hasChunkAt(defC);
            if (t - w.lastWave >= WAVE_TICKS) {
                w.lastWave = t;
                if (loaded) spawnWaves(level, d, w, rnd);
            }
            if (!loaded && t % 600 == 0) {
                w.attStrength -= 2 + rnd.nextInt(5) + (w.defStrength > w.attStrength ? 2 : 0);
                w.defStrength -= 2 + rnd.nextInt(5) + (w.attStrength >= w.defStrength ? 2 : 0);
                d.setDirty();
            }
            if (w.attStrength <= 0 || w.defStrength <= 0) endWar(server, level, d, w, w.defStrength < w.attStrength, "exército derrotado");
            else if (t - w.phaseTick >= MAX_WAR_TICKS) endWar(server, level, d, w, w.attStrength > w.defStrength, "tempo esgotado");
        }
    }

    private static void spawnWaves(ServerLevel level, NinjaWarsData d, NinjaWarsData.War w, RandomSource rnd) {
        BlockPos defC = d.center(w.defender);
        for (Village a : w.attSide) {
            if (d.fallen[a.ordinal()]) continue;
            BlockPos origin = d.center(a);
            if (origin == null && a != w.attacker) continue;
            int count = Mth.clamp(w.attStrength / 14, 3, 9);
            double ang = origin != null ? Math.atan2(origin.getZ() - defC.getZ(), origin.getX() - defC.getX()) : rnd.nextDouble() * Math.PI * 2;
            for (int dist : new int[]{55, 40, 28}) {
                BlockPos stage = new BlockPos((int) (defC.getX() + Math.cos(ang) * dist), 64, (int) (defC.getZ() + Math.sin(ang) * dist));
                if (!level.hasChunkAt(stage)) continue;
                for (int i = 0; i < count; i++) {
                    BlockPos p = surface(level, stage, 6, rnd);
                    if (p == null) continue;
                    Mob n = spawn(level, a, Rank.randomMilitary(rnd), Role.ATTACKER, p, origin != null ? origin : p);
                    if (n != null) NinjaInfo.setWarTarget(n, w.defender);
                }
                break;
            }
            w.attStrength -= 2;
        }
        for (Village a : w.defSide) {
            if (a == w.defender || d.fallen[a.ordinal()]) continue;
            for (int i = 0; i < Mth.clamp(w.defStrength / 20, 2, 5); i++) {
                BlockPos p = surface(level, defC, 14, rnd);
                if (p != null) spawn(level, a, Rank.randomMilitary(rnd), Role.DEFENDER, p, defC);
            }
        }
        d.setDirty();
    }

    public static void endWar(MinecraftServer server, ServerLevel level, NinjaWarsData d, NinjaWarsData.War w, boolean attackerWon, String why) {
        d.wars.remove(w);
        long t = level.getGameTime();
        for (Village x : w.attSide) for (Village y : w.defSide) {
            d.lastWarEnd[x.ordinal()][y.ordinal()] = t; d.lastWarEnd[y.ordinal()][x.ordinal()] = t;
            d.setRel(x, y, -10); d.setRel(y, x, -10);
        }
        Village winner = attackerWon ? w.attacker : w.defender, loser = attackerWon ? w.defender : w.attacker;
        d.addRel(loser, winner, -10);
        d.setDirty();
        broadcast(server, "[GUERRA] Fim da guerra entre " + w.attacker.fullName + " e " + w.defender.fullName + " (" + why + "). Vitória de "
                + winner.fullName + "!", ChatFormatting.GREEN);
        List<Mob> retreat = new ArrayList<>();
        for (Entity e : level.getAllEntities())
            if (e instanceof Mob m && NinjaInfo.isActor(m) && (NinjaInfo.role(m) == Role.ATTACKER || NinjaInfo.role(m) == Role.DEFENDER)
                    && w.involves(NinjaInfo.village(m))) retreat.add(m);
        for (Mob m : retreat) {
            level.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 1, m.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
            m.discard();
        }
    }

    public static void endAll(MinecraftServer server) {
        NinjaWarsData d = NinjaWarsData.get(server);
        for (NinjaWarsData.War w : new ArrayList<>(d.wars)) endWar(server, server.overworld(), d, w, w.attStrength > w.defStrength, "encerrada pela administração");
    }

    public static void onNinjaDeath(MinecraftServer server, Mob n) {
        NinjaWarsData d = NinjaWarsData.get(server);
        Village v = NinjaInfo.village(n);
        Rank r = NinjaInfo.rank(n);
        long t = server.overworld().getGameTime();
        if (r == Rank.KAGE) {
            d.kageRespawn[v.ordinal()] = t + 12000;
            broadcast(server, "[GUERRA] O " + v.kageTitle + " de " + v.fullName + " foi morto!", ChatFormatting.DARK_PURPLE);
        }
        for (NinjaWarsData.War w : d.wars) {
            if (w.phase < 1) continue;
            if (w.attSide.contains(v)) w.attStrength -= r.strength;
            else if (w.defSide.contains(v)) w.defStrength -= r.strength;
        }
        d.setDirty();
    }

    // ------------------------------------------------------------------ população
    public static BlockPos surface(ServerLevel level, BlockPos near, int spread, RandomSource rnd) {
        int x = near.getX() + rnd.nextInt(spread * 2 + 1) - spread, z = near.getZ() + rnd.nextInt(spread * 2 + 1) - spread;
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) return null;
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
    }

    /** Id do personagem do mod Narutoto que representa este rank na vila (null = usar nosso ninja). */
    private static String modEntity(Village v, Rank r) {
        return switch (r) {
            case GENIN -> v.id + "_genin";
            case CHUNIN -> v.id + "_chunin";
            case JONIN, SPECIAL_JONIN -> v.id + "_jonin";
            case ANBU -> v == Village.KONOHA ? "konoha_anbu" : v.id + "_jonin";
            case KAGE -> v == Village.KONOHA ? "tsunade_npc" : v == Village.SUNA ? "gaara_npc" : null;
            default -> null;
        };
    }

    public static Mob spawn(ServerLevel level, Village v, Rank r, Role role, BlockPos pos, BlockPos home) {
        String id = modEntity(v, r);
        if (id != null) {
            Mob m = spawnMod(level, id, v, r, role, pos, home);
            if (m != null) return m;
        }
        NinjaEntity n = ModRegistry.NINJA.get().create(level);
        if (n == null) return null;
        n.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360f, 0);
        n.setup(v, r, role, home);
        level.addFreshEntity(n);
        return n;
    }

    private static Mob spawnMod(ServerLevel level, String id, Village v, Rank r, Role role, BlockPos pos, BlockPos home) {
        ResourceLocation rl = new ResourceLocation("narutoto", id);
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(rl)) return null;
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(rl);
        Entity e = type == null ? null : type.create(level);
        if (!(e instanceof Mob m)) { if (e != null) e.discard(); return null; }
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360f, 0);
        try {
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, null, null);
        } catch (Exception ignored) { }
        NinjaInfo.tag(m, v, r, role, home);
        m.setPersistenceRequired();
        AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && r.health > hp.getBaseValue()) { hp.setBaseValue(r.health); m.setHealth((float) r.health); }
        level.addFreshEntity(m);
        return m;
    }

    private static void ensureGarrison(ServerLevel level, NinjaWarsData d, Village v) {
        BlockPos c = d.center(v);
        if (c == null || !level.hasChunkAt(c)) return;
        if (!boardAlive(level, d, v)) return;
        RandomSource rnd = level.random;
        List<Mob> all = level.getEntitiesOfClass(Mob.class, new AABB(c).inflate(90, 60, 90),
                n -> NinjaInfo.isActor(n) && NinjaInfo.village(n) == v && NinjaInfo.role(n) != Role.ATTACKER && NinjaInfo.role(n) != Role.DEFENDER);
        int guards = 0, patrol = 0, students = 0;
        boolean kage = false;
        for (Mob n : all) {
            Rank r = NinjaInfo.rank(n);
            if (r == Rank.KAGE) kage = true;
            else if (NinjaInfo.role(n) == Role.GUARD) guards++;
            else if (r == Rank.STUDENT) students++;
            else patrol++;
        }
        long t = level.getGameTime();
        if (!kage && t >= d.kageRespawn[v.ordinal()]) {
            spawn(level, v, Rank.KAGE, Role.GUARD, c.offset(0, 0, 2), c);
            return;
        }
        if (d.warInvolving(v) != null) return;
        int budget = 3;
        while (budget-- > 0) {
            if (guards < 6) {
                BlockPos post = guards < 4 ? gate(c, guards) : c.offset(guards == 4 ? -3 : 3, 0, 3);
                BlockPos g = guards < 4 ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, post) : post;
                spawn(level, v, guards < 4 ? (rnd.nextBoolean() ? Rank.CHUNIN : Rank.JONIN) : Rank.ANBU, Role.GUARD, g, g);
                guards++;
            } else if (patrol < 6) {
                BlockPos p = surface(level, c, 20, rnd);
                if (p != null) spawn(level, v, Rank.randomMilitary(rnd), Role.PATROL, p, c);
                patrol++;
            } else if (students < 3) {
                BlockPos p = surface(level, c, 15, rnd);
                if (p != null) spawn(level, v, Rank.STUDENT, Role.PATROL, p, c);
                students++;
            } else break;
        }
    }
}

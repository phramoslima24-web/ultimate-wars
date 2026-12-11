package com.ninjawars.war;

import com.ninjawars.Village;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Estado global: centros das vilas, diplomacia, guerras ativas. */
public class NinjaWarsData extends SavedData {
    public static final String NAME = "narutoninjawars_data";
    // ordem: KONOHA, SUNA, KIRI, KUMO, IWA
    private static final int[][] DEFAULT_REL = {
            {0, 40, -10, -10, -25},
            {40, 0, -5, -10, -20},
            {-10, -5, 0, -15, -30},
            {-10, -10, -15, 0, -35},
            {-25, -20, -30, -35, 0}};

    public final BlockPos[] centers = new BlockPos[5];
    public final int[][] rel = new int[5][5];
    public final long[] kageRespawn = new long[5];
    public final long[][] lastWarEnd = new long[5][5];
    public final List<War> wars = new ArrayList<>();
    // construção automática das vilas
    public final BlockPos[] planned = new BlockPos[5], boards = new BlockPos[5];
    public final int[] stage = new int[5];
    public final boolean[] exact = new boolean[5], fallen = new boolean[5];
    public final int[] attempts = new int[5]; // não persistido
    public boolean autoInit;

    public static class War {
        public Village attacker, defender;
        public EnumSet<Village> attSide = EnumSet.noneOf(Village.class), defSide = EnumSet.noneOf(Village.class);
        public int attStrength = 100, defStrength = 100;
        public long startTick, phaseTick, lastWave;
        public int phase; // 0 = preparação, 1 = ativa
        public String reason = "";

        public boolean involves(Village v) { return attSide.contains(v) || defSide.contains(v); }

        static int mask(EnumSet<Village> s) { int m = 0; for (Village v : s) m |= 1 << v.ordinal(); return m; }
        static EnumSet<Village> unmask(int m) {
            EnumSet<Village> s = EnumSet.noneOf(Village.class);
            for (Village v : Village.values()) if ((m & (1 << v.ordinal())) != 0) s.add(v);
            return s;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("A", attacker.ordinal()); t.putInt("D", defender.ordinal());
            t.putInt("AS", mask(attSide)); t.putInt("DS", mask(defSide));
            t.putInt("AStr", attStrength); t.putInt("DStr", defStrength);
            t.putLong("Start", startTick); t.putLong("PT", phaseTick); t.putLong("LW", lastWave);
            t.putInt("Phase", phase); t.putString("Reason", reason);
            return t;
        }

        static War load(CompoundTag t) {
            War w = new War();
            w.attacker = Village.byIndex(t.getInt("A")); w.defender = Village.byIndex(t.getInt("D"));
            w.attSide = unmask(t.getInt("AS")); w.defSide = unmask(t.getInt("DS"));
            w.attStrength = t.getInt("AStr"); w.defStrength = t.getInt("DStr");
            w.startTick = t.getLong("Start"); w.phaseTick = t.getLong("PT"); w.lastWave = t.getLong("LW");
            w.phase = t.getInt("Phase"); w.reason = t.getString("Reason");
            return w;
        }
    }

    public NinjaWarsData() {
        for (int i = 0; i < 5; i++) {
            System.arraycopy(DEFAULT_REL[i], 0, rel[i], 0, 5);
            for (int j = 0; j < 5; j++) lastWarEnd[i][j] = -1_000_000L;
        }
    }

    public static NinjaWarsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(NinjaWarsData::load, NinjaWarsData::new, NAME);
    }

    public static int defaultRel(Village a, Village b) { return DEFAULT_REL[a.ordinal()][b.ordinal()]; }
    public BlockPos center(Village v) { return centers[v.ordinal()]; }
    public int rel(Village a, Village b) { return rel[a.ordinal()][b.ordinal()]; }

    public void addRel(Village a, Village b, int delta) {
        if (a == b) return;
        rel[a.ordinal()][b.ordinal()] = Math.max(-100, Math.min(100, rel[a.ordinal()][b.ordinal()] + delta));
        setDirty();
    }

    public void setRel(Village a, Village b, int value) {
        rel[a.ordinal()][b.ordinal()] = Math.max(-100, Math.min(100, value));
        setDirty();
    }

    /** Estão em combate ativo (fase 1), em lados opostos? */
    public boolean atWar(Village a, Village b) {
        if (a == b) return false;
        for (War w : wars) {
            if (w.phase < 1) continue;
            if ((w.attSide.contains(a) && w.defSide.contains(b)) || (w.attSide.contains(b) && w.defSide.contains(a))) return true;
        }
        return false;
    }

    public War warInvolving(Village v) {
        for (War w : wars) if (w.involves(v)) return w;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        for (int i = 0; i < 5; i++) if (centers[i] != null) tag.putLong("c" + i, centers[i].asLong());
        int[] flat = new int[25]; long[] last = new long[25];
        for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) { flat[i * 5 + j] = rel[i][j]; last[i * 5 + j] = lastWarEnd[i][j]; }
        tag.putIntArray("rel", flat);
        tag.putLongArray("last", last);
        tag.putLongArray("kage", kageRespawn);
        ListTag list = new ListTag();
        for (War w : wars) list.add(w.save());
        tag.put("wars", list);
        int ex = 0, fa = 0;
        for (int i = 0; i < 5; i++) {
            if (planned[i] != null) tag.putLong("p" + i, planned[i].asLong());
            if (boards[i] != null) tag.putLong("b" + i, boards[i].asLong());
            if (exact[i]) ex |= 1 << i;
            if (fallen[i]) fa |= 1 << i;
        }
        tag.putIntArray("stage", stage);
        tag.putInt("exact", ex); tag.putInt("fallen", fa); tag.putBoolean("auto", autoInit);
        return tag;
    }

    public static NinjaWarsData load(CompoundTag tag) {
        NinjaWarsData d = new NinjaWarsData();
        for (int i = 0; i < 5; i++) if (tag.contains("c" + i)) d.centers[i] = BlockPos.of(tag.getLong("c" + i));
        int[] flat = tag.getIntArray("rel"); long[] last = tag.getLongArray("last"); long[] kage = tag.getLongArray("kage");
        for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) {
            if (flat.length == 25) d.rel[i][j] = flat[i * 5 + j];
            if (last.length == 25) d.lastWarEnd[i][j] = last[i * 5 + j];
        }
        if (kage.length == 5) System.arraycopy(kage, 0, d.kageRespawn, 0, 5);
        ListTag list = tag.getList("wars", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) d.wars.add(War.load(list.getCompound(i)));
        int ex = tag.getInt("exact"), fa = tag.getInt("fallen");
        int[] st = tag.getIntArray("stage");
        for (int i = 0; i < 5; i++) {
            if (tag.contains("p" + i)) d.planned[i] = BlockPos.of(tag.getLong("p" + i));
            if (tag.contains("b" + i)) d.boards[i] = BlockPos.of(tag.getLong("b" + i));
            d.exact[i] = (ex & (1 << i)) != 0; d.fallen[i] = (fa & (1 << i)) != 0;
            if (st.length == 5) d.stage[i] = st[i];
        }
        d.autoInit = tag.getBoolean("auto");
        return d;
    }
}

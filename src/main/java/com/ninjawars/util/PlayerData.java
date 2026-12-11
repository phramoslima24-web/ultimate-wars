package com.ninjawars.util;

import com.ninjawars.Village;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

public final class PlayerData {
    private static final String KEY = "narutoninjawars";
    private PlayerData() {}

    public static CompoundTag tag(Player p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!root.contains(Player.PERSISTED_NBT_TAG, 10)) root.put(Player.PERSISTED_NBT_TAG, persisted);
        CompoundTag nw = persisted.getCompound(KEY);
        if (!persisted.contains(KEY, 10)) persisted.put(KEY, nw);
        return nw;
    }

    public static Village village(Player p) {
        CompoundTag t = tag(p);
        if (!t.contains("Village", 3)) return null;
        int i = t.getInt("Village");
        return i < 0 ? null : Village.byIndex(i);
    }

    public static void setVillage(Player p, Village v) { tag(p).putInt("Village", v == null ? -1 : v.ordinal()); }
    public static int done(Player p) { return tag(p).getInt("Done"); }
    public static void addDone(Player p) { tag(p).putInt("Done", done(p) + 1); }

    public static String rankName(int done) {
        if (done < 2) return "Genin";
        if (done < 6) return "Chunin";
        if (done < 12) return "Jonin";
        if (done < 20) return "Jonin Especial";
        return "ANBU";
    }

    public static CompoundTag mission(Player p) {
        CompoundTag t = tag(p);
        return t.contains("Mission", 10) ? t.getCompound("Mission") : null;
    }

    public static void setMission(Player p, CompoundTag m) {
        if (m == null) tag(p).remove("Mission"); else tag(p).put("Mission", m);
    }

    public static void setWanted(Player p, Village v, long until) { tag(p).putLong("Wanted" + v.ordinal(), until); }
    public static boolean wanted(Player p, Village v, long now) { return tag(p).getLong("Wanted" + v.ordinal()) > now; }
}

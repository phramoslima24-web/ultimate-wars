package com.ninjawars.war;

import com.ninjawars.ModRegistry;
import com.ninjawars.Village;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

/**
 * Constrói a vila em ETAPAS (uma por vez, só com jogador perto) para não pesar o servidor:
 * etapa 0 = quartel-general, 1-4 = portões, 5+ = casas (estruturas do Narutoto quando existem).
 */
public final class HqBuilder {
    private HqBuilder() {}

    public static final int HOUSES = 8, TOTAL = 5 + HOUSES;

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(new ResourceLocation(id)); }
    private static void set(ServerLevel l, int x, int y, int z, BlockState s) { l.setBlock(new BlockPos(x, y, z), s, 2); }
    private static int h(ServerLevel l, int x, int z) { return l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); }

    private static boolean loaded(ServerLevel l, int x, int z, int r) {
        return l.hasChunkAt(new BlockPos(x - r, 64, z - r)) && l.hasChunkAt(new BlockPos(x + r, 64, z - r))
                && l.hasChunkAt(new BlockPos(x - r, 64, z + r)) && l.hasChunkAt(new BlockPos(x + r, 64, z + r));
    }

    private static boolean flat(ServerLevel l, int x, int z, int r, int maxDiff) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int[] s : new int[][]{{0, 0}, {r, r}, {-r, r}, {r, -r}, {-r, -r}}) {
            int hh = h(l, x + s[0], z + s[1]);
            min = Math.min(min, hh); max = Math.max(max, hh);
            if (!l.getBlockState(new BlockPos(x + s[0], hh - 1, z + s[1])).getFluidState().isEmpty()) return false;
        }
        return max - min <= maxDiff;
    }

    private static void foundation(ServerLevel l, int x, int top, int z) {
        BlockState fill = Blocks.STONE_BRICKS.defaultBlockState();
        for (int i = 0; i < 10; i++) {
            BlockPos p = new BlockPos(x, top - i, z);
            BlockState s = l.getBlockState(p);
            if (s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty()) l.setBlock(p, fill, 2); else break;
        }
    }

    /** Executa uma etapa. Retorna true se concluída (ou dispensada); false para tentar de novo depois. */
    public static boolean buildStage(ServerLevel l, NinjaWarsData d, Village v, int stage) {
        int o = v.ordinal();
        if (stage == 0) return buildHq(l, d, v);
        BlockPos c = d.centers[o];
        if (c == null) return true;
        if (stage <= 4) return buildGate(l, v, WarManager.gate(c, stage - 1), stage <= 2);
        return buildHouse(l, v, c, stage - 5);
    }

    private static boolean buildHq(ServerLevel l, NinjaWarsData d, Village v) {
        int o = v.ordinal();
        BlockPos p = d.planned[o];
        if (p == null) return true;
        if (!loaded(l, p.getX(), p.getZ(), 9)) return false;
        if (!d.exact[o] && !flat(l, p.getX(), p.getZ(), 6, 4) && d.attempts[o] < 12) {
            d.attempts[o]++;
            double a = d.attempts[o] * 1.7;
            d.planned[o] = new BlockPos(p.getX() + (int) (Math.cos(a) * 24), 0, p.getZ() + (int) (Math.sin(a) * 24));
            d.setDirty();
            return false;
        }
        int y = d.exact[o] ? p.getY() : h(l, p.getX(), p.getZ());
        BlockPos c = new BlockPos(p.getX(), y, p.getZ());
        buildCore(l, v, c);
        d.centers[o] = c;
        d.boards[o] = c.offset(0, 0, -3);
        d.fallen[o] = false;
        d.setDirty();
        return true;
    }

    private static void buildCore(ServerLevel l, Village v, BlockPos c) {
        BlockState wall = block(v.wallBlock).defaultBlockState(), roof = block(v.roofBlock).defaultBlockState();
        BlockState floor = Blocks.STONE_BRICKS.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        BlockState log = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), glass = Blocks.GLASS_PANE.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        int cx = c.getX(), y = c.getY(), cz = c.getZ();
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            if (ax <= 5 && az <= 5) {
                foundation(l, cx + dx, y - 2, cz + dz);
                set(l, cx + dx, y - 1, cz + dz, floor);
                for (int dy = 0; dy <= 3; dy++) {
                    boolean edge = Math.max(ax, az) == 5;
                    BlockState s = air;
                    if (edge) s = (ax == 5 && az == 5) ? log : wall;
                    if (edge && dy >= 1 && dy <= 2 && (ax == 3 || az == 3) && (ax == 5 || az == 5)) s = glass;
                    set(l, cx + dx, y + dy, cz + dz, s);
                }
            }
            set(l, cx + dx, y + 4, cz + dz, roof);
        }
        for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 2; dy++) set(l, cx + dx, y + dy, cz + 5, air);
        for (int sx : new int[]{-4, 4}) for (int sz : new int[]{-4, 4}) set(l, cx + sx, y + 3, cz + sz, lantern);
        set(l, cx, y, cz - 3, ModRegistry.MISSION_BOARD.get().defaultBlockState());
    }

    private static boolean buildGate(ServerLevel l, Village v, BlockPos pos, boolean alongZ) {
        if (!loaded(l, pos.getX(), pos.getZ(), 4)) return false;
        BlockPos g = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        BlockState wall = block(v.wallBlock).defaultBlockState(), beam = block(v.roofBlock).defaultBlockState();
        for (int o = -2; o <= 2; o++) {
            int x = g.getX() + (alongZ ? 0 : o), z = g.getZ() + (alongZ ? o : 0);
            if (Math.abs(o) == 2) for (int dy = 0; dy < 5; dy++) set(l, x, g.getY() + dy, z, wall);
            set(l, x, g.getY() + 5, z, beam);
        }
        return true;
    }

    private static String templateName(Village v, int idx) {
        return switch (v) {
            case KONOHA -> "konoha_village_house" + (1 + idx % 5);
            case SUNA -> "suna_village_house" + (1 + idx % 4);
            case KUMO -> "kumo_village_house" + (1 + idx % 4);
            default -> null; // Kiri e Iwa não têm casas no Narutoto: usamos casa gerada
        };
    }

    private static boolean buildHouse(ServerLevel l, Village v, BlockPos c, int idx) {
        double ang = idx * (Math.PI * 2 / HOUSES) + 0.4;
        int rad = 24 + (idx % 2) * 10;
        int x = c.getX() + (int) (Math.cos(ang) * rad), z = c.getZ() + (int) (Math.sin(ang) * rad);
        StructureTemplate t = null;
        String name = templateName(v, idx);
        if (name != null) t = l.getStructureManager().get(new ResourceLocation("narutoto", name)).orElse(null);
        int sx = 7, sz = 7;
        if (t != null) {
            sx = t.getSize().getX(); sz = t.getSize().getZ();
            if (sx > 40 || sz > 40) t = null;
        }
        int half = Math.max(sx, sz) / 2 + 2;
        if (!loaded(l, x, z, half)) return false;
        if (!flat(l, x, z, Math.max(2, Math.min(sx, sz) / 2 - 1), 4)) return true; // terreno ruim: pula esta casa
        int y = h(l, x, z);
        if (t != null) {
            BlockPos origin = new BlockPos(x - sx / 2, y - 1, z - sz / 2);
            StructurePlaceSettings s = new StructurePlaceSettings().setIgnoreEntities(false)
                    .addProcessor(new BlockIgnoreProcessor(List.of(Blocks.JIGSAW, Blocks.STRUCTURE_BLOCK)));
            t.placeInWorld(l, origin, origin, s, l.random, 2);
        } else {
            genericHouse(l, v, x, y, z);
        }
        return true;
    }

    private static void genericHouse(ServerLevel l, Village v, int cx, int y, int cz) {
        BlockState wall = block(v.wallBlock).defaultBlockState(), roof = block(v.roofBlock).defaultBlockState();
        BlockState floor = Blocks.SPRUCE_PLANKS.defaultBlockState(), air = Blocks.AIR.defaultBlockState(), glass = Blocks.GLASS_PANE.defaultBlockState();
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            if (ax <= 3 && az <= 3) {
                foundation(l, cx + dx, y - 2, cz + dz);
                set(l, cx + dx, y - 1, cz + dz, floor);
                boolean edge = Math.max(ax, az) == 3;
                for (int dy = 0; dy <= 3; dy++) {
                    BlockState s = edge ? wall : air;
                    if (edge && dy >= 1 && dy <= 2 && (dx == 0 || dz == 0) && !(dz == 3 && dx == 0)) s = glass;
                    set(l, cx + dx, y + dy, cz + dz, s);
                }
            }
            set(l, cx + dx, y + 4, cz + dz, roof);
        }
        for (int dy = 0; dy <= 1; dy++) set(l, cx, y + dy, cz + 3, air);
        set(l, cx, y + 3, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }
}

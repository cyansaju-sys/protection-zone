package dev.protectonzone.region;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Detecta una construcción: bloques "no naturales" conectados (incluso en diagonal)
 * que tocan el bloque protector. Ignora tierra, piedra natural, hojas, líquidos, etc.
 */
public final class StructureDetector {

    /** Límites de la estructura encontrada. */
    public record Result(int count, int minX, int maxX, int minY, int maxY, int minZ, int maxZ, boolean truncated) {
        public boolean found() { return count > 0; }
    }

    private StructureDetector() {
    }

    /**
     * @param core        el bloque protector
     * @param horizontal  distancia máxima en X/Z desde el protector que se escanea
     * @param up          distancia máxima hacia arriba
     * @param down        distancia máxima hacia abajo
     * @param maxBlocks   tope de bloques a recorrer (evita lag)
     */
    public static Result detect(Block core, int horizontal, int up, int down, int maxBlocks) {
        World world = core.getWorld();
        int cx = core.getX(), cy = core.getY(), cz = core.getZ();
        int minY = Math.max(world.getMinHeight(), cy - down);
        int maxY = Math.min(world.getMaxHeight() - 1, cy + up);

        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        seen.add(key(cx, cy, cz));
        queue.add(new int[]{cx, cy, cz});

        int count = 0;
        int loX = cx, hiX = cx, loY = cy, hiY = cy, loZ = cz, hiZ = cz;
        boolean truncated = false;
        boolean first = true;

        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            if (!first) {
                if (count >= maxBlocks) {
                    truncated = true;
                    break;
                }
                count++;
                loX = Math.min(loX, c[0]); hiX = Math.max(hiX, c[0]);
                loY = Math.min(loY, c[1]); hiY = Math.max(hiY, c[1]);
                loZ = Math.min(loZ, c[2]); hiZ = Math.max(hiZ, c[2]);
            }
            first = false;

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int x = c[0] + dx, y = c[1] + dy, z = c[2] + dz;
                        if (Math.abs(x - cx) > horizontal || Math.abs(z - cz) > horizontal
                                || y < minY || y > maxY) continue;
                        if (!seen.add(key(x, y, z))) continue;
                        if (isBuilt(world.getBlockAt(x, y, z).getType())) {
                            queue.add(new int[]{x, y, z});
                        }
                    }
                }
            }
        }
        return new Result(count, loX, hiX, loY, hiY, loZ, hiZ, truncated);
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    /** ¿Es un bloque puesto por un jugador (no terreno ni vegetación)? */
    private static boolean isBuilt(Material m) {
        if (m.isAir() || !m.isSolid()) return false;
        if (Tag.LEAVES.isTagged(m) || Tag.DIRT.isTagged(m) || Tag.BASE_STONE_OVERWORLD.isTagged(m)
                || Tag.BASE_STONE_NETHER.isTagged(m) || Tag.SAND.isTagged(m) || Tag.ICE.isTagged(m)
                || Tag.SNOW.isTagged(m) || Tag.DRIPSTONE_REPLACEABLE.isTagged(m)
                || Tag.CORAL_BLOCKS.isTagged(m)) return false;
        String n = m.name();
        if (n.endsWith("_ORE") || n.endsWith("_LEAVES")) return false;
        return switch (m) {
            case STONE, DEEPSLATE, GRAVEL, CLAY, GRASS_BLOCK, DIRT_PATH, PODZOL, MYCELIUM, MUD, FARMLAND,
                 BEDROCK, NETHERRACK, END_STONE, TUFF, CALCITE, DRIPSTONE_BLOCK, MOSS_BLOCK, PACKED_ICE,
                 BLUE_ICE, OBSIDIAN, AMETHYST_BLOCK, BUDDING_AMETHYST, BASALT, BLACKSTONE, MAGMA_BLOCK,
                 SOUL_SAND, SOUL_SOIL, WARPED_NYLIUM, CRIMSON_NYLIUM, SCULK -> false;
            default -> true;
        };
    }
}

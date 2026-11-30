package dev.protectonzone.region;

import dev.protectonzone.BloqueProtector;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

/**
 * Guarda todas las zonas y permite buscarlas rápido mediante un índice por chunks.
 */
public final class RegionManager {

    private final BloqueProtector plugin;
    private final File file;
    private final Map<UUID, Region> regions = new LinkedHashMap<>();
    /** mundo -> (clave de chunk -> zonas que tocan ese chunk) */
    private final Map<String, Map<Long, List<Region>>> index = new HashMap<>();

    public RegionManager(BloqueProtector plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "regiones.yml");
    }

    // ---------------- Búsqueda ----------------

    public Region getAt(Location loc) {
        if (loc.getWorld() == null) return null;
        return getAt(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    public Region getAt(Block block) {
        return getAt(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    public Region getAt(String world, int x, int y, int z) {
        Map<Long, List<Region>> worldIndex = index.get(world);
        if (worldIndex == null) return null;
        List<Region> list = worldIndex.get(chunkKey(x >> 4, z >> 4));
        if (list == null) return null;
        for (Region r : list) {
            if (r.contains(world, x, y, z)) return r;
        }
        return null;
    }

    /** Devuelve la zona cuyo bloque protector es este bloque, o null. */
    public Region getByCore(Block block) {
        Region r = getAt(block);
        return (r != null && r.isCore(block)) ? r : null;
    }

    /** Primera zona que se cruza con el área indicada, o null si está libre. */
    public Region findOverlap(String world, int minX, int maxX, int minZ, int maxZ) {
        return findOverlap(world, minX, maxX, minZ, maxZ, null);
    }

    /** Igual que {@link #findOverlap(String, int, int, int, int)}, pero ignorando la zona `ignore`. */
    public Region findOverlap(String world, int minX, int maxX, int minZ, int maxZ, Region ignore) {
        Map<Long, List<Region>> worldIndex = index.get(world);
        if (worldIndex == null) return null;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                List<Region> list = worldIndex.get(chunkKey(cx, cz));
                if (list == null) continue;
                for (Region r : list) {
                    if (r != ignore && r.overlaps(world, minX, maxX, minZ, maxZ)) return r;
                }
            }
        }
        return null;
    }

    public List<Region> getOwnedBy(UUID owner) {
        List<Region> out = new ArrayList<>();
        for (Region r : regions.values()) {
            if (r.isOwner(owner)) out.add(r);
        }
        return out;
    }

    public Collection<Region> all() {
        return Collections.unmodifiableCollection(regions.values());
    }

    // ---------------- Cambios ----------------

    public void add(Region region) {
        regions.put(region.getId(), region);
        indexRegion(region);
        save();
    }

    public void remove(Region region) {
        regions.remove(region.getId());
        unindexRegion(region);
        save();
    }

    /** Cambia el tamaño de una zona y actualiza el índice. El llamador debe haber comprobado que no se cruza con otras. */
    public void resize(Region region, int north, int south, int east, int west, int depth) {
        unindexRegion(region);
        region.resize(north, south, east, west, depth);
        indexRegion(region);
        save();
    }

    // ---------------- Índice ----------------

    private static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    private void indexRegion(Region r) {
        Map<Long, List<Region>> worldIndex = index.computeIfAbsent(r.getWorld(), k -> new HashMap<>());
        for (int cx = r.minX() >> 4; cx <= r.maxX() >> 4; cx++) {
            for (int cz = r.minZ() >> 4; cz <= r.maxZ() >> 4; cz++) {
                worldIndex.computeIfAbsent(chunkKey(cx, cz), k -> new ArrayList<>()).add(r);
            }
        }
    }

    private void unindexRegion(Region r) {
        Map<Long, List<Region>> worldIndex = index.get(r.getWorld());
        if (worldIndex == null) return;
        for (int cx = r.minX() >> 4; cx <= r.maxX() >> 4; cx++) {
            for (int cz = r.minZ() >> 4; cz <= r.maxZ() >> 4; cz++) {
                long key = chunkKey(cx, cz);
                List<Region> list = worldIndex.get(key);
                if (list == null) continue;
                list.remove(r);
                if (list.isEmpty()) worldIndex.remove(key);
            }
        }
    }

    // ---------------- Guardado ----------------

    public void load() {
        regions.clear();
        index.clear();
        if (!file.exists()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("regiones");
        if (root == null) return;

        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) continue;
            try {
                int width = s.contains("ancho") ? s.getInt("ancho") : s.getInt("radio") * 2 + 1;
                int length = s.contains("largo") ? s.getInt("largo") : s.getInt("radio") * 2 + 1;
                boolean sides = s.contains("norte");
                Region r = sides ? new Region(
                        UUID.fromString(key),
                        UUID.fromString(Objects.requireNonNull(s.getString("dueno"))),
                        s.getString("nombre-dueno", "?"),
                        Objects.requireNonNull(s.getString("mundo")),
                        s.getInt("x"), s.getInt("y"), s.getInt("z"),
                        s.getInt("norte"), s.getInt("sur"), s.getInt("este"), s.getInt("oeste"),
                        s.getInt("profundidad"),
                        s.getString("tipo", ""),
                        s.getLong("creado")) : new Region(
                        UUID.fromString(key),
                        UUID.fromString(Objects.requireNonNull(s.getString("dueno"))),
                        s.getString("nombre-dueno", "?"),
                        Objects.requireNonNull(s.getString("mundo")),
                        s.getInt("x"), s.getInt("y"), s.getInt("z"),
                        width, length,
                        s.getInt("profundidad"),
                        s.getString("tipo", ""),
                        s.getLong("creado"));
                for (String t : s.getStringList("confiados")) { // formato antiguo
                    r.trust(UUID.fromString(t));
                }
                for (ZonePerm perm : parsePerms(s.getStringList("visitantes"))) {
                    r.setVisitorPerm(perm, true);
                }
                ConfigurationSection players = s.getConfigurationSection("jugadores");
                if (players != null) {
                    for (String u : players.getKeys(false)) {
                        r.setPlayerPerms(UUID.fromString(u), parsePerms(players.getStringList(u)));
                    }
                }
                regions.put(r.getId(), r);
                indexRegion(r);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo cargar la zona " + key, e);
            }
        }
        plugin.getLogger().info("Cargadas " + regions.size() + " zonas protegidas.");
    }

    /** Lee permisos guardados; el formato antiguo ROMPER + COLOCAR pasa a CONSTRUIR (solo si estaban los dos). */
    private static Set<ZonePerm> parsePerms(List<String> names) {
        Set<ZonePerm> out = EnumSet.noneOf(ZonePerm.class);
        for (String v : names) {
            ZonePerm perm = parsePerm(v);
            if (perm != null) out.add(perm);
        }
        if (names.contains("ROMPER") && names.contains("COLOCAR")) out.add(ZonePerm.CONSTRUIR);
        return out;
    }

    private static ZonePerm parsePerm(String name) {
        try {
            return ZonePerm.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Region r : regions.values()) {
            String p = "regiones." + r.getId() + ".";
            yaml.set(p + "dueno", r.getOwner().toString());
            yaml.set(p + "nombre-dueno", r.getOwnerName());
            yaml.set(p + "mundo", r.getWorld());
            yaml.set(p + "x", r.getCoreX());
            yaml.set(p + "y", r.getCoreY());
            yaml.set(p + "z", r.getCoreZ());
            yaml.set(p + "ancho", r.getWidth());
            yaml.set(p + "largo", r.getLength());
            yaml.set(p + "norte", r.getNorth());
            yaml.set(p + "sur", r.getSouth());
            yaml.set(p + "este", r.getEast());
            yaml.set(p + "oeste", r.getWest());
            yaml.set(p + "profundidad", r.getDepth());
            yaml.set(p + "tipo", r.getType());
            yaml.set(p + "creado", r.getCreatedAt());
            List<String> visitors = new ArrayList<>();
            for (ZonePerm perm : r.getVisitorPerms()) visitors.add(perm.name());
            yaml.set(p + "visitantes", visitors);
            for (Map.Entry<UUID, EnumSet<ZonePerm>> e : r.getPlayerPerms().entrySet()) {
                List<String> perms = new ArrayList<>();
                for (ZonePerm perm : e.getValue()) perms.add(perm.name());
                yaml.set(p + "jugadores." + e.getKey(), perms);
            }
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "No se pudo guardar regiones.yml", e);
        }
    }
}

package dev.bloqueprotector.region;

import org.bukkit.Location;
import org.bukkit.block.Block;

import java.util.*;

/**
 * Zona protegida creada por un bloque protector.
 * Es un cuadrado centrado en el bloque, que va desde (coreY - profundidad) hasta el cielo.
 * Todo lo que quede por debajo de minY se puede picar libremente.
 */
public final class Region {

    private final UUID id;
    private final UUID owner;
    private String ownerName;
    private final String world;
    private final int coreX, coreY, coreZ;
    private final int radius;
    private final int depth;
    private final String type;
    private final long createdAt;
    /** Permisos que tienen todos los visitantes. */
    private final EnumSet<ZonePerm> visitorPerms = EnumSet.noneOf(ZonePerm.class);
    /** Permisos propios de un jugador (reemplazan a los de los visitantes). */
    private final Map<UUID, EnumSet<ZonePerm>> playerPerms = new HashMap<>();

    public Region(UUID id, UUID owner, String ownerName, String world,
                  int coreX, int coreY, int coreZ, int radius, int depth,
                  String type, long createdAt) {
        this.id = id;
        this.owner = owner;
        this.ownerName = ownerName;
        this.world = world;
        this.coreX = coreX;
        this.coreY = coreY;
        this.coreZ = coreZ;
        this.radius = radius;
        this.depth = depth;
        this.type = type;
        this.createdAt = createdAt;
    }

    // ---- Geometría ----

    public int minX() { return coreX - radius; }
    public int maxX() { return coreX + radius; }
    public int minZ() { return coreZ - radius; }
    public int maxZ() { return coreZ + radius; }
    /** Altura más baja protegida. Por debajo de esto se puede picar. */
    public int minY() { return coreY - depth; }
    public int size() { return radius * 2 + 1; }

    public boolean contains(String worldName, int x, int y, int z) {
        return world.equals(worldName)
                && x >= minX() && x <= maxX()
                && z >= minZ() && z <= maxZ()
                && y >= minY();
    }

    public boolean contains(Location loc) {
        return loc.getWorld() != null
                && contains(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    /**
     * Comprueba si un área cuadrada (en X/Z) se cruza con esta zona.
     * Como todas las zonas llegan hasta el cielo, basta con comparar X/Z.
     */
    public boolean overlaps(String worldName, int x, int z, int r) {
        if (!world.equals(worldName)) return false;
        return x - r <= maxX() && x + r >= minX()
                && z - r <= maxZ() && z + r >= minZ();
    }

    public boolean isCore(Block block) {
        return block.getWorld().getName().equals(world)
                && block.getX() == coreX && block.getY() == coreY && block.getZ() == coreZ;
    }

    // ---- Permisos ----

    public boolean isOwner(UUID uuid) { return owner.equals(uuid); }

    /** Dueño o jugador con todos los permisos. */
    public boolean canBuild(UUID uuid) {
        if (owner.equals(uuid)) return true;
        EnumSet<ZonePerm> set = playerPerms.get(uuid);
        return set != null && set.size() == ZonePerm.values().length;
    }

    public boolean has(UUID uuid, ZonePerm perm) {
        if (owner.equals(uuid)) return true;
        EnumSet<ZonePerm> set = playerPerms.get(uuid);
        return set != null ? set.contains(perm) : visitorPerms.contains(perm);
    }

    /** Da todos los permisos a un jugador. */
    public boolean trust(UUID uuid) {
        if (owner.equals(uuid) || canBuild(uuid)) return false;
        playerPerms.put(uuid, EnumSet.allOf(ZonePerm.class));
        return true;
    }

    /** Quita los permisos propios del jugador (vuelve a los de los visitantes). */
    public boolean untrust(UUID uuid) { return playerPerms.remove(uuid) != null; }

    public void setVisitorPerm(ZonePerm perm, boolean value) {
        if (value) visitorPerms.add(perm); else visitorPerms.remove(perm);
    }

    public boolean hasVisitorPerm(ZonePerm perm) { return visitorPerms.contains(perm); }

    /** Fija un permiso propio para un jugador, partiendo de lo que ya tenía. */
    public void setPlayerPerm(UUID uuid, ZonePerm perm, boolean value) {
        if (owner.equals(uuid)) return;
        EnumSet<ZonePerm> set = playerPerms.get(uuid);
        if (set == null) {
            set = EnumSet.copyOf(visitorPerms);
            playerPerms.put(uuid, set);
        }
        if (value) set.add(perm); else set.remove(perm);
    }

    public void setPlayerPerms(UUID uuid, Collection<ZonePerm> perms) {
        if (owner.equals(uuid)) return;
        EnumSet<ZonePerm> set = EnumSet.noneOf(ZonePerm.class);
        set.addAll(perms);
        playerPerms.put(uuid, set);
    }

    public boolean hasOverride(UUID uuid) { return playerPerms.containsKey(uuid); }

    // ---- Getters ----

    public UUID getId() { return id; }
    public UUID getOwner() { return owner; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getWorld() { return world; }
    public int getCoreX() { return coreX; }
    public int getCoreY() { return coreY; }
    public int getCoreZ() { return coreZ; }
    public int getRadius() { return radius; }
    public int getDepth() { return depth; }
    public String getType() { return type; }
    public long getCreatedAt() { return createdAt; }
    public EnumSet<ZonePerm> getVisitorPerms() { return EnumSet.copyOf(visitorPerms); }

    public Map<UUID, EnumSet<ZonePerm>> getPlayerPerms() { return Collections.unmodifiableMap(playerPerms); }

    /** Jugadores con todos los permisos (los "confiados"). */
    public Set<UUID> getTrusted() {
        Set<UUID> out = new LinkedHashSet<>();
        for (UUID u : playerPerms.keySet()) if (canBuild(u)) out.add(u);
        return out;
    }
}

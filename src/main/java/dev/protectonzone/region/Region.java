package dev.protectonzone.region;

import org.bukkit.Location;
import org.bukkit.block.Block;

import java.util.*;

/**
 * Zona protegida creada por un bloque protector.
 * Es un rectángulo que se extiende desde el bloque hacia el norte (-Z), sur (+Z), este (+X) y oeste (-X),
 * y va desde (coreY - profundidad) hasta el cielo.
 * Todo lo que quede por debajo de minY se puede picar libremente.
 */
public final class Region {

    private final UUID id;
    /** Dueño nulo: zona abandonada (sigue protegida, solo un admin puede reasignarla). */
    public static final UUID NO_OWNER = new UUID(0L, 0L);
    public static final String ABANDONED_NAME = "Área protegida";

    private UUID owner;
    private String ownerName;
    private final String world;
    private final int coreX, coreY, coreZ;
    // Bloques que se extienden desde el protector (sin contarlo) hacia cada lado
    private int north, south, east, west;
    private int depth;
    private final String type;
    private final long createdAt;
    /** Permisos que tienen todos los visitantes. */
    private final EnumSet<ZonePerm> visitorPerms = EnumSet.noneOf(ZonePerm.class);
    /** Permisos propios de un jugador (reemplazan a los de los visitantes). */
    private final Map<UUID, EnumSet<ZonePerm>> playerPerms = new HashMap<>();

    /** Zona centrada en el bloque, con ancho (eje X) y largo (eje Z). */
    public Region(UUID id, UUID owner, String ownerName, String world,
                  int coreX, int coreY, int coreZ, int width, int length, int depth,
                  String type, long createdAt) {
        this(id, owner, ownerName, world, coreX, coreY, coreZ,
                (Math.max(1, length) - 1) / 2, Math.max(1, length) - 1 - (Math.max(1, length) - 1) / 2,
                Math.max(1, width) - 1 - (Math.max(1, width) - 1) / 2, (Math.max(1, width) - 1) / 2,
                depth, type, createdAt);
    }

    public Region(UUID id, UUID owner, String ownerName, String world,
                  int coreX, int coreY, int coreZ, int north, int south, int east, int west, int depth,
                  String type, long createdAt) {
        this.id = id;
        this.owner = owner;
        this.ownerName = ownerName;
        this.world = world;
        this.coreX = coreX;
        this.coreY = coreY;
        this.coreZ = coreZ;
        this.north = Math.max(0, north);
        this.south = Math.max(0, south);
        this.east = Math.max(0, east);
        this.west = Math.max(0, west);
        this.depth = depth;
        this.type = type;
        this.createdAt = createdAt;
    }

    // ---- Geometría ----

    /** Borde mínimo de un lado de tamaño `size` centrado en `core`. */
    public static int minOf(int core, int size) { return core - (size - 1) / 2; }

    public int minX() { return coreX - west; }
    public int maxX() { return coreX + east; }
    public int minZ() { return coreZ - north; }
    public int maxZ() { return coreZ + south; }
    /** Altura más baja protegida. Por debajo de esto se puede picar. */
    public int minY() { return coreY - depth; }
    public String sizeText() { return getWidth() + "x" + getLength(); }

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
    public boolean overlaps(String worldName, int fromX, int toX, int fromZ, int toZ) {
        if (!world.equals(worldName)) return false;
        return fromX <= maxX() && toX >= minX()
                && fromZ <= maxZ() && toZ >= minZ();
    }

    public boolean isCore(Block block) {
        return block.getWorld().getName().equals(world)
                && block.getX() == coreX && block.getY() == coreY && block.getZ() == coreZ;
    }

    /** Cambia la extensión de la zona hacia cada lado y su profundidad. */
    public void resize(int north, int south, int east, int west, int depth) {
        this.north = Math.max(0, north);
        this.south = Math.max(0, south);
        this.east = Math.max(0, east);
        this.west = Math.max(0, west);
        this.depth = Math.max(0, depth);
    }

    // ---- Permisos ----

    public boolean isOwner(UUID uuid) { return !isAbandoned() && owner.equals(uuid); }

    public boolean isAbandoned() { return NO_OWNER.equals(owner); }

    /**
     * El dueño abandona la zona: se mantiene la protección y los permisos concedidos a los visitantes
     * y a jugadores concretos siguen valiendo. Nadie es dueño (el antiguo dueño pasa a ser un visitante más).
     */
    public void abandon() {
        owner = NO_OWNER;
        ownerName = ABANDONED_NAME;
    }

    /** Un admin entrega la zona a otro jugador. */
    public void assignTo(UUID uuid, String name) {
        owner = uuid;
        ownerName = name;
    }

    /** Dueño o jugador con todos los permisos. */
    public boolean canBuild(UUID uuid) {
        if (isOwner(uuid)) return true;
        EnumSet<ZonePerm> set = playerPerms.get(uuid);
        return set != null && set.size() == ZonePerm.values().length;
    }

    public boolean has(UUID uuid, ZonePerm perm) {
        if (isOwner(uuid)) return true;
        EnumSet<ZonePerm> set = playerPerms.get(uuid);
        return set != null ? set.contains(perm) : visitorPerms.contains(perm);
    }

    /** Da todos los permisos a un jugador. */
    public boolean trust(UUID uuid) {
        if (isOwner(uuid) || canBuild(uuid)) return false;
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
        if (isOwner(uuid)) return;
        EnumSet<ZonePerm> set = playerPerms.get(uuid);
        if (set == null) {
            set = EnumSet.copyOf(visitorPerms);
            playerPerms.put(uuid, set);
        }
        if (value) set.add(perm); else set.remove(perm);
    }

    public void setPlayerPerms(UUID uuid, Collection<ZonePerm> perms) {
        if (isOwner(uuid)) return;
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
    public int getWidth() { return west + east + 1; }
    public int getLength() { return north + south + 1; }
    public int getNorth() { return north; }
    public int getSouth() { return south; }
    public int getEast() { return east; }
    public int getWest() { return west; }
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

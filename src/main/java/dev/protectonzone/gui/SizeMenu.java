package dev.protectonzone.gui;

import dev.protectonzone.BloqueProtector;
import dev.protectonzone.item.ProtectorType;
import dev.protectonzone.region.Region;
import dev.protectonzone.region.StructureDetector;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Menú que aparece al colocar un bloque protector: se elige cuánto se extiende la zona hacia el
 * norte, sur, este y oeste (o el tamaño total de golpe) y la profundidad, hasta el máximo del tipo. Si se cierra sin confirmar, el bloque se quita y se devuelve.
 */
public final class SizeMenu implements InventoryHolder {

    private static final Map<UUID, SizeMenu> PENDING = new HashMap<>();
    private static final int MIN_SIZE = 3;
    private static final int[] STEPS = {-5, -1, 1, 5};
    private static final int[] STEP_COLS = {1, 2, 6, 7};
    // Filas: 0 tamaño total, 1 norte, 2 sur, 3 este, 4 oeste, 5 profundidad. Botones en la columna 8.
    private static final int CONFIRM_SLOT = 8;
    private static final int PREVIEW_SLOT = 17;
    private static final int DETECT_SLOT = 26;
    private static final int CANCEL_SLOT = 35;

    private final BloqueProtector plugin;
    private final Player player;
    private final Location blockLoc;
    private final ProtectorType type;
    private final Inventory inventory;
    /** Bloques que se extienden desde el protector hacia cada lado (sin contarlo). */
    private int north, south, east, west, depth;
    private boolean done;
    private boolean previewing;
    /** Zona existente que se está modificando (null si es una colocación nueva). */
    private final Region editing;

    private SizeMenu(BloqueProtector plugin, Player player, Location loc, ProtectorType type, Region editing) {
        this.plugin = plugin;
        this.player = player;
        this.blockLoc = loc;
        this.type = type;
        this.editing = editing;
        if (editing != null) {
            this.north = editing.getNorth();
            this.south = editing.getSouth();
            this.east = editing.getEast();
            this.west = editing.getWest();
            this.depth = editing.getDepth();
        } else {
            int half = (type.size() - 1) / 2;
            this.north = half;
            this.west = half;
            this.south = type.size() - 1 - half;
            this.east = type.size() - 1 - half;
            this.depth = type.depth();
        }
        this.inventory = Bukkit.createInventory(this, 54, plugin.getMessages().plain("tamano-titulo"));
        refresh();
    }

    // ---------------- Ciclo de vida ----------------

    /** Registra la colocación pendiente y abre el menú (al tick siguiente). */
    public static void begin(BloqueProtector plugin, Player player, Block block, ProtectorType type) {
        open(plugin, player, new SizeMenu(plugin, player, block.getLocation(), type, null));
    }

    /** Abre el mismo menú para modificar una zona ya creada (agrandarla o reducirla). */
    public static void beginModify(BloqueProtector plugin, Player player, Region region, ProtectorType type) {
        World w = Bukkit.getWorld(region.getWorld());
        if (w == null) return;
        Location loc = new Location(w, region.getCoreX(), region.getCoreY(), region.getCoreZ());
        open(plugin, player, new SizeMenu(plugin, player, loc, type, region));
    }

    private static void open(BloqueProtector plugin, Player player, SizeMenu menu) {
        cancelPending(player.getUniqueId());
        PENDING.put(player.getUniqueId(), menu);
        menu.startLivePreview();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (PENDING.get(player.getUniqueId()) == menu && player.isOnline()) {
                player.openInventory(menu.inventory);
            }
        });
    }

    /** Dibuja el borde de la zona con los valores actuales mientras la colocación siga pendiente. */
    private void startLivePreview() {
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (done || !player.isOnline() || PENDING.get(player.getUniqueId()) != this) {
                task.cancel();
                return;
            }
            plugin.drawBorder(player, build());
        }, 1L, 10L);
    }

    public static void cancelPending(UUID uuid) {
        SizeMenu menu = PENDING.get(uuid);
        if (menu != null) menu.undo();
    }

    public static void cancelAll() {
        for (SizeMenu menu : new ArrayList<>(PENDING.values())) menu.undo();
    }

    /** Llamado al cerrarse el inventario. */
    public void closed() {
        if (!done && !previewing) undo();
    }

    /** Quita el bloque colocado y devuelve el protector al jugador. */
    private void undo() {
        done = true;
        if (editing != null) { // modificación: no hay bloque que devolver
            PENDING.remove(player.getUniqueId(), this);
            return;
        }
        if (PENDING.remove(player.getUniqueId(), this)) {
            Block b = blockLoc.getBlock();
            if (b.getType() == type.material()) b.setType(Material.AIR);
            if (player.getGameMode() != GameMode.CREATIVE) {
                ItemStack item = plugin.getItems().createItem(type, 1);
                player.getInventory().addItem(item).values()
                        .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
            }
            if (player.isOnline()) plugin.getMessages().send(player, "tamano-cancelado");
        }
    }

    @Override
    public Inventory getInventory() { return inventory; }

    // ---------------- Cálculos ----------------

    private int maxSize() { return type.size(); }
    private int minSize() { return Math.min(MIN_SIZE, maxSize()); }

    private int width() { return west + east + 1; }
    private int length() { return north + south + 1; }

    private Region overlap() {
        return plugin.getRegions().findOverlap(blockLoc.getWorld().getName(),
                blockLoc.getBlockX() - west, blockLoc.getBlockX() + east,
                blockLoc.getBlockZ() - north, blockLoc.getBlockZ() + south, editing);
    }

    private Region build() {
        return new Region(UUID.randomUUID(), player.getUniqueId(), player.getName(),
                blockLoc.getWorld().getName(), blockLoc.getBlockX(), blockLoc.getBlockY(), blockLoc.getBlockZ(),
                north, south, east, west, depth, type.id(), System.currentTimeMillis());
    }

    /** Cambia un lado dentro de los límites (el total del eje entre mínimo y máximo). */
    private int side(int value, int step, int opposite) {
        int lo = Math.max(0, minSize() - 1 - opposite);
        int hi = Math.max(lo, maxSize() - 1 - opposite);
        return clamp(value + step, lo, hi);
    }

    /** Cambia el tamaño total de ambos ejes, repartiendo cada bloque entre los dos lados. */
    private void resize(int step) {
        for (int i = 0; i < Math.abs(step); i++) {
            if (step > 0) {
                if (width() < maxSize()) { if (west < east) west++; else east++; }
                if (length() < maxSize()) { if (north < south) north++; else south++; }
            } else {
                if (width() > minSize()) { if (east > west && east > 0 || west == 0) east--; else west--; }
                if (length() > minSize()) { if (south > north && south > 0 || north == 0) south--; else north--; }
            }
        }
    }

    // ---------------- Interfaz ----------------

    private void refresh() {
        inventory.clear();
        dimension(0, Material.NETHER_STAR, "tamano-total", Math.max(width(), length()), minSize(), maxSize());
        dimension(1, Material.LIGHT_BLUE_STAINED_GLASS_PANE, "tamano-norte", north, 0, maxSize() - 1);
        dimension(2, Material.ORANGE_STAINED_GLASS_PANE, "tamano-sur", south, 0, maxSize() - 1);
        dimension(3, Material.LIME_STAINED_GLASS_PANE, "tamano-este", east, 0, maxSize() - 1);
        dimension(4, Material.YELLOW_STAINED_GLASS_PANE, "tamano-oeste", west, 0, maxSize() - 1);
        dimension(5, Material.BROWN_STAINED_GLASS_PANE, "tamano-profundidad", depth, 0, type.depth());

        Region overlap = overlap();
        TagResolver[] values = {
                Placeholder.unparsed("tamano", width() + "x" + length()),
                Placeholder.unparsed("ancho", String.valueOf(width())),
                Placeholder.unparsed("largo", String.valueOf(length())),
                Placeholder.unparsed("profundidad", String.valueOf(depth)),
                Placeholder.unparsed("y", String.valueOf(blockLoc.getBlockY() - depth)),
                Placeholder.unparsed("dueno", overlap != null ? overlap.getOwnerName() : "")
        };
        inventory.setItem(CONFIRM_SLOT, item(overlap == null ? Material.EMERALD_BLOCK : Material.BARRIER,
                plugin.getMessages().plain(overlap == null ? "tamano-confirmar" : "tamano-ocupado", values),
                List.of(plugin.getMessages().plain("tamano-resumen", values)), 1));
        inventory.setItem(PREVIEW_SLOT, item(Material.ENDER_EYE,
                plugin.getMessages().plain("tamano-previsualizar"),
                List.of(plugin.getMessages().plain("tamano-previsualizar-lore", values)), 1));
        inventory.setItem(DETECT_SLOT, item(Material.SPYGLASS,
                plugin.getMessages().plain("tamano-detectar"),
                List.of(plugin.getMessages().plain("tamano-detectar-lore", values)), 1));
        inventory.setItem(CANCEL_SLOT, item(Material.REDSTONE_BLOCK,
                plugin.getMessages().plain("tamano-cancelar"), List.of(), 1));
    }

    private void dimension(int row, Material icon, String key, int value, int min, int max) {
        TagResolver[] values = {
                Placeholder.unparsed("valor", String.valueOf(value)),
                Placeholder.unparsed("min", String.valueOf(min)),
                Placeholder.unparsed("max", String.valueOf(max))
        };
        int base = row * 9;
        inventory.setItem(base + 4, item(icon, plugin.getMessages().plain(key, values),
                List.of(plugin.getMessages().plain("tamano-limites", values)), Math.max(1, Math.min(64, value))));
        for (int i = 0; i < STEPS.length; i++) {
            int step = STEPS[i];
            inventory.setItem(base + STEP_COLS[i], item(
                    step < 0 ? Material.RED_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE,
                    Component.text((step > 0 ? "+" : "") + step)
                            .color(step < 0 ? net.kyori.adventure.text.format.NamedTextColor.RED
                                    : net.kyori.adventure.text.format.NamedTextColor.GREEN),
                    List.of(), Math.min(64, Math.abs(step))));
        }
    }

    private ItemStack item(Material material, Component name, List<Component> lore, int amount) {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        List<Component> fixed = new ArrayList<>();
        for (Component c : lore) fixed.add(c.decoration(TextDecoration.ITALIC, false));
        meta.lore(fixed);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    // ---------------- Clics ----------------

    public void click(Player p, int slot) {
        if (done || !p.getUniqueId().equals(player.getUniqueId())) return;

        if (slot == CONFIRM_SLOT) {
            confirm();
            return;
        }
        if (slot == PREVIEW_SLOT) {
            preview();
            return;
        }
        if (slot == DETECT_SLOT) {
            detect();
            return;
        }
        if (slot == CANCEL_SLOT) {
            p.closeInventory(); // el evento de cierre deshace la colocación
            return;
        }
        int row = slot / 9, col = slot % 9;
        if (row > 5) return;
        for (int i = 0; i < STEPS.length; i++) {
            if (STEP_COLS[i] != col) continue;
            int step = STEPS[i];
            switch (row) {
                case 0 -> resize(step);
                case 1 -> north = side(north, step, south);
                case 2 -> south = side(south, step, north);
                case 3 -> east = side(east, step, west);
                case 4 -> west = side(west, step, east);
                default -> depth = clamp(depth + step, 0, type.depth());
            }
            refresh();
            return;
        }
    }

    /**
     * Cierra el menú un momento para ver el borde de la zona con los valores actuales
     * (sin guardarla) y lo vuelve a abrir con esos mismos valores.
     */
    private void preview() {
        int seconds = Math.max(1, plugin.getConfig().getInt("previsualizar.segundos", 6));
        Region temp = build();
        previewing = true;
        player.closeInventory();
        plugin.getMessages().send(player, "tamano-previsualizando",
                Placeholder.unparsed("tamano", temp.sizeText()),
                Placeholder.unparsed("segundos", String.valueOf(seconds)));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            previewing = false;
            if (!done && PENDING.get(player.getUniqueId()) == this && player.isOnline()) {
                refresh();
                player.openInventory(inventory);
            }
        }, seconds * 20L);
    }

    /** Escanea la construcción junto al protector y ajusta ancho, largo y profundidad con un margen. */
    private void detect() {
        int margin = Math.max(0, plugin.getConfig().getInt("deteccion.margen", 3));
        int maxBlocks = Math.max(100, plugin.getConfig().getInt("deteccion.max-bloques", 20000));
        int reach = maxSize() - 1;
        StructureDetector.Result r = StructureDetector.detect(blockLoc.getBlock(), reach,
                reach, type.depth() + margin, maxBlocks);
        if (!r.found()) {
            plugin.getMessages().send(player, "estructura-no-encontrada");
            return;
        }
        int cx = blockLoc.getBlockX(), cy = blockLoc.getBlockY(), cz = blockLoc.getBlockZ();
        int needN = Math.max(0, cz - r.minZ() + margin), needS = Math.max(0, r.maxZ() - cz + margin);
        int needE = Math.max(0, r.maxX() - cx + margin), needW = Math.max(0, cx - r.minX() + margin);
        int needD = Math.max(0, cy - r.minY() + margin);

        int[] z = fit(needN, needS);
        int[] x = fit(needW, needE);
        north = z[0];
        south = z[1];
        west = x[0];
        east = x[1];
        depth = clamp(needD, 0, type.depth());
        refresh();

        boolean clamped = north < needN || south < needS || east < needE || west < needW || depth < needD;
        plugin.getMessages().send(player, clamped ? "estructura-recortada" : "estructura-detectada",
                Placeholder.unparsed("bloques", String.valueOf(r.count())),
                Placeholder.unparsed("margen", String.valueOf(margin)),
                Placeholder.unparsed("tamano", width() + "x" + length()));
    }

    /** Ajusta dos lados opuestos para que el total quepa entre el mínimo y el máximo. */
    private int[] fit(int a, int b) {
        while (a + b + 1 > maxSize()) { if (a >= b) a--; else b--; }
        while (a + b + 1 < minSize()) { if (a <= b) a++; else b++; }
        return new int[]{a, b};
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private void confirmModify() {
        if (plugin.getRegions().getByCore(blockLoc.getBlock()) != editing) { // la zona ya no existe
            player.closeInventory();
            return;
        }
        Region overlap = overlap();
        if (overlap != null) {
            plugin.getMessages().send(player, "zona-ocupada",
                    Placeholder.unparsed("dueno", overlap.getOwnerName()));
            return;
        }
        plugin.getRegions().resize(editing, north, south, east, west, depth);
        done = true;
        PENDING.remove(player.getUniqueId(), this);
        player.closeInventory();
        plugin.getMessages().send(player, "zona-modificada", Placeholder.unparsed("tamano", editing.sizeText()));
        plugin.showBorder(player, editing);
    }

    private void confirm() {
        if (editing != null) {
            confirmModify();
            return;
        }
        Block block = blockLoc.getBlock();
        if (block.getType() != type.material()) { // el bloque ya no está
            player.closeInventory();
            return;
        }
        Region overlap = overlap();
        if (overlap != null) {
            plugin.getMessages().send(player, "zona-ocupada",
                    Placeholder.unparsed("dueno", overlap.getOwnerName()));
            return;
        }
        Region region = build();
        plugin.getRegions().add(region);

        done = true;
        PENDING.remove(player.getUniqueId(), this);
        player.closeInventory();
        plugin.getMessages().send(player, "zona-creada",
                Placeholder.unparsed("tamano", region.sizeText()),
                Placeholder.unparsed("y", String.valueOf(region.minY())));
        plugin.showBorder(player, region);
    }
}

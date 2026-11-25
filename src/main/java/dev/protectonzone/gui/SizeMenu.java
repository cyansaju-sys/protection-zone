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
 * Menú que aparece al colocar un bloque protector: se elige ancho, largo y profundidad
 * (hasta el máximo del tipo). Si se cierra sin confirmar, el bloque se quita y se devuelve.
 */
public final class SizeMenu implements InventoryHolder {

    private static final Map<UUID, SizeMenu> PENDING = new HashMap<>();
    private static final int MIN_SIZE = 3;
    private static final int[] STEPS = {-5, -1, 1, 5};
    private static final int[] STEP_COLS = {1, 2, 6, 7};
    private static final int CONFIRM_SLOT = 30;
    private static final int DETECT_SLOT = 31;
    private static final int CANCEL_SLOT = 32;

    private final BloqueProtector plugin;
    private final Player player;
    private final Location blockLoc;
    private final ProtectorType type;
    private final Inventory inventory;
    private int width, length, depth;
    private boolean done;

    private SizeMenu(BloqueProtector plugin, Player player, Block block, ProtectorType type) {
        this.plugin = plugin;
        this.player = player;
        this.blockLoc = block.getLocation();
        this.type = type;
        this.width = type.size();
        this.length = type.size();
        this.depth = type.depth();
        this.inventory = Bukkit.createInventory(this, 36, plugin.getMessages().plain("tamano-titulo"));
        refresh();
    }

    // ---------------- Ciclo de vida ----------------

    /** Registra la colocación pendiente y abre el menú (al tick siguiente). */
    public static void begin(BloqueProtector plugin, Player player, Block block, ProtectorType type) {
        cancelPending(player.getUniqueId());
        SizeMenu menu = new SizeMenu(plugin, player, block, type);
        PENDING.put(player.getUniqueId(), menu);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (PENDING.get(player.getUniqueId()) == menu && player.isOnline()) {
                player.openInventory(menu.inventory);
            }
        });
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
        if (!done) undo();
    }

    /** Quita el bloque colocado y devuelve el protector al jugador. */
    private void undo() {
        done = true;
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

    private int minX() { return Region.minOf(blockLoc.getBlockX(), width); }
    private int minZ() { return Region.minOf(blockLoc.getBlockZ(), length); }

    private Region overlap() {
        return plugin.getRegions().findOverlap(blockLoc.getWorld().getName(),
                minX(), minX() + width - 1, minZ(), minZ() + length - 1);
    }

    // ---------------- Interfaz ----------------

    private void refresh() {
        inventory.clear();
        dimension(0, Material.LIGHT_BLUE_STAINED_GLASS_PANE, "tamano-ancho", width, minSize(), maxSize());
        dimension(1, Material.ORANGE_STAINED_GLASS_PANE, "tamano-largo", length, minSize(), maxSize());
        dimension(2, Material.BROWN_STAINED_GLASS_PANE, "tamano-profundidad", depth, 0, type.depth());

        Region overlap = overlap();
        TagResolver[] values = {
                Placeholder.unparsed("tamano", width + "x" + length),
                Placeholder.unparsed("ancho", String.valueOf(width)),
                Placeholder.unparsed("largo", String.valueOf(length)),
                Placeholder.unparsed("profundidad", String.valueOf(depth)),
                Placeholder.unparsed("y", String.valueOf(blockLoc.getBlockY() - depth)),
                Placeholder.unparsed("dueno", overlap != null ? overlap.getOwnerName() : "")
        };
        inventory.setItem(CONFIRM_SLOT, item(overlap == null ? Material.EMERALD_BLOCK : Material.BARRIER,
                plugin.getMessages().plain(overlap == null ? "tamano-confirmar" : "tamano-ocupado", values),
                List.of(plugin.getMessages().plain("tamano-resumen", values)), 1));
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
        if (slot == DETECT_SLOT) {
            detect();
            return;
        }
        if (slot == CANCEL_SLOT) {
            p.closeInventory(); // el evento de cierre deshace la colocación
            return;
        }
        int row = slot / 9, col = slot % 9;
        if (row > 2) return;
        for (int i = 0; i < STEPS.length; i++) {
            if (STEP_COLS[i] != col) continue;
            switch (row) {
                case 0 -> width = clamp(width + STEPS[i], minSize(), maxSize());
                case 1 -> length = clamp(length + STEPS[i], minSize(), maxSize());
                default -> depth = clamp(depth + STEPS[i], 0, type.depth());
            }
            refresh();
            return;
        }
    }

    /** Escanea la construcción junto al protector y ajusta ancho, largo y profundidad con un margen. */
    private void detect() {
        int margin = Math.max(0, plugin.getConfig().getInt("deteccion.margen", 3));
        int maxBlocks = Math.max(100, plugin.getConfig().getInt("deteccion.max-bloques", 20000));
        int reach = maxSize() / 2 + margin;
        StructureDetector.Result r = StructureDetector.detect(blockLoc.getBlock(), reach,
                reach, type.depth() + margin, maxBlocks);
        if (!r.found()) {
            plugin.getMessages().send(player, "estructura-no-encontrada");
            return;
        }
        int cx = blockLoc.getBlockX(), cy = blockLoc.getBlockY(), cz = blockLoc.getBlockZ();
        // La zona está centrada en el protector, así que se usa la mayor distancia a cada lado
        int needW = 2 * (Math.max(cx - r.minX(), r.maxX() - cx) + margin) + 1;
        int needL = 2 * (Math.max(cz - r.minZ(), r.maxZ() - cz) + margin) + 1;
        int needD = Math.max(0, cy - r.minY() + margin);

        width = clamp(needW, minSize(), maxSize());
        length = clamp(needL, minSize(), maxSize());
        depth = clamp(needD, 0, type.depth());
        refresh();

        boolean clamped = width < needW || length < needL || depth < needD;
        plugin.getMessages().send(player, clamped ? "estructura-recortada" : "estructura-detectada",
                Placeholder.unparsed("bloques", String.valueOf(r.count())),
                Placeholder.unparsed("margen", String.valueOf(margin)),
                Placeholder.unparsed("tamano", width + "x" + length));
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private void confirm() {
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
        Region region = new Region(UUID.randomUUID(), player.getUniqueId(), player.getName(),
                blockLoc.getWorld().getName(), blockLoc.getBlockX(), blockLoc.getBlockY(), blockLoc.getBlockZ(),
                width, length, depth, type.id(), System.currentTimeMillis());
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

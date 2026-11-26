package dev.protectonzone.gui;

import dev.protectonzone.BloqueProtector;
import dev.protectonzone.region.Region;
import dev.protectonzone.region.ZonePerm;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

/** Menú de permisos de una zona: general (visitantes), lista de jugadores y permisos de un jugador. */
public final class ZoneMenu implements InventoryHolder {

    private enum View { MAIN, PLAYERS, PLAYER }

    private static final int[] PERM_SLOTS = {10, 11, 12, 13, 14, 15, 16, 22};
    private static final int PLAYERS_PER_PAGE = 45;

    private final BloqueProtector plugin;
    private final Region region;
    private final View view;
    private final UUID target;
    private final int page;
    private final Inventory inventory;
    /** Jugadores mostrados en la vista PLAYERS, por slot. */
    private final Map<Integer, UUID> playerSlots = new HashMap<>();

    private ZoneMenu(BloqueProtector plugin, Region region, View view, UUID target, int page) {
        this.plugin = plugin;
        this.region = region;
        this.view = view;
        this.target = target;
        this.page = page;
        int size = view == View.PLAYERS ? 54 : 36;
        Component title = switch (view) {
            case MAIN -> plugin.getMessages().plain("menu-titulo");
            case PLAYERS -> plugin.getMessages().plain("menu-titulo-jugadores");
            case PLAYER -> plugin.getMessages().plain("menu-titulo-jugador",
                    Placeholder.unparsed("jugador", nameOf(target)));
        };
        this.inventory = Bukkit.createInventory(this, size, title);
        build();
    }

    // ---------------- Apertura ----------------

    public static void openMain(BloqueProtector plugin, Player p, Region region) {
        p.openInventory(new ZoneMenu(plugin, region, View.MAIN, null, 0).inventory);
    }

    private void openPlayers(Player p, int page) {
        p.openInventory(new ZoneMenu(plugin, region, View.PLAYERS, null, page).inventory);
    }

    private void openPlayer(Player p, UUID who) {
        p.openInventory(new ZoneMenu(plugin, region, View.PLAYER, who, 0).inventory);
    }

    @Override
    public Inventory getInventory() { return inventory; }

    public Region getRegion() { return region; }

    // ---------------- Construcción ----------------

    private void build() {
        switch (view) {
            case MAIN -> {
                ZonePerm[] perms = ZonePerm.values();
                for (int i = 0; i < perms.length; i++) {
                    inventory.setItem(PERM_SLOTS[i], permItem(perms[i], region.hasVisitorPerm(perms[i]), true));
                }
                inventory.setItem(29, button(Material.PLAYER_HEAD, "menu-jugadores", "menu-jugadores-lore"));
                inventory.setItem(31, button(Material.ENDER_EYE, "menu-borde", "menu-borde-lore"));
                inventory.setItem(33, button(Material.BARRIER, "menu-cerrar", null));
                if (!region.isAbandoned()) {
                    inventory.setItem(35, button(Material.RED_BED, "menu-abandonar", "menu-abandonar-lore"));
                }
            }
            case PLAYERS -> {
                List<UUID> list = listedPlayers();
                int from = page * PLAYERS_PER_PAGE;
                for (int i = from; i < Math.min(list.size(), from + PLAYERS_PER_PAGE); i++) {
                    int slot = i - from;
                    playerSlots.put(slot, list.get(i));
                    inventory.setItem(slot, head(list.get(i)));
                }
                if (page > 0) inventory.setItem(48, button(Material.ARROW, "menu-anterior", null));
                inventory.setItem(49, button(Material.BARRIER, "menu-volver", null));
                if (list.size() > from + PLAYERS_PER_PAGE) {
                    inventory.setItem(50, button(Material.ARROW, "menu-siguiente", null));
                }
                if (list.isEmpty()) inventory.setItem(22, button(Material.PAPER, "menu-sin-jugadores", null));
            }
            case PLAYER -> {
                ZonePerm[] perms = ZonePerm.values();
                for (int i = 0; i < perms.length; i++) {
                    inventory.setItem(PERM_SLOTS[i], permItem(perms[i], region.has(target, perms[i]), false));
                }
                inventory.setItem(28, button(Material.EMERALD_BLOCK, "menu-todos", null));
                inventory.setItem(30, button(Material.REDSTONE_BLOCK, "menu-restablecer", "menu-restablecer-lore"));
                inventory.setItem(34, button(Material.ARROW, "menu-volver", null));
            }
        }
    }

    /** Jugadores conectados dentro de la zona + los que ya tienen permisos propios. */
    private List<UUID> listedPlayers() {
        Set<UUID> set = new LinkedHashSet<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!region.isOwner(online.getUniqueId()) && region.contains(online.getLocation())) {
                set.add(online.getUniqueId());
            }
        }
        for (UUID u : region.getPlayerPerms().keySet()) set.add(u);
        return new ArrayList<>(set);
    }

    private ItemStack permItem(ZonePerm perm, boolean enabled, boolean global) {
        ItemStack item = new ItemStack(perm.icon());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(noItalic(Component.text(perm.displayName(), enabled ? NamedTextColor.GREEN : NamedTextColor.RED)
                .decoration(TextDecoration.BOLD, true)));
        List<Component> lore = new ArrayList<>();
        lore.add(noItalic(Component.text(perm.description(), NamedTextColor.GRAY)));
        lore.add(Component.empty());
        lore.add(noItalic(plugin.getMessages().plain(enabled ? "menu-estado-on" : "menu-estado-off")));
        lore.add(noItalic(plugin.getMessages().plain(global ? "menu-clic-global" : "menu-clic-jugador")));
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(enabled);
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack button(Material material, String nameKey, String loreKey) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(noItalic(plugin.getMessages().plain(nameKey)));
        if (loreKey != null) meta.lore(List.of(noItalic(plugin.getMessages().plain(loreKey))));
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack head(UUID uuid) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        OfflinePlayer off = Bukkit.getOfflinePlayer(uuid);
        meta.setOwningPlayer(off);
        meta.displayName(noItalic(Component.text(nameOf(uuid), NamedTextColor.YELLOW)));
        meta.lore(List.of(noItalic(plugin.getMessages().plain(
                region.hasOverride(uuid) ? "menu-jugador-propios" : "menu-jugador-general"))));
        item.setItemMeta(meta);
        return item;
    }

    private static Component noItalic(Component c) {
        return c.decoration(TextDecoration.ITALIC, false);
    }

    private static String nameOf(UUID uuid) {
        if (uuid == null) return "";
        String n = Bukkit.getOfflinePlayer(uuid).getName();
        return n != null ? n : uuid.toString().substring(0, 8);
    }

    // ---------------- Clics ----------------

    public void click(Player p, int slot) {
        // El dueño (o un admin con bypass) es el único que puede cambiar permisos
        if (!region.isOwner(p.getUniqueId()) && !plugin.isBypassing(p)) {
            p.closeInventory();
            return;
        }
        switch (view) {
            case MAIN -> clickMain(p, slot);
            case PLAYERS -> clickPlayers(p, slot);
            case PLAYER -> clickPlayer(p, slot);
        }
    }

    private void clickMain(Player p, int slot) {
        ZonePerm perm = permAt(slot);
        if (perm != null) {
            region.setVisitorPerm(perm, !region.hasVisitorPerm(perm));
            changed(p);
            openMain(plugin, p, region);
        } else if (slot == 29) {
            openPlayers(p, 0);
        } else if (slot == 31) {
            p.closeInventory();
            plugin.showBorder(p, region);
        } else if (slot == 33) {
            p.closeInventory();
        } else if (slot == 35 && !region.isAbandoned()) {
            region.abandon();
            plugin.getRegions().save();
            p.closeInventory();
            plugin.getMessages().send(p, "zona-abandonada");
        }
    }

    private void clickPlayers(Player p, int slot) {
        UUID who = playerSlots.get(slot);
        if (who != null) openPlayer(p, who);
        else if (slot == 48 && page > 0) openPlayers(p, page - 1);
        else if (slot == 50 && inventory.getItem(50) != null) openPlayers(p, page + 1);
        else if (slot == 49) openMain(plugin, p, region);
    }

    private void clickPlayer(Player p, int slot) {
        ZonePerm perm = permAt(slot);
        if (perm != null) {
            region.setPlayerPerm(target, perm, !region.has(target, perm));
        } else if (slot == 28) {
            region.setPlayerPerms(target, EnumSet.allOf(ZonePerm.class));
        } else if (slot == 30) {
            region.untrust(target);
        } else if (slot == 34) {
            openPlayers(p, 0);
            return;
        } else {
            return;
        }
        changed(p);
        openPlayer(p, target);
    }

    private static ZonePerm permAt(int slot) {
        ZonePerm[] perms = ZonePerm.values();
        for (int i = 0; i < perms.length; i++) {
            if (PERM_SLOTS[i] == slot) return perms[i];
        }
        return null;
    }

    private void changed(Player p) {
        plugin.getRegions().save();
        p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
    }
}

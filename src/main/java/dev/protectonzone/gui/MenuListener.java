package dev.protectonzone.gui;

import dev.protectonzone.BloqueProtector;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** Evita que se saquen items del menú y reenvía los clics a {@link ZoneMenu}. */
public final class MenuListener implements Listener {

    public MenuListener(BloqueProtector plugin) {
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent e) {
        var holder = e.getView().getTopInventory().getHolder();
        if (!(holder instanceof ZoneMenu) && !(holder instanceof SizeMenu)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (holder instanceof ZoneMenu menu) menu.click(p, e.getSlot());
        else ((SizeMenu) holder).click(p, e.getSlot());
    }

    /** Cerrar el menú de tamaño sin confirmar cancela la colocación. */
    @EventHandler
    public void onClose(org.bukkit.event.inventory.InventoryCloseEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof SizeMenu menu) menu.closed();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent e) {
        var holder = e.getView().getTopInventory().getHolder();
        if (holder instanceof ZoneMenu || holder instanceof SizeMenu) e.setCancelled(true);
    }
}

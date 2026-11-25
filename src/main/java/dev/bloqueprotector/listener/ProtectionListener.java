package dev.bloqueprotector.listener;

import dev.bloqueprotector.BloqueProtector;
import dev.bloqueprotector.Messages;
import dev.bloqueprotector.item.ProtectorType;
import dev.bloqueprotector.region.Region;
import dev.bloqueprotector.region.RegionManager;
import dev.bloqueprotector.region.ZonePerm;
import dev.bloqueprotector.gui.ZoneMenu;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;

import java.util.List;

public final class ProtectionListener implements Listener {

    private final BloqueProtector plugin;
    private final RegionManager regions;
    private final Messages msg;

    public ProtectionListener(BloqueProtector plugin) {
        this.plugin = plugin;
        this.regions = plugin.getRegions();
        this.msg = plugin.getMessages();
    }

    // =====================================================================
    //  Colocar bloques (incluido el bloque protector)
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        Block block = e.getBlockPlaced();
        ProtectorType type = plugin.getItems().getType(e.getItemInHand());

        if (type == null) {
            denyIfNeeded(e, p, block.getLocation(), ZonePerm.COLOCAR);
            return;
        }

        // ---- Es un bloque protector: validar antes de crear la zona ----
        String world = block.getWorld().getName();
        if (plugin.isWorldDisabled(world)) {
            e.setCancelled(true);
            msg.send(p, "mundo-desactivado");
            return;
        }
        if (!p.hasPermission(BloqueProtector.PERM_USE)) {
            e.setCancelled(true);
            msg.send(p, "sin-permiso-usar");
            return;
        }
        int limit = plugin.getConfig().getInt("limite-por-jugador", 3);
        int owned = regions.getOwnedBy(p.getUniqueId()).size();
        if (limit >= 0 && owned >= limit && !p.hasPermission(BloqueProtector.PERM_ADMIN)) {
            e.setCancelled(true);
            msg.send(p, "limite-alcanzado", Placeholder.unparsed("limite", String.valueOf(limit)));
            return;
        }
        Region overlap = regions.findOverlap(world, block.getX(), block.getZ(), type.radius());
        if (overlap != null) {
            e.setCancelled(true);
            msg.send(p, "zona-ocupada", Placeholder.unparsed("dueno", overlap.getOwnerName()));
            plugin.showBorder(p, overlap);
        }
    }

    /** Se ejecuta al final: si nadie canceló la colocación, se crea la zona. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaceMonitor(BlockPlaceEvent e) {
        ProtectorType type = plugin.getItems().getType(e.getItemInHand());
        if (type == null) return;

        Player p = e.getPlayer();
        Block b = e.getBlockPlaced();
        Region region = new Region(
                java.util.UUID.randomUUID(),
                p.getUniqueId(), p.getName(),
                b.getWorld().getName(),
                b.getX(), b.getY(), b.getZ(),
                type.radius(), type.depth(), type.id(),
                System.currentTimeMillis());
        regions.add(region);

        msg.send(p, "zona-creada",
                Placeholder.unparsed("tamano", type.size() + "x" + type.size()),
                Placeholder.unparsed("y", String.valueOf(region.minY())));
        plugin.showBorder(p, region);
    }

    // =====================================================================
    //  Romper bloques (incluido el bloque protector)
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Block b = e.getBlock();
        Region core = regions.getByCore(b);

        if (core != null) {
            if (!core.isOwner(p.getUniqueId()) && !plugin.isBypassing(p)) {
                e.setCancelled(true);
                msg.send(p, "solo-dueno-rompe", Placeholder.unparsed("dueno", core.getOwnerName()));
            }
            return;
        }
        denyIfNeeded(e, p, b.getLocation(), ZonePerm.ROMPER);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakMonitor(BlockBreakEvent e) {
        Block b = e.getBlock();
        Region core = regions.getByCore(b);
        if (core == null) return;

        regions.remove(core);
        e.setDropItems(false);
        e.setExpToDrop(0);

        ProtectorType type = plugin.getItems().getType(core.getType());
        if (type != null) {
            b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5),
                    plugin.getItems().createItem(type, 1));
        }
        msg.send(e.getPlayer(), "zona-eliminada");
    }

    // =====================================================================
    //  Interacciones de jugadores
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null) return;
        Player p = e.getPlayer();
        Action action = e.getAction();

        // Placas de presión, pisar cultivos, cables trampa...
        if (action == Action.PHYSICAL) {
            Region r = regions.getAt(b);
            if (r == null) return;
            ZonePerm perm = Tag.PRESSURE_PLATES.isTagged(b.getType()) ? ZonePerm.REDSTONE : ZonePerm.COLOCAR;
            if (!plugin.can(p, b.getLocation(), perm)) e.setCancelled(true);
            return;
        }
        if (action != Action.RIGHT_CLICK_BLOCK) return;

        // Clic derecho al bloque protector: el dueño abre el menú de permisos
        Region core = regions.getByCore(b);
        if (core != null && (core.isOwner(p.getUniqueId()) || plugin.isBypassing(p))) {
            ItemStack hand = e.getItem();
            boolean placing = p.isSneaking() && hand != null && hand.getType().isBlock();
            if (!placing) {
                e.setCancelled(true);
                if (e.getHand() == EquipmentSlot.HAND) ZoneMenu.openMain(plugin, p, core);
                return;
            }
        }

        if (e.useInteractedBlock() == Event.Result.DENY && e.useItemInHand() == Event.Result.DENY) return;

        Region r = regions.getAt(b);
        if (r == null) return;

        ItemStack item = e.getItem();
        ZonePerm needed = null;
        if (b.getType().isInteractable()) {
            needed = classify(b);
        }
        // Ítems que modifican bloques: mechero, harina de hueso, azada, pala, hacha, huevos...
        boolean usesItem = item != null && !item.getType().isAir()
                && !item.getType().isBlock() && !item.getType().isEdible();
        if (needed == null && usesItem) needed = ZonePerm.COLOCAR;
        if (needed == null || plugin.can(p, b.getLocation(), needed)) return;

        e.setCancelled(true);
        msg.deny(p, r.getOwnerName());
    }

    /** Qué permiso hace falta para usar este bloque con clic derecho. */
    private static ZonePerm classify(Block b) {
        Material m = b.getType();
        if (m == Material.ENDER_CHEST) return ZonePerm.USAR;
        if (Tag.BUTTONS.isTagged(m) || m == Material.LEVER) return ZonePerm.REDSTONE;
        if (Tag.DOORS.isTagged(m) || Tag.TRAPDOORS.isTagged(m) || Tag.FENCE_GATES.isTagged(m)) return ZonePerm.PUERTAS;
        if (m == Material.LECTERN || m == Material.DECORATED_POT || m == Material.CHISELED_BOOKSHELF
                || b.getState() instanceof org.bukkit.block.Container) {
            return ZonePerm.COFRES;
        }
        return ZonePerm.USAR;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(org.bukkit.event.entity.EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Region r = regions.getAt(e.getItem().getLocation());
        if (r == null || plugin.can(p, e.getItem().getLocation(), ZonePerm.RECOGER)) return;
        e.setCancelled(true);
        msg.deny(p, r.getOwnerName());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        denyIfNeeded(e, e.getPlayer(), e.getBlock().getLocation(), ZonePerm.COLOCAR);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        denyIfNeeded(e, e.getPlayer(), e.getBlock().getLocation(), ZonePerm.ROMPER);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Entity ent = e.getRightClicked();
        // Marcos, animales (esquilar, ordeñar, montar caballos ajenos...), cofres en vagonetas o burros
        if (ent instanceof Hanging || ent instanceof Animals
                || ent instanceof org.bukkit.entity.minecart.StorageMinecart
                || ent instanceof org.bukkit.entity.minecart.HopperMinecart) {
            denyIfNeeded(e, e.getPlayer(), ent.getLocation(), ZonePerm.ENTIDADES);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        denyIfNeeded(e, e.getPlayer(), e.getRightClicked().getLocation(), ZonePerm.ENTIDADES);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent e) {
        if (e.getPlayer() != null) {
            denyIfNeeded(e, e.getPlayer(), e.getEntity().getLocation(), ZonePerm.ENTIDADES);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        Player p = playerFrom(e.getRemover());
        if (p != null) {
            denyIfNeeded(e, p, e.getEntity().getLocation(), ZonePerm.ENTIDADES);
        } else if (regions.getAt(e.getEntity().getLocation()) != null) {
            e.setCancelled(true); // mobs, explosiones, etc.
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreakOther(HangingBreakEvent e) {
        if (e.getCause() == HangingBreakEvent.RemoveCause.EXPLOSION
                && plugin.getConfig().getBoolean("proteger.explosiones", true)
                && regions.getAt(e.getEntity().getLocation()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageEntity(EntityDamageByEntityEvent e) {
        Entity victim = e.getEntity();
        Player attacker = playerFrom(e.getDamager());
        Region r = regions.getAt(victim.getLocation());
        if (r == null) return;

        if (victim instanceof Player) {
            if (attacker != null && attacker != victim && plugin.getConfig().getBoolean("proteger.pvp", false)) {
                e.setCancelled(true);
                msg.actionBar(attacker, "pvp-desactivado");
            }
            return;
        }
        if (victim instanceof Monster) return; // los monstruos siempre se pueden matar

        if (attacker != null) {
            if (!plugin.can(attacker, victim.getLocation(), ZonePerm.ENTIDADES)) {
                e.setCancelled(true);
                msg.deny(attacker, r.getOwnerName());
            }
        } else if (victim instanceof ArmorStand || victim instanceof ItemFrame) {
            e.setCancelled(true); // explosiones y mobs no rompen soportes ni marcos
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleDestroy(VehicleDestroyEvent e) {
        Player p = playerFrom(e.getAttacker());
        if (p != null) denyIfNeeded(e, p, e.getVehicle().getLocation(), ZonePerm.ENTIDADES);
    }

    // =====================================================================
    //  Entorno: explosiones, fuego, líquidos, pistones, mobs
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (plugin.getConfig().getBoolean("proteger.explosiones", true)) {
            e.blockList().removeIf(b -> regions.getAt(b) != null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (plugin.getConfig().getBoolean("proteger.explosiones", true)) {
            e.blockList().removeIf(b -> regions.getAt(b) != null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (plugin.getConfig().getBoolean("proteger.fuego", true) && regions.getAt(e.getBlock()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) {
        if (e.getSource().getType() == Material.FIRE
                && plugin.getConfig().getBoolean("proteger.fuego", true)
                && regions.getAt(e.getBlock()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        Region r = regions.getAt(e.getBlock());
        if (r == null) return;
        Player p = e.getPlayer();
        if (p != null) {
            if (!plugin.can(p, e.getBlock().getLocation(), ZonePerm.COLOCAR)) {
                e.setCancelled(true);
                msg.deny(p, r.getOwnerName());
            }
        } else if (plugin.getConfig().getBoolean("proteger.fuego", true)
                && e.getCause() != BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL) {
            e.setCancelled(true); // rayos, lava, propagación...
        }
    }

    /** Agua o lava que entra a una zona desde fuera (o desde otra zona). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        Region to = regions.getAt(e.getToBlock());
        if (to == null) return;
        Region from = regions.getAt(e.getBlock());
        if (from != to) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (pistonCrossesBorder(e.getBlock(), e.getBlocks(), e.getDirection())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (pistonCrossesBorder(e.getBlock(), e.getBlocks(), e.getDirection())) e.setCancelled(true);
    }

    private boolean pistonCrossesBorder(Block piston, List<Block> moved, BlockFace dir) {
        Region pistonRegion = regions.getAt(piston);
        for (Block b : moved) {
            if (regions.getByCore(b) != null) return true; // nunca mover un bloque protector
            Region src = regions.getAt(b);
            Region dst = regions.getAt(b.getRelative(dir));
            if ((src != null && src != pistonRegion) || (dst != null && dst != pistonRegion)) return true;
        }
        return false;
    }

    /** Endermans, withers, ravagers... no pueden modificar bloques dentro de una zona. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        Entity ent = e.getEntity();
        if (ent instanceof Player p) {
            denyIfNeeded(e, p, e.getBlock().getLocation(), ZonePerm.COLOCAR);
            return;
        }
        if ((ent instanceof Enderman || ent instanceof Wither || ent instanceof Ravager
                || ent instanceof EnderDragon || ent instanceof Silverfish)
                && plugin.getConfig().getBoolean("proteger.mobs", true)
                && regions.getAt(e.getBlock()) != null) {
            e.setCancelled(true);
        }
    }

    // =====================================================================
    //  Aviso al entrar / salir de una zona
    // =====================================================================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location from = e.getFrom();
        Location to = e.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ() && from.getWorld() == to.getWorld()) {
            return;
        }
        notifyBorder(e.getPlayer(), regions.getAt(from), regions.getAt(to));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        notifyBorder(e.getPlayer(), regions.getAt(e.getFrom()), regions.getAt(e.getTo()));
    }

    private void notifyBorder(Player p, Region from, Region to) {
        if (from == to) return;
        if (to != null) {
            String key = to.isOwner(p.getUniqueId()) ? "entrar-propia" : "entrar-ajena";
            msg.actionBar(p, key, Placeholder.unparsed("dueno", to.getOwnerName()));
        } else {
            msg.actionBar(p, "salir", Placeholder.unparsed("dueno", from.getOwnerName()));
        }
    }

    /** Un protector no se puede usar como ingrediente (evita "descraftearlo" para sacar materiales). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraft(org.bukkit.event.inventory.PrepareItemCraftEvent e) {
        for (ItemStack ingredient : e.getInventory().getMatrix()) {
            if (ingredient != null && plugin.getItems().getType(ingredient) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.forgetPlayer(e.getPlayer().getUniqueId());
    }

    // =====================================================================
    //  Utilidades
    // =====================================================================

    /** Cancela el evento si el jugador no tiene permiso en esa posición. */
    private void denyIfNeeded(org.bukkit.event.Cancellable e, Player p, Location loc, ZonePerm perm) {
        Region r = regions.getAt(loc);
        if (r == null || plugin.can(p, loc, perm)) return;
        e.setCancelled(true);
        msg.deny(p, r.getOwnerName());
    }

    /** Obtiene el jugador detrás de una entidad (directo o que disparó un proyectil). */
    private static Player playerFrom(Entity entity) {
        if (entity instanceof Player p) return p;
        if (entity instanceof Projectile proj) {
            ProjectileSource shooter = proj.getShooter();
            if (shooter instanceof Player p) return p;
        }
        return null;
    }
}

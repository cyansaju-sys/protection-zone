package dev.protectonzone.command;

import dev.protectonzone.BloqueProtector;
import dev.protectonzone.Messages;
import dev.protectonzone.item.ProtectorType;
import dev.protectonzone.region.Region;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * /proteccion <dar|confiar|desconfiar|modificar|info|lista|ver|bypass|recargar>
 */
public final class ProtectorCommand implements TabExecutor {

    private static final List<String> PLAYER_SUBS = List.of("menu", "confiar", "desconfiar", "abandonar", "modificar", "info", "lista", "ver");
    private static final List<String> ADMIN_SUBS = List.of("dar", "bypass", "recargar", "reasignar");

    private final BloqueProtector plugin;
    private final Messages msg;

    public ProtectorCommand(BloqueProtector plugin) {
        this.plugin = plugin;
        this.msg = plugin.getMessages();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            msg.send(sender, "ayuda");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("dar")) return give(sender, args);
        if (sub.equals("reasignar")) return reassign(sender, args);
        if (sub.equals("recargar")) {
            if (!checkAdmin(sender)) return true;
            plugin.reload();
            msg.send(sender, "recargado");
            return true;
        }

        if (!(sender instanceof Player p)) {
            msg.send(sender, "solo-jugadores");
            return true;
        }

        switch (sub) {
            case "confiar" -> trust(p, args, true);
            case "desconfiar" -> trust(p, args, false);
            case "menu" -> {
                Region r = ownRegionHere(p);
                if (r != null) dev.protectonzone.gui.ZoneMenu.openMain(plugin, p, r);
            }
            case "abandonar" -> {
                Region r = ownRegionHere(p);
                if (r != null) {
                    r.abandon();
                    plugin.getRegions().save();
                    msg.send(p, "zona-abandonada");
                }
            }
            case "modificar", "ampliar", "reducir" -> modify(p);
            case "info" -> info(p);
            case "lista" -> list(p);
            case "ver" -> show(p);
            case "bypass" -> {
                if (!checkAdmin(p)) return true;
                msg.send(p, plugin.toggleBypass(p) ? "bypass-on" : "bypass-off");
            }
            default -> msg.send(p, "ayuda");
        }
        return true;
    }

    // /proteccion dar <jugador> <tipo> [cantidad]
    private boolean give(CommandSender sender, String[] args) {
        if (!checkAdmin(sender)) return true;
        if (args.length < 3) {
            msg.send(sender, "uso-dar");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            msg.send(sender, "jugador-no-encontrado", Placeholder.unparsed("jugador", args[1]));
            return true;
        }
        ProtectorType type = plugin.getItems().getType(args[2]);
        if (type == null) {
            msg.send(sender, "tipo-no-existe", Placeholder.unparsed("tipo", args[2]));
            return true;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) {
            }
        }
        ItemStack item = plugin.getItems().createItem(type, amount);
        // Si el inventario está lleno, lo que sobre cae al suelo
        target.getInventory().addItem(item).values()
                .forEach(rest -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
        msg.send(sender, "dado",
                Placeholder.unparsed("cantidad", String.valueOf(amount)),
                Placeholder.unparsed("tipo", type.id()),
                Placeholder.unparsed("jugador", target.getName()));
        return true;
    }

    // /proteccion reasignar <jugador>  (solo admin, dentro de la zona)
    private boolean reassign(CommandSender sender, String[] args) {
        if (!checkAdmin(sender)) return true;
        if (!(sender instanceof Player p)) {
            msg.send(sender, "solo-jugadores");
            return true;
        }
        if (args.length < 2) {
            msg.send(p, "uso-reasignar");
            return true;
        }
        Region r = plugin.getRegions().getAt(p.getLocation());
        if (r == null) {
            msg.send(p, "no-hay-zona");
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
        if (target == null) {
            msg.send(p, "jugador-no-encontrado", Placeholder.unparsed("jugador", args[1]));
            return true;
        }
        String name = target.getName() != null ? target.getName() : args[1];
        r.assignTo(target.getUniqueId(), name);
        plugin.getRegions().save();
        msg.send(p, "zona-reasignada", Placeholder.unparsed("jugador", name));
        return true;
    }

    private void trust(Player p, String[] args, boolean add) {
        if (args.length < 2) {
            msg.send(p, add ? "uso-confiar" : "uso-desconfiar");
            return;
        }
        Region r = ownRegionHere(p);
        if (r == null) return;

        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
        if (target == null) {
            msg.send(p, "jugador-no-encontrado", Placeholder.unparsed("jugador", args[1]));
            return;
        }
        String name = target.getName() != null ? target.getName() : args[1];

        boolean changed = add ? r.trust(target.getUniqueId()) : r.untrust(target.getUniqueId());
        if (changed) plugin.getRegions().save();

        String key = add ? (changed ? "confiado" : "ya-confiado") : (changed ? "desconfiado" : "no-confiado");
        msg.send(p, key, Placeholder.unparsed("jugador", name));
    }

    // /proteccion modificar: abre el menú de tamaño para la zona actual
    private void modify(Player p) {
        Region r = ownRegionHere(p);
        if (r == null) return;
        ProtectorType type = plugin.getItems().getType(r.getType());
        if (type == null) {
            msg.send(p, "tipo-no-existe", Placeholder.unparsed("tipo", r.getType()));
            return;
        }
        dev.protectonzone.gui.SizeMenu.beginModify(plugin, p, r, type);
    }

    private void info(Player p) {
        Region r = plugin.getRegions().getAt(p.getLocation());
        if (r == null) {
            msg.send(p, "no-hay-zona");
            return;
        }
        List<String> names = new ArrayList<>();
        for (UUID u : r.getTrusted()) {
            String n = Bukkit.getOfflinePlayer(u).getName();
            names.add(n != null ? n : u.toString().substring(0, 8));
        }
        msg.send(p, "info",
                Placeholder.unparsed("dueno", r.getOwnerName()),
                Placeholder.unparsed("tipo", r.getType()),
                Placeholder.unparsed("tamano", r.sizeText()),
                Placeholder.unparsed("x", String.valueOf(r.getCoreX())),
                Placeholder.unparsed("y", String.valueOf(r.getCoreY())),
                Placeholder.unparsed("z", String.valueOf(r.getCoreZ())),
                Placeholder.unparsed("ymin", String.valueOf(r.minY())),
                Placeholder.unparsed("confiados", names.isEmpty() ? "-" : String.join(", ", names)));
        plugin.showBorder(p, r);
    }

    private void list(Player p) {
        List<Region> own = plugin.getRegions().getOwnedBy(p.getUniqueId());
        if (own.isEmpty()) {
            msg.send(p, "lista-vacia");
            return;
        }
        msg.send(p, "lista-titulo", Placeholder.unparsed("cantidad", String.valueOf(own.size())));
        for (Region r : own) {
            msg.send(p, "lista-linea",
                    Placeholder.unparsed("mundo", r.getWorld()),
                    Placeholder.unparsed("x", String.valueOf(r.getCoreX())),
                    Placeholder.unparsed("y", String.valueOf(r.getCoreY())),
                    Placeholder.unparsed("z", String.valueOf(r.getCoreZ())),
                    Placeholder.unparsed("tamano", r.sizeText()));
        }
    }

    private void show(Player p) {
        Region r = plugin.getRegions().getAt(p.getLocation());
        if (r == null) {
            msg.send(p, "no-hay-zona");
            return;
        }
        plugin.showBorder(p, r);
    }

    /** Zona donde está parado el jugador, solo si es suya (o tiene bypass). */
    private Region ownRegionHere(Player p) {
        Region r = plugin.getRegions().getAt(p.getLocation());
        if (r == null) {
            msg.send(p, "no-hay-zona");
            return null;
        }
        if (!r.isOwner(p.getUniqueId()) && !plugin.isBypassing(p)) {
            msg.send(p, "no-es-tuya");
            return null;
        }
        return r;
    }

    private boolean checkAdmin(CommandSender sender) {
        if (sender.hasPermission(BloqueProtector.PERM_ADMIN)) return true;
        msg.send(sender, "sin-permiso-comando");
        return false;
    }

    // ---------------- Autocompletado ----------------

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(PLAYER_SUBS);
            if (sender.hasPermission(BloqueProtector.PERM_ADMIN)) options.addAll(ADMIN_SUBS);
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("confiar") || sub.equals("dar") || sub.equals("reasignar")) {
                for (Player online : Bukkit.getOnlinePlayers()) options.add(online.getName());
            } else if (sub.equals("desconfiar") && sender instanceof Player p) {
                Region r = plugin.getRegions().getAt(p.getLocation());
                if (r != null) {
                    for (UUID u : r.getTrusted()) {
                        String n = Bukkit.getOfflinePlayer(u).getName();
                        if (n != null) options.add(n);
                    }
                }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("dar")) {
            for (ProtectorType t : plugin.getItems().all()) options.add(t.id());
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}

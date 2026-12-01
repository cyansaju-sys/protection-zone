package dev.protectonzone;

import dev.protectonzone.command.ProtectorCommand;
import dev.protectonzone.item.ProtectorItems;
import dev.protectonzone.listener.ProtectionListener;
import dev.protectonzone.region.Region;
import dev.protectonzone.region.RegionManager;
import dev.protectonzone.region.ZonePerm;
import dev.protectonzone.gui.MenuListener;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

public final class BloqueProtector extends JavaPlugin {

    public static final String PERM_USE = "bloqueprotector.usar";
    public static final String PERM_ADMIN = "bloqueprotector.admin";

    private RegionManager regions;
    private ProtectorItems items;
    private Messages messages;
    /** Admins que activaron /proteccion bypass. */
    private final Set<UUID> bypassing = new HashSet<>();

    @Override
    public void onEnable() {
        migrateOldDataFolder();
        saveDefaultConfig();

        messages = new Messages(this);
        items = new ProtectorItems(this);
        items.load();
        regions = new RegionManager(this);
        regions.load();

        getServer().getPluginManager().registerEvents(new ProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);

        ProtectorCommand command = new ProtectorCommand(this);
        PluginCommand cmd = getCommand("proteccion");
        if (cmd != null) {
            cmd.setExecutor(command);
            cmd.setTabCompleter(command);
        }
    }

    @Override
    public void onDisable() {
        dev.protectonzone.gui.SizeMenu.cancelAll();
        if (regions != null) regions.save();
        if (items != null) items.unregisterRecipes();
    }

    /**
     * El plugin antes se llamaba BloqueProtector y guardaba sus datos en plugins/BloqueProtector/.
     * Si existe esa carpeta y aún no existe la nueva, se copia (config.yml, regiones.yml...).
     * La carpeta vieja se deja intacta como copia de seguridad.
     */
    private void migrateOldDataFolder() {
        Path newDir = getDataFolder().toPath();
        Path oldDir = newDir.resolveSibling("BloqueProtector");
        if (Files.exists(newDir) || !Files.isDirectory(oldDir)) return;
        try (Stream<Path> paths = Files.walk(oldDir)) {
            for (Path source : (Iterable<Path>) paths::iterator) {
                Path target = newDir.resolve(oldDir.relativize(source).toString());
                if (Files.isDirectory(source)) Files.createDirectories(target);
                else Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
            }
            getLogger().info("Datos copiados de plugins/BloqueProtector/ a " + newDir.getFileName() + "/.");
        } catch (IOException e) {
            getLogger().severe("No se pudieron copiar los datos de plugins/BloqueProtector/: " + e.getMessage());
        }
    }

    public void reload() {
        reloadConfig();
        items.load();
    }

    // ---------------- Utilidades compartidas ----------------

    public boolean isBypassing(Player player) {
        return bypassing.contains(player.getUniqueId()) && player.hasPermission(PERM_ADMIN);
    }

    /** true = activado, false = desactivado. */
    public boolean toggleBypass(Player player) {
        if (!bypassing.remove(player.getUniqueId())) {
            bypassing.add(player.getUniqueId());
            return true;
        }
        return false;
    }

    public void forgetPlayer(UUID uuid) {
        bypassing.remove(uuid);
        messages.forget(uuid);
    }

    /** ¿Puede este jugador construir/romper/usar cosas en esta posición? */
    public boolean canBuild(Player player, Location loc) {
        Region r = regions.getAt(loc);
        return r == null || r.canBuild(player.getUniqueId()) || isBypassing(player);
    }

    /** ¿Tiene este jugador el permiso indicado en esta posición? */
    public boolean can(Player player, Location loc, ZonePerm perm) {
        Region r = regions.getAt(loc);
        return r == null || r.has(player.getUniqueId(), perm) || isBypassing(player);
    }

    public boolean isWorldDisabled(String world) {
        List<String> disabled = getConfig().getStringList("mundos-desactivados");
        return disabled.contains(world);
    }

    /**
     * Muestra el borde de la zona con partículas, solo al jugador indicado.
     * Se dibuja a la altura del jugador y en el límite inferior de la protección.
     */
    public void showBorder(Player player, Region region) {
        showBorder(player, region, Math.max(1, getConfig().getInt("borde.segundos", 10)));
    }

    public void showBorder(Player player, Region region, int seconds) {
        new BukkitRunnable() {
            int runs = seconds * 2; // cada 10 ticks = 0.5 s

            @Override
            public void run() {
                if (!player.isOnline() || runs-- <= 0
                        || !player.getWorld().getName().equals(region.getWorld())) {
                    cancel();
                    return;
                }
                drawBorder(player, region);
            }
        }.runTaskTimer(this, 0L, 10L);
    }

    /** Dibuja una vez el borde de la zona con partículas, solo para ese jugador. */
    public void drawBorder(Player player, Region region) {
        int maxPerEdge = 200; // límite para zonas enormes
        double y1 = player.getLocation().getY() + 1.0;
        double y2 = region.minY() + 0.1;
        double minX = region.minX(), maxX = region.maxX() + 1;
        double minZ = region.minZ(), maxZ = region.maxZ() + 1;
        double step = Math.max(1.0, (maxX - minX) / maxPerEdge);

        for (double x = minX; x <= maxX; x += step) {
            particle(player, x, y1, minZ);
            particle(player, x, y1, maxZ);
        }
        for (double z = minZ; z <= maxZ; z += step) {
            particle(player, minX, y1, z);
            particle(player, maxX, y1, z);
        }
        // Esquinas del límite inferior (desde ahí hacia abajo se puede picar)
        if (Math.abs(player.getLocation().getY() - y2) < 32) {
            for (double x = minX; x <= maxX; x += step * 2) {
                particle(player, x, y2, minZ);
                particle(player, x, y2, maxZ);
            }
        }
    }

    private void particle(Player player, double x, double y, double z) {
        player.spawnParticle(Particle.END_ROD, x, y, z, 1, 0, 0, 0, 0);
    }

    // ---------------- Getters ----------------

    public RegionManager getRegions() { return regions; }
    public ProtectorItems getItems() { return items; }
    public Messages getMessages() { return messages; }
}

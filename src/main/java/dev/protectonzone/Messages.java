package dev.protectonzone;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Mensajes configurables con formato MiniMessage (<red>, <gold>, <bold>...). */
public final class Messages {

    private static final long DENY_COOLDOWN_MS = 1500;

    private final BloqueProtector plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();
    private final Map<UUID, Long> lastDeny = new HashMap<>();

    public Messages(BloqueProtector plugin) {
        this.plugin = plugin;
    }

    /** Lee el mensaje del config; si falta (config antiguo), usa el valor por defecto del jar. */
    private String raw(String key, String fallback) {
        String path = "mensajes." + key;
        String value = plugin.getConfig().getString(path);
        if (value == null && plugin.getConfig().getDefaults() != null) {
            value = plugin.getConfig().getDefaults().getString(path);
        }
        return value != null ? value : fallback;
    }

    public Component get(String key, TagResolver... resolvers) {
        String prefix = plugin.getConfig().getString("mensajes.prefijo", "");
        String raw = raw(key, "<red>Falta el mensaje: " + key);
        return mm.deserialize(prefix + raw, TagResolver.resolver(resolvers));
    }

    /** Mensaje sin prefijo (para títulos y textos de menús). */
    public Component plain(String key, TagResolver... resolvers) {
        String raw = raw(key, "<red>Falta el mensaje: " + key);
        return mm.deserialize(raw, TagResolver.resolver(resolvers));
    }

    public void send(CommandSender to, String key, TagResolver... resolvers) {
        to.sendMessage(get(key, resolvers));
    }

    /** Mensaje en la barra de acción (encima del inventario). */
    public void actionBar(Player to, String key, TagResolver... resolvers) {
        String raw = raw(key, "");
        if (raw.isEmpty()) return;
        to.sendActionBar(mm.deserialize(raw, TagResolver.resolver(resolvers)));
    }

    /** "No puedes hacer eso aquí", con un pequeño cooldown para no hacer spam. */
    public void deny(Player player, dev.protectonzone.region.Region region) {
        long now = System.currentTimeMillis();
        Long last = lastDeny.get(player.getUniqueId());
        if (last != null && now - last < DENY_COOLDOWN_MS) return;
        lastDeny.put(player.getUniqueId(), now);
        actionBar(player, region.isAbandoned() ? "sin-permiso-abandonada" : "sin-permiso",
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("dueno", region.getOwnerName()));
    }

    public void forget(UUID uuid) {
        lastDeny.remove(uuid);
    }
}

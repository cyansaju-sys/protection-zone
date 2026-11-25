package dev.bloqueprotector.item;

import dev.bloqueprotector.BloqueProtector;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Carga los tipos de protector, crea los ítems y registra sus recetas. */
public final class ProtectorItems {

    private final BloqueProtector plugin;
    private final NamespacedKey typeKey;
    private final Map<String, ProtectorType> types = new LinkedHashMap<>();
    private final List<NamespacedKey> recipeKeys = new ArrayList<>();
    private final MiniMessage mm = MiniMessage.miniMessage();

    public ProtectorItems(BloqueProtector plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(plugin, "tipo_protector");
    }

    public void load() {
        unregisterRecipes();
        types.clear();

        ConfigurationSection root = plugin.getConfig().getConfigurationSection("tipos");
        if (root == null) {
            plugin.getLogger().warning("No hay tipos de protector en config.yml");
            return;
        }
        int defaultDepth = plugin.getConfig().getInt("profundidad-por-defecto", 5);

        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;

            Material mat = Material.matchMaterial(s.getString("material", "LODESTONE"));
            if (mat == null || !mat.isBlock()) {
                plugin.getLogger().warning("Material inválido para el tipo '" + id + "', se omite.");
                continue;
            }
            ProtectorType type = new ProtectorType(
                    id.toLowerCase(Locale.ROOT),
                    mat,
                    Math.max(1, s.getInt("radio", 10)),
                    Math.max(0, s.getInt("profundidad", defaultDepth)),
                    s.getString("nombre", "<gold>Bloque protector"),
                    s.getStringList("lore"));
            types.put(type.id(), type);

            ConfigurationSection recipe = s.getConfigurationSection("receta");
            if (recipe != null && recipe.getBoolean("activada", false)) {
                registerRecipe(type, recipe);
            }
        }
        plugin.getLogger().info("Cargados " + types.size() + " tipos de bloque protector.");
    }

    private void registerRecipe(ProtectorType type, ConfigurationSection s) {
        List<String> shape = s.getStringList("forma");
        ConfigurationSection ingredients = s.getConfigurationSection("ingredientes");
        if (shape.isEmpty() || shape.size() > 3 || ingredients == null) {
            plugin.getLogger().warning("Receta mal configurada para '" + type.id() + "'.");
            return;
        }
        NamespacedKey key = new NamespacedKey(plugin, "protector_" + type.id());
        try {
            ShapedRecipe recipe = new ShapedRecipe(key, createItem(type, 1));
            recipe.shape(shape.toArray(new String[0]));
            for (String letter : ingredients.getKeys(false)) {
                Material m = Material.matchMaterial(ingredients.getString(letter, ""));
                if (m == null) throw new IllegalArgumentException("material desconocido en la letra " + letter);
                recipe.setIngredient(letter.charAt(0), m);
            }
            Bukkit.addRecipe(recipe);
            recipeKeys.add(key);
        } catch (Exception e) {
            plugin.getLogger().warning("No se pudo registrar la receta de '" + type.id() + "': " + e.getMessage());
        }
    }

    public void unregisterRecipes() {
        for (NamespacedKey key : recipeKeys) {
            Bukkit.removeRecipe(key);
        }
        recipeKeys.clear();
    }

    public ItemStack createItem(ProtectorType type, int amount) {
        ItemStack item = new ItemStack(type.material(), amount);
        ItemMeta meta = item.getItemMeta();

        TagResolver placeholders = TagResolver.resolver(
                Placeholder.unparsed("radio", String.valueOf(type.radius())),
                Placeholder.unparsed("tamano", type.size() + "x" + type.size()),
                Placeholder.unparsed("profundidad", String.valueOf(type.depth())));

        meta.displayName(mm.deserialize("<!italic>" + type.name(), placeholders));
        List<Component> lore = new ArrayList<>();
        for (String line : type.lore()) {
            lore.add(mm.deserialize("<!italic>" + line, placeholders));
        }
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.id());
        item.setItemMeta(meta);
        return item;
    }

    /** Devuelve el tipo de protector de un ítem, o null si es un ítem normal. */
    public ProtectorType getType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        return id == null ? null : types.get(id);
    }

    public ProtectorType getType(String id) {
        return id == null ? null : types.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<ProtectorType> all() {
        return Collections.unmodifiableCollection(types.values());
    }
}

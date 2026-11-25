package dev.bloqueprotector.item;

import org.bukkit.Material;

import java.util.List;

/** Un tipo de bloque protector definido en config.yml (pequeño, mediano, grande...). */
public record ProtectorType(
        String id,
        Material material,
        int radius,
        int depth,
        String name,
        List<String> lore
) {
    public int size() {
        return radius * 2 + 1;
    }
}

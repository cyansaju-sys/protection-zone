package dev.bloqueprotector.region;

import org.bukkit.Material;

/** Permisos que el dueño puede dar a los visitantes de su zona. */
public enum ZonePerm {

    ROMPER("Romper bloques", Material.DIAMOND_PICKAXE, "Quitar bloques y recoger líquidos con cubeta."),
    COLOCAR("Colocar bloques", Material.BRICKS, "Poner bloques, cubetas, fuego y usar herramientas."),
    COFRES("Abrir cofres", Material.CHEST, "Cofres, barriles, shulkers, hornos, tolvas..."),
    RECOGER("Recoger items", Material.HOPPER, "Agarrar los items que están en el suelo."),
    REDSTONE("Botones y palancas", Material.LEVER, "Botones, palancas y placas de presión."),
    PUERTAS("Puertas", Material.OAK_DOOR, "Puertas, trampillas y portones."),
    USAR("Usar bloques", Material.CRAFTING_TABLE, "Mesas, yunques, camas y otros bloques."),
    ENTIDADES("Animales y marcos", Material.ITEM_FRAME, "Animales, marcos, soportes y vagonetas.");

    private final String displayName;
    private final Material icon;
    private final String description;

    ZonePerm(String displayName, Material icon, String description) {
        this.displayName = displayName;
        this.icon = icon;
        this.description = description;
    }

    public String displayName() { return displayName; }
    public Material icon() { return icon; }
    public String description() { return description; }
}

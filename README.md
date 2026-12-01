# protection-zone

Plugin para **Paper / Purpur** que protege terrenos con un bloque especial.
Colocas el bloque protector y se protege un cuadrado alrededor de él. La protección
va **desde unos bloques por debajo del protector hasta el cielo**, así que por debajo
se puede picar libremente.

## Compilar

Necesitas **Java 21**.

```bash
./gradlew build
```

El plugin queda en `build/libs/protection-zone-<versión>.jar`. Cópialo a la carpeta
`plugins/` de tu servidor y reinícialo.

Con `./gradlew prod` se compila y queda solo el jar final en la carpeta `prod/`.

> **Versión del servidor:** se compila con Java 21 contra la API 1.21.11, así que el
> mismo `.jar` funciona en Paper/Purpur 1.21.x (Java 21) y en 26.x (Java 25).

## Cómo se usa

| Acción | Cómo |
|---|---|
| Crear zona | Colocar el bloque protector (se craftea o lo da un admin); se abre el menú de tamaño (ver abajo). Si lo cierras sin confirmar, se cancela y recuperas el bloque |
| Cambiar el tamaño | `/proteccion modificar` (parado en tu zona; alias `ampliar`, `reducir`): reabre el menú de tamaño con los valores actuales |
| Quitar zona | El dueño rompe el bloque protector (se le devuelve) |
| Abandonar zona | `/proteccion abandonar` o el botón «Abandonar» del menú de permisos: dejas de ser el dueño, pero la zona **sigue protegida** y solo un admin puede reasignarla |
| Menú de permisos | Clic derecho al bloque protector (agachado con un bloque en la mano para apoyarlo) o `/proteccion menu` |
| Dejar construir a alguien | `/proteccion confiar <jugador>` (parado en tu zona) |
| Quitar permiso | `/proteccion desconfiar <jugador>` |
| Ver info / borde | `/proteccion info` · `/proteccion ver` |
| Tus zonas | `/proteccion lista` |

Alias: `/prot`, `/pb`.

**Admins** (`bloqueprotector.admin`, por defecto los OP):
`/proteccion dar <jugador> <pequeno|mediano|grande> [cantidad]`,
`/proteccion bypass` (editar cualquier zona), `/proteccion reasignar <jugador>` (da la zona
donde estás, p. ej. una abandonada, a otro jugador), `/proteccion recargar`.
Los admins no tienen límite de zonas.

## Menú de tamaño

Se abre al colocar el protector o con `/proteccion modificar`. Permite ajustar:

- **Tamaño total** (ancho y largo a la vez) o cada lado por separado: **norte, sur, este y oeste**,
  contando desde el protector. Mínimo 3×3, máximo el del tipo de protector.
- **Hacia abajo**: cuántos bloques por debajo del protector se protegen (hasta la profundidad del tipo).
- **Detectar estructura**: ajusta el tamaño a la construcción pegada al protector, con un margen
  (`deteccion.margen`, 3 por defecto). Si no cabe entera, se queda en el máximo del tipo.
- **Previsualizar**: muestra el borde unos segundos (`previsualizar.segundos`) sin guardar y
  vuelve a abrir el menú con tus valores.
- **Confirmar** / **Cancelar**. No se puede confirmar si la zona se cruza con otra.

## Menú de permisos

El dueño elige qué pueden hacer los visitantes: poner y quitar bloques, abrir cofres, recoger items,
botones/palancas, puertas, usar bloques y animales/marcos. Hay permisos para **todos los visitantes**
y por **jugador** (menú «Permisos por jugador»). Por defecto los visitantes no pueden nada.

## Qué protege

- Poner y quitar bloques, cubetas de agua o lava.
- Cofres, puertas, botones, palancas, yunques… (todo lo que se pueda usar con clic derecho).
- Placas de presión y que pisen tus cultivos.
- Animales, aldeanos, marcos, soportes de armadura y vagonetas con cofre.
- Explosiones, fuego, endermans, withers y ravagers.
- Pistones y líquidos que intenten meterse desde fuera.
- PvP, opcional (`proteger.pvp`).

Las zonas no se pueden cruzar entre sí. Hay un límite de zonas por jugador
(`limite-por-jugador`) y mundos donde no se pueden poner protectores
(`mundos-desactivados`, por defecto el End). Al entrar o salir de una zona aparece un aviso en la barra de acción.

## Tipos (config.yml)

| Tipo | Bloque | Tamaño máx. | Profundidad máx. |
|---|---|---|---|
| pequeno | Bloque de hierro | 21×21 | 5 |
| mediano | Bloque de oro | 41×41 | 5 |
| grande | Bloque de diamante | 81×81 | 10 |

El tamaño máximo sale de `radio` (radio 10 = 21×21). Puedes cambiar el material, el radio,
la profundidad, el nombre, el lore y la receta, o agregar más tipos. Los mensajes también se
editan en `config.yml` (formato MiniMessage). Después usa `/proteccion recargar`.

Las zonas se guardan en `plugins/protection-zone/regiones.yml`.

> **Si venías de BloqueProtector:** borra el jar viejo de `plugins/`. Al arrancar, si existe
> `plugins/BloqueProtector/` y todavía no existe `plugins/protection-zone/`, se copian la
> configuración y las zonas. La carpeta vieja queda como copia de seguridad.

## Créditos

El código de este plugin se hizo con ayuda de inteligencia artificial; las ideas son
mías.

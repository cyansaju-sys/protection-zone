# BloqueProtector

Plugin para **Paper / Purpur** que protege terrenos con un bloque especial.
Colocas el bloque protector y se protege un cuadrado alrededor de él. La protección
va **desde unos bloques por debajo del protector hasta el cielo**, así que por debajo
se puede picar libremente.

## Compilar (Arch Linux)

```bash
sudo pacman -S jdk21-openjdk gradle
cd BloqueProtector
gradle wrapper                      # solo la primera vez: crea ./gradlew
./gradlew build
```

El plugin queda en `build/libs/BloqueProtector-1.0.1.jar`. Cópialo a la carpeta
`plugins/` de tu servidor y reinícialo.

> **Versión del servidor:** se compila con Java 21 contra la API 1.21.11, así que el
> mismo `.jar` funciona en Paper/Purpur 1.21.x (Java 21) y en 26.x (Java 25).

## Cómo se usa

| Acción | Cómo |
|---|---|
| Crear zona | Colocar el bloque protector (se craftea o lo da un admin); se abre un menú para elegir **ancho, largo y profundidad** (hasta el máximo del tipo; el botón «Detectar estructura» ajusta el tamaño a la construcción con 3 bloques de margen). Si lo cierras sin confirmar, se cancela y recuperas el bloque |
| Quitar zona | El dueño rompe el bloque protector (se le devuelve) |
| Menú de permisos | Clic derecho al bloque protector (agachado con un bloque en la mano para apoyarlo) o `/proteccion menu` |
| Dejar construir a alguien | `/proteccion confiar <jugador>` (parado en tu zona) |
| Quitar permiso | `/proteccion desconfiar <jugador>` |
| Ver info / borde | `/proteccion info` · `/proteccion ver` |
| Tus zonas | `/proteccion lista` |

Alias: `/prot`, `/pb`.

**Admins** (`bloqueprotector.admin`, por defecto los OP):
`/proteccion dar <jugador> <pequeno|mediano|grande> [cantidad]`,
`/proteccion bypass` (editar cualquier zona), `/proteccion recargar`.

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
(`limite-por-jugador`). Al entrar o salir de una zona aparece un aviso en la barra de acción.

## Tipos (config.yml)

| Tipo | Bloque | Tamaño máx. | Profundidad máx. |
|---|---|---|---|
| pequeno | Bloque de hierro | 21×21 | 5 |
| mediano | Bloque de oro | 41×41 | 5 |
| grande | Bloque de diamante | 81×81 | 10 |

Puedes cambiar el material, el radio, la profundidad, el nombre, el lore y la receta,
o agregar más tipos. Después usa `/proteccion recargar`.

Las zonas se guardan en `plugins/BloqueProtector/regiones.yml`.

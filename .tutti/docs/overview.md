# Visión general

## Qué es

**protection-zone** es un plugin para servidores Paper/Purpur de Minecraft que protege terrenos: al colocar un bloque protector (hierro, oro o diamante, según el tipo) se crea una zona cuadrada a su alrededor, desde unos bloques por debajo del protector hasta el cielo. El dueño gestiona qué pueden hacer los visitantes (construir, abrir cofres, usar puertas, etc.) con un menú de inventario y con el comando `/proteccion` (alias `prot`, `pb`). Las zonas se guardan en `plugins/protection-zone/regiones.yml`.

## Para quién

- **Jugadores** de un servidor: protegen su terreno y dan permisos a otros jugadores.
- **Administradores** del servidor: dan protectores, recargan la configuración y usan el modo bypass (permiso `bloqueprotector.admin`, por defecto OP).

## Tecnologías

- Java 21 y Gradle (Kotlin DSL, con wrapper).
- `paper-api` 1.21.11 como `compileOnly`; sin dependencias en runtime. El jar sirve en Paper/Purpur 1.21.x y 26.x.
- Configuración en `config.yml` (tipos de protector, tamaños, recetas) y `plugin.yml` (la versión se inyecta desde `build.gradle.kts`).

## Cómo se ejecuta y se prueba

- **Compilar:** `./gradlew build` → `build/libs/protection-zone-<version>.jar`.
- **Ejecutar:** copiar el jar a `plugins/` de un servidor Paper/Purpur 1.21.x y reiniciarlo. No hay servidor de desarrollo en el repositorio.
- **Pruebas:** no hay tests automáticos (no existe `src/test`); se prueba a mano en un servidor.
- **Nota:** el `README.md` menciona la versión 1.0.1 del jar, pero `build.gradle.kts` declara `0.1.7`; no se sabe cuál es la correcta.

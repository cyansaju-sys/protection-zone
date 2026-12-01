# protection-zone

Plugin de Paper/Purpur (Java 21, Gradle Kotlin DSL) que protege terrenos al colocar un bloque protector. Sin dependencias en runtime, solo `paper-api` (`compileOnly`). Versiones de Paper y Java en `gradle.properties`. Más detalle de uso en `README.md`.

## Comandos

- Compilar: `./gradlew build` → jar en `build/libs/protection-zone-<version>.jar`
- Limpiar y recompilar: `./gradlew clean build`
- Jar para producción: `./gradlew prod` → solo el jar final en `prod/` (se vacía en cada ejecución; ignorada por git)
- **El build lo ejecuta el usuario, no el agente**: no ejecutes `./gradlew` ni compiles; limítate a editar el código y avisar de que hay que compilar.
- No hay servidor de desarrollo ni tests (no existe `src/test`): para probar, copia el jar a `plugins/` de un servidor Paper/Purpur 1.21.x y reinícialo.

## Estructura (`src/main/java/dev/protectonzone/`)

- `BloqueProtector.java`: clase principal (`JavaPlugin`), constantes de permisos y bypass de admins.
- `command/ProtectorCommand.java`: comando `/proteccion` (alias `prot`, `pb`).
- `region/`: modelo y lógica de zonas (`Region`, `RegionManager`, `StructureDetector`, `ZonePerm`). Se guardan en `plugins/protection-zone/regiones.yml`.
- `listener/ProtectionListener.java`: eventos que aplican la protección.
- `gui/`: menús de inventario (`SizeMenu`, `ZoneMenu`) y `MenuListener`.
- `item/`: tipos de protector (`ProtectorType`) e ítems/recetas (`ProtectorItems`), definidos en `config.yml`.
- `Messages.java`: textos al jugador.
- `src/main/resources/`: `plugin.yml` (la versión se inyecta desde `build.gradle.kts`) y `config.yml`.

## Convenciones

- Código, comentarios, mensajes y commits en español. Los commits siguen Conventional Commits (`feat: ...`).
- Codificación UTF-8 (acentos y ñ en textos y en `config.yml`).
- Paquete base `dev.protectonzone`; clases `final` cuando no se heredan.
- Un comando o permiso nuevo debe declararse también en `plugin.yml`.
- Tipos de protector, tamaños y recetas se configuran en `config.yml`, no en código.

## No hacer

- No subir `build/`, `.gradle/` ni jars al repositorio.
- No usar API exclusiva de Paper 26.x: se compila contra 1.21.11 para que el jar sirva en 1.21.x y 26.x.
- No editar el bloque `tutti` de este archivo.

<!-- tutti:start -->
## Contexto del proyecto (Tutti)

Este proyecto guarda su configuración y lo que necesitas saber en `.tutti/`, y lo mantiene Tutti (no edites este bloque a mano). Léelo antes de empezar y consúltalo cuando aplique a lo que haces.

Consulta `.tutti/README.md` para saber qué hay en cada carpeta.
<!-- tutti:end -->

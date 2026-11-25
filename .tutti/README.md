# Tutti

Esta carpeta la crea Tutti en cada proyecto y reúne lo que los agentes necesitan saber. Se versiona con git: así todo el equipo comparte lo mismo. Las subcarpetas solo aparecen cuando añades algo desde la pestaña Tutti.

- `specs/`: las especificaciones, una carpeta por spec con `requirements.md` (qué debe hacer), `design.md` (cómo) y `tasks.md` (las tareas, como casillas).
- `docs/`: documentación por categorías (Diátaxis): `tutorials`, `how-to`, `reference` y `explanation`.
- `steering/`: guías para los agentes. `contexto.md` es el contexto del proyecto. Una cabecera `inclusion: always | fileMatch | manual | auto` dice cuándo se entrega cada una.
- `hooks/`: un `.json` por hook, en el formato de Kiro. No se ejecutan hasta que los permites en el proyecto.
- `skills/`: habilidades reutilizables (una carpeta por skill, con su `SKILL.md`).
- `settings.json`: los permisos del proyecto.

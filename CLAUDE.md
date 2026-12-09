# CLAUDE.md — Prices Service

Prueba técnica: servicio REST que devuelve el precio aplicable a un producto de una cadena en una fecha.
Stack: **Java 21 · Spring Boot 4.1 · Spring Framework 7 · Jackson 3 · H2**.
El proyecto se desarrolla con **Spec-Driven Development**. Las specs mandan sobre el código.

## Antes de hacer nada, lee

0. `specs/enunciado.md`: enunciado original y recomendaciones del evaluador (solo referencia).
1. `specs/00-constitution.md`: reglas no negociables.
2. `specs/01-requirements.md`: qué hay que construir.
3. `specs/02-design.md`: cómo construirlo.
4. `specs/03-tasks.md`: la tarea que se te pide.

## Cómo trabajas

- Implementas **solo la tarea indicada**. Nada de adelantar trabajo ni dependencias de otras tareas.
- Si algo no está especificado o hay una contradicción entre specs, **paras y preguntas**. No inventes.
- **Spring Boot 4 no es Spring Boot 3.** Los starters, los módulos de test, los paquetes y Jackson han cambiado. Verifica cada nombre de artefacto, paquete u opción en la documentación oficial de 4.1 o en los jars. No uses ejemplos de Boot 3.
- No modificas los ficheros de `specs/`. Solo marcas `[x]` en la tarea terminada de `03-tasks.md`.
- No editas nada en `target/generated-sources`: es código generado a partir de `openapi.yaml`.
- Al terminar: `mvn clean verify` en verde, marcas la tarea y haces commit con Conventional Commits, incluyendo el ID (`feat(T3): domain model and use case`). Después **paras** y resumes qué has hecho, qué decisiones has tomado y qué dudas tienes.

## Comandos

```bash
mvn clean verify         # build + tests unitarios + e2e (*IT)
mvn test                 # solo tests unitarios y slices
mvn spring-boot:run      # arranca en http://localhost:8080
```

## Recordatorios rápidos

- Paquete raíz `com.inditex.pricing`. Dependencias siempre hacia dentro: `infrastructure → application → domain`.
- `domain` y `application` sin Spring, Jakarta ni Jackson (`tools.jackson`, `com.fasterxml`).
- Records en el dominio, `BigDecimal` para el dinero y `LocalDateTime` para las fechas.
- Sin Lombok ni MapStruct.
- Código, identificadores y commits en inglés. README en español.

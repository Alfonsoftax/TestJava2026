# 00 · Constitución del proyecto

> Reglas **no negociables**. Toda spec, diseño, tarea y línea de código se ajusta a ellas.
> Si una tarea entra en conflicto con este documento, la tarea se detiene y se consulta.

## 1. Principios

1. **La spec manda.** El código implementa `01-requirements.md` y `02-design.md`, sin añadir ni quitar nada. Cuando algo no está especificado o hay una contradicción, se pregunta. No se inventa.
2. **Código mínimo.** Nada que no pida un requisito. No hay código muerto, ni código comentado, ni métodos sin uso, ni dependencias sin justificar.
3. **Hexagonal estricta.** Las dependencias van siempre hacia dentro: `infrastructure → application → domain`. Un test de ArchUnit lo comprueba.
4. **API first.** `openapi.yaml` es la fuente de verdad del contrato. La interfaz del controller y sus DTOs se **generan**: nunca se escriben a mano ni se editan.
5. **Todo requisito tiene un test.** Cada criterio de aceptación de `01-requirements.md §7` se corresponde con al menos un test.
6. **Se verifica, no se supone.** Los nombres de artefactos, paquetes y opciones de configuración de Spring Boot 4 se comprueban en la documentación oficial o en los jars. Mucha información de internet sigue siendo de Boot 3 y no vale.

## 2. Stack fijado

| Pieza | Versión | Nota |
|---|---|---|
| JDK | 21 (Temurin) | También en local. El Dockerfile usa la misma |
| Spring Boot | 4.1.x (último patch; 4.1.3 a 09/12/2026) | 3.5 está sin soporte OSS desde jun-2026 (ADR-08) |
| Spring Framework | 7.x | Lo fija Spring Boot |
| Jackson | 3.x (`tools.jackson.*`) | Lo fija Spring Boot. Las anotaciones siguen en `com.fasterxml.jackson.annotation` |
| Build | Maven 3.9+ | |
| Base de datos | H2 en memoria | |
| Contrato | OpenAPI 3.0.3 + `openapi-generator-maven-plugin` 7.x (≥ 7.16) | Con `useSpringBoot4` y `useJackson3` |
| Documentación | springdoc-openapi 3.x (compatible con Boot 4.1) | Swagger UI |
| Tests | JUnit Jupiter 6, Mockito, AssertJ (de `spring-boot-starter-test`), RestAssured 7.x, ArchUnit 1.x | |

No se usa Lombok porque los `record` de Java 21 cubren lo que haría falta. Tampoco se usa MapStruct: solo hay dos mappers y son triviales (ADR-07).

## 3. Reglas de arquitectura

| Capa | Puede depender de | No puede depender de |
|---|---|---|
| `domain` | JDK | `application`, `infrastructure`, `org.springframework..`, `jakarta..`, `tools.jackson..`, `com.fasterxml..` |
| `application` | `domain`, JDK | `infrastructure`, `org.springframework..`, `jakarta..`, `tools.jackson..`, `com.fasterxml..` |
| `infrastructure` | todo lo anterior y los frameworks | — |

- Los beans de `application` se registran desde `infrastructure.config` con `@Bean`. En `application` no hay `@Service`.
- Las entidades JPA y los DTOs generados no salen de su adaptador. Se mapean siempre a `domain.model`.

## 4. Convenciones de código

- El código, los identificadores, los commits y los nombres de tests van en **inglés**. Las specs y el README, en español.
- Coordenadas Maven `com.inditex:prices-service` y paquete raíz `com.inditex.pricing`.
- Inyección por constructor y campos `final`.
- Los modelos de dominio son `record` inmutables.
- Dinero en `BigDecimal` y fechas en `LocalDateTime`. Nunca `double` ni `java.util.Date`.
- `Optional` solo como retorno. Nunca como parámetro ni como campo.
- Las versiones que no gestiona Spring Boot van en `<properties>` del pom (`*.version`).
- Commits con Conventional Commits; cada commit lleva el ID de su tarea: `feat(T3): ...`, `build(T1): ...`.
- Las reglas de calidad (imports sin usar, código muerto, warnings) se aplican al código escrito a mano, no a `target/generated-sources`.

## 5. Reglas de testing

- Los nombres de los tests describen el comportamiento: `shouldReturnHighestPriorityPrice_whenSeveralCandidatesOverlap`.
- Los tests unitarios y los *slices* llevan el sufijo `*Test` y los ejecuta Surefire.
- Los tests e2e llevan el sufijo `*IT`, los ejecuta Failsafe y levantan la aplicación completa en un puerto aleatorio.
- `mvn test` ejecuta solo los `*Test`. `mvn verify` ejecuta todo y tiene que terminar en verde.

## 6. Definition of Done (por tarea)

- [ ] Se cumple el criterio "hecho cuando…" de la tarea.
- [ ] `mvn clean verify` en verde.
- [ ] No hay warnings nuevos de compilación ni imports sin usar.
- [ ] No se ha tocado nada fuera del alcance de la tarea.
- [ ] La tarea está marcada `[x]` en `03-tasks.md` y hay un commit con su ID.

## 7. Flujo de trabajo del agente

1. Leer `00`, `01`, `02` y la tarea actual de `03`.
2. Implementar **solo esa tarea**.
3. Ejecutar `mvn clean verify`. Si falla, arreglarlo antes de seguir.
4. Marcar la tarea, hacer commit y **parar** con un resumen de lo hecho, las decisiones tomadas y cualquier duda. No se encadenan tareas sin confirmación.

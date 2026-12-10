# 03 · Plan de tareas — Prices Service

> Estado: **APROBADO** · Fase SDD: Tasks · Entradas: `00`, `01`, `02`
> Ejecución: **una tarea por sesión del agente**. Al terminar cada una: `mvn clean verify` en verde, se marca `[x]`, se hace commit `<tipo>(T<n>): ...` y el agente **para**.
> Antes de T1: `mvn -v` tiene que mostrar **Java 21**.

## Trazabilidad

| Tarea | Requisitos |
|---|---|
| T1 | RNF-01, RNF-02 |
| T2 | RF-01, RF-02, RF-07, RF-08, RNF-04, RNF-07 |
| T3 | RF-03, RF-05, RN-04, RNF-03 |
| T4 | RF-04, RN-03, RNF-02, P-03 |
| T5 | RF-02, RF-05, RF-06, RF-07 |
| T6 | RNF-06 (todos los escenarios de §7) |
| T7 | RNF-03 |
| T8 | RNF-08 |
| T9 | RNF-09 |

---

## [x] T1 · Scaffolding del proyecto

**Objetivo:** un proyecto Spring Boot 4.1 vacío que compila y arranca.

**Ficheros:**
- `pom.xml`:
  - Parent `spring-boot-starter-parent` 4.1.x. Antes de fijarla, comprobar en Maven Central cuál es la última versión patch.
  - `com.inditex:prices-service` y `java.version` 21.
  - Solo las dependencias y plugins marcados como **T1** en `02-design.md §3`.
- `src/main/java/com/inditex/pricing/PricingApplication.java`
- `src/main/resources/application.yml`: solo el bloque `spring.*` de `02-design.md §7.4`.
- `.gitignore`: Maven, IDEs y sistema operativo.

**Hecho cuando:**
- `mvn clean verify` termina en verde. No se añaden tests en esta tarea.
- `mvn spring-boot:run` arranca en el puerto 8080 sin errores y `/h2-console` responde.

---

## [x] T2 · Contrato OpenAPI y generación de código (API first)

**Objetivo:** el contrato es la fuente de verdad y genera la interfaz `PricesApi` y el DTO `PriceResponse`.

**Ficheros:**
- `src/main/resources/static/openapi.yaml`: copia **literal** de `02-design.md §6.2`.
- `pom.xml`:
  - Plugin `openapi-generator-maven-plugin` (último 7.x, ≥ 7.16), goal `generate`, configurado exactamente según `02-design.md §6.3`.
  - Dependencia springdoc marcada como **T2** en §3, en una versión 3.x compatible con Boot 4.1. Comprobarlo en la tabla de compatibilidad de springdoc.org.
- `application.yml`: añadir el bloque `springdoc` de §7.4.

**Hecho cuando:**
- `mvn clean compile` genera `target/generated-sources/openapi` y supera la verificación obligatoria (a)–(d) de §6.3.
- Con la app arrancada, `http://localhost:8080/swagger-ui.html` muestra el contrato del yaml.
- No hay código escrito a mano en esta tarea, salvo configuración.

---

## [x] T3 · Dominio y aplicación

**Objetivo:** la lógica de negocio, sin ningún framework.

**Ficheros** (ver `02-design.md §4 y §5`):
- `domain/model/Price.java`: un `record` con la constante `PRECEDENCE`.
- `domain/exception/PriceNotFoundException.java`
- `application/port/in/GetApplicablePriceUseCase.java`
- `application/port/out/PriceRepositoryPort.java`
- `application/service/GetApplicablePriceService.java`: **sin** anotaciones de Spring.

**Tests:**
- `PriceTest`:
  - gana la mayor prioridad;
  - con la misma prioridad, gana el `startDate` más reciente (RN-04).
- `GetApplicablePriceServiceTest` (Mockito):
  - devuelve la candidata ganadora entre varias;
  - devuelve la única candidata;
  - lanza `PriceNotFoundException` si no hay candidatas, con producto, cadena y fecha en el mensaje.

**Hecho cuando:**
- Los tests están en verde.
- `domain` y `application` no importan nada de `org.springframework`, `jakarta`, `tools.jackson` ni `com.fasterxml`.

---

## [x] T4 · Adaptador de persistencia

**Objetivo:** obtener las tarifas candidatas de H2.

**Ficheros** (ver `02-design.md §7`):
- `schema.sql` y `data.sql`, literales de §7.1 y §7.2.
- `infrastructure/adapter/out/persistence/PriceEntity.java`, `SpringDataPriceRepository.java` y `PricePersistenceAdapter.java`.
- `infrastructure/config/UseCaseConfiguration.java`: `@Bean GetApplicablePriceUseCase` que recibe `PriceRepositoryPort`.
- `pom.xml`: la dependencia marcada como **T4** en §3.

**Tests:**
- `PricePersistenceAdapterTest` (`@DataJpaTest` + `@Import(PricePersistenceAdapter.class)`), sobre los datos de `data.sql`:
  - el 14 a las 16:00 devuelve las tarifas 1 y 2;
  - el 14 a las 18:30:00 incluye la tarifa 2 (límite inclusivo);
  - el 14 a las 18:30:01 no incluye la tarifa 2;
  - un producto inexistente devuelve una lista vacía;
  - los campos se mapean correctamente a `Price`, incluido `amount` con escala 2.

**Hecho cuando:**
- Los tests están en verde.
- La app arranca y la consola H2 (JDBC URL `jdbc:h2:mem:pricesdb`) muestra `BRANDS` con 1 fila y `PRICES` con 4.

---

## [x] T5 · Adaptador REST y gestión de errores

**Objetivo:** exponer el caso de uso por HTTP según el contrato.

**Ficheros** (ver `02-design.md §6 y §8`):
- `infrastructure/adapter/in/rest/PriceController.java`: `@RestController` que hace `implements PricesApi`.
- `infrastructure/adapter/in/rest/PriceRestMapper.java`: `@Component` que convierte `Price` en `PriceResponse`.
- `infrastructure/adapter/in/rest/GlobalExceptionHandler.java`: extiende `ResponseEntityExceptionHandler` y tiene **solo** dos handlers propios, para `PriceNotFoundException` y `ConstraintViolationException`.
- `pom.xml`: la dependencia marcada como **T5** en §3.

**Tests:**
- `PriceControllerTest` (`@WebMvcTest(PriceController.class)` + `@Import(PriceRestMapper.class)` + `@MockitoBean GetApplicablePriceUseCase`):
  - 200 con todos los campos del JSON;
  - 404 con `Content-Type: application/problem+json` cuando el caso de uso lanza la excepción;
  - 400 si falta `brandId`;
  - 400 si `applicationDate=14/06/2020`.

**Hecho cuando:**
- Los tests están en verde.
- Con la app arrancada, `curl "localhost:8080/api/v1/prices?applicationDate=2020-06-14T16:00:00&productId=35455&brandId=1"` devuelve la tarifa 2 con precio 25.45.

---

## [x] T6 · Tests end-to-end

**Objetivo:** verificar **todos** los escenarios de `01-requirements.md §7` contra la aplicación real.

**Paso previo:** comprobar que RestAssured 7.x es compatible con Boot 4.1 (Groovy, Jackson 3). Si no lo es, **parar y consultar**. El plan B es `RestTestClient` (ADR-05).

**Ficheros:**
- `pom.xml`:
  - La dependencia marcada como **T6** en §3, con la versión en la property `rest-assured.version`.
  - Plugin `maven-failsafe-plugin` con los goals `integration-test` y `verify`.
- `src/test/java/com/inditex/pricing/e2e/PriceApiIT.java`:
  - `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `@LocalServerPort`.
  - JsonPath configurado con `NumberReturnType.BIG_DECIMAL`.
  - `@ParameterizedTest` de T1–T5 que comprueba **todos** los campos: `productId`, `brandId`, `priceList`, `startDate`, `endDate`, `price` (con `comparesEqualTo`) y `currency`.
  - Límite inclusivo (18:30:00 → tarifa 2).
  - 404 sin precio (2019) y 404 con producto inexistente.
  - `@ParameterizedTest` de los 400: sin `brandId`, fecha `14/06/2020`, `productId=abc` y `productId=-1`. Todos con `application/problem+json`.
  - El 400 de `productId=-1` comprueba además el `detail` exacto: `productId: must be greater than or equal to 1` (`02-design.md §8`). No se prueba en `PriceControllerTest`, porque en el slice `@WebMvcTest` no está garantizado que se aplique la validación por AOP.

**Hecho cuando:**
- `mvn clean verify` ejecuta `PriceApiIT` con Failsafe y todo está en verde.
- `mvn test` **no** ejecuta los `*IT`.

---

## [x] T7 · Test de arquitectura

**Objetivo:** que el build falle si se rompe la arquitectura hexagonal.

**Ficheros:**
- `pom.xml`: la dependencia marcada como **T7** en §3, con la versión en la property `archunit.version`.
- `src/test/java/com/inditex/pricing/HexagonalArchitectureTest.java`, con las reglas de `00-constitution.md §3`:
  - `domain` no depende de `application`, `infrastructure`, `org.springframework..`, `jakarta..`, `tools.jackson..` ni `com.fasterxml..`;
  - `application` no depende de `infrastructure`, `org.springframework..`, `jakarta..`, `tools.jackson..` ni `com.fasterxml..`.
  - Se importa solo el código de producción (`ImportOption.DoNotIncludeTests`).

**Hecho cuando:**
- El test está en verde.
- Se ha comprobado **manualmente** que falla si se añade temporalmente en `Price` un **uso real** de una clase de `org.springframework..`, por ejemplo una llamada a `org.springframework.util.Assert.notNull(...)` en el constructor compacto. Después se revierte ese cambio. Un `import` sin usar no basta: ArchUnit analiza bytecode y el import no llega al `.class`, así que el test pasaría.

---

## [x] T8 · Docker

**Ficheros** (ver `02-design.md §10`):
- `Dockerfile` multi-stage, con usuario no root y `EXPOSE 8080`.
- `.dockerignore`: `target/`, `.git/`, IDEs.

**Hecho cuando:**
- `docker build -t prices-service .` y `docker run -p 8080:8080 prices-service` funcionan.
- El `curl` de T5 responde correctamente contra el contenedor.

---

## [x] T9 · README

**Ficheros:**
- `README.md` en español, con:
  - descripción;
  - requisitos (JDK 21, Maven 3.9+, o Docker);
  - cómo arrancar (Maven y Docker);
  - URLs: API, Swagger UI y consola H2 con sus credenciales;
  - tabla de T1–T5 con el resultado esperado y su `curl`;
  - cómo ejecutar los tests (`mvn test` frente a `mvn verify`) y qué cubre cada tipo;
  - árbol de arquitectura;
  - resumen de los ADR de `02-design.md §11`;
  - supuestos (RN-01 a RN-05);
  - referencia a `specs/` como metodología SDD.

**Hecho cuando:**
- Siguiendo el README desde un clon limpio se puede arrancar, probar y entender el proyecto sin abrir el código.

---

## Cierre

- [ ] `mvn clean verify` en verde desde un clon limpio.
- [ ] Revisión final contra `00-constitution.md`: sin código muerto, sin imports sin usar y sin dependencias sobrantes.
- [ ] Repositorio público en GitHub con historial de commits por tarea.

# 02 · Diseño técnico — Prices Service

> Estado: **APROBADO** · Fase SDD: Design · Entrada: `01-requirements.md` (aprobado) · Siguiente fase: `03-tasks.md`
> Stack: Java 21 · Spring Boot 4.1 · Spring Framework 7 · Jackson 3 (ver `00-constitution.md §2`)

## 1. Visión general

```
           HTTP GET /api/v1/prices
                     │
┌────────────────────▼─────────────────────────────── infrastructure ──┐
│  adapter.in.rest                                                     │
│   PriceController ──implements──► PricesApi (generado del contrato)   │
│   PriceRestMapper   GlobalExceptionHandler                           │
│                     │                                                │
│  ┌──────────────────▼──────────────────────────── application ────┐  │
│  │  port.in  GetApplicablePriceUseCase                            │  │
│  │  service  GetApplicablePriceService                            │  │
│  │  port.out PriceRepositoryPort                                  │  │
│  │  ┌──────────────────────────────────────────── domain ──────┐  │  │
│  │  │  model Price (+ regla de precedencia)                    │  │  │
│  │  │  exception PriceNotFoundException                        │  │  │
│  │  └──────────────────────────────────────────────────────────┘  │  │
│  └──────────────────▲─────────────────────────────────────────────┘  │
│  adapter.out.persistence                                             │
│   PricePersistenceAdapter ──► SpringDataPriceRepository ──► H2        │
│   PriceEntity                                                        │
│  config  UseCaseConfiguration (@Bean del servicio)                   │
└──────────────────────────────────────────────────────────────────────┘
```

**Flujo de una petición:**
1. El controller recibe los parámetros, ya validados por las anotaciones generadas del contrato.
2. Invoca el caso de uso.
3. El caso de uso pide al puerto de salida las tarifas **candidatas**, que vienen ya filtradas por cadena, producto y rango de fechas en la base de datos.
4. El dominio elige la tarifa ganadora con la regla de precedencia (RF-03, RN-04).
5. Si no hay candidatas, se lanza `PriceNotFoundException` y el handler la convierte en un 404 (RF-05).
6. El controller mapea `Price` a `PriceResponse` (DTO generado) y responde 200.

## 2. Estructura de paquetes

```
src/main/java/com/inditex/pricing
├── PricingApplication.java
├── domain
│   ├── model/Price.java
│   └── exception/PriceNotFoundException.java
├── application
│   ├── port/in/GetApplicablePriceUseCase.java
│   ├── port/out/PriceRepositoryPort.java
│   └── service/GetApplicablePriceService.java
└── infrastructure
    ├── config/UseCaseConfiguration.java
    └── adapter
        ├── in/rest/{PriceController, PriceRestMapper, GlobalExceptionHandler}.java
        └── out/persistence/{PriceEntity, SpringDataPriceRepository, PricePersistenceAdapter}.java

src/main/resources
├── application.yml
├── schema.sql
├── data.sql
└── static/openapi.yaml           ← contrato (fuente de verdad, servido a Swagger UI)

src/test/java/com/inditex/pricing
├── HexagonalArchitectureTest.java
├── domain/model/PriceTest.java
├── application/service/GetApplicablePriceServiceTest.java
├── infrastructure/adapter/in/rest/PriceControllerTest.java
├── infrastructure/adapter/out/persistence/PricePersistenceAdapterTest.java
└── e2e/PriceApiIT.java

target/generated-sources/openapi  ← PricesApi, PriceResponse y Problem (generados, no versionados)
```

`Problem` no se usa en el código: documenta el contrato de error, y los errores se devuelven como `ProblemDetail` (§8).

## 3. Dependencias Maven

Parent: `org.springframework.boot:spring-boot-starter-parent` 4.1.x. Propiedad `java.version` = 21.

| Artefacto | Scope | Versión | Para qué | Tarea |
|---|---|---|---|---|
| `spring-boot-starter-webmvc` | compile | Boot | REST (en Boot 4 sustituye a `starter-web`) | T1 |
| `spring-boot-starter-data-jpa` | compile | Boot | Persistencia | T1 |
| `spring-boot-starter-validation` | compile | Boot | `@NotNull` y `@Min` del contrato | T1 |
| `spring-boot-h2console` | compile | Boot | Consola H2 (en Boot 4 es un módulo propio, sin starter) | T1 |
| `com.h2database:h2` | runtime | Boot | BD en memoria | T1 |
| `spring-boot-starter-test` | test | Boot | JUnit Jupiter 6, Mockito, AssertJ | T1 |
| `org.springdoc:springdoc-openapi-starter-webmvc-ui` | compile | `springdoc.version` 3.x | Swagger UI | T2 |
| `spring-boot-starter-data-jpa-test` | test | Boot | `@DataJpaTest` | T4 |
| `spring-boot-starter-webmvc-test` | test | Boot | `@WebMvcTest` | T5 |
| `io.rest-assured:rest-assured` | test | `rest-assured.version` 7.x | E2E (Boot 4 no lo gestiona) | T6 |
| `io.rest-assured:json-path-gpath` | test | `rest-assured.version` | Motor de rutas GPath para `body("price", ...)`. Desde la 7.0.0, RestAssured ya no incluye Groovy ni ningún motor de rutas | T6 |
| `com.tngtech.archunit:archunit-junit5` | test | `archunit.version` 1.x | Test de arquitectura | T7 |

| Plugin | Versión | Tarea |
|---|---|---|
| `spring-boot-maven-plugin` | Boot | T1 |
| `org.openapitools:openapi-generator-maven-plugin` | `openapi-generator.version` 7.x ≥ 7.16 | T2 |
| `maven-failsafe-plugin` (goals `integration-test` y `verify`, y el mismo `argLine` que Surefire) | Boot | T6 |
| `maven-dependency-plugin` (goal `properties`) | Boot | T3 |
| `maven-surefire-plugin` (`argLine` con `@{argLine} -javaagent:${org.mockito:mockito-core:jar} -Xshare:off` y la propiedad `<argLine/>` vacía) | Boot | T3 |

Mockito se carga como agente Java en Surefire porque es la recomendación oficial de Mockito para JDK 21+. Así se elimina el *self-attaching* y los avisos de *dynamic agent loading*. La configuración es la de la documentación de Mockito (§0.3 del Javadoc de `Mockito`). La propiedad `argLine` vacía hace falta para que `@{argLine}` se resuelva. Spring Boot 4.1 no ofrece nada para esto en el parent: solo gestiona las versiones de los plugins.

`-Xshare:off` desactiva CDS solo en la JVM de los tests. Con el agente de Mockito, la JVM no puede usar CDS para las clases de aplicación y lo avisa en cada ejecución.

Failsafe lleva el mismo `argLine`: `@SpringBootTest` también inicializa Mockito, por el soporte de `@MockitoBean`, y sin el agente vuelven los mismos avisos en la ejecución de los `*IT`.

RestAssured 7.0.0 con `json-path-gpath` funciona con el Groovy (5.0.8) y el Jackson 3 (3.1.8) que fija Boot 4.1.3: se ha comprobado con un IT antes de adoptarlo (ADR-05).

Cada dependencia se añade **en la tarea que la necesita**, no antes.

## 4. Dominio

### 4.1 `Price` (record)

| Campo | Tipo | Origen |
|---|---|---|
| `brandId` | `Long` | `BRAND_ID` |
| `productId` | `Long` | `PRODUCT_ID` |
| `priceList` | `Integer` | `PRICE_LIST` |
| `startDate` | `LocalDateTime` | `START_DATE` |
| `endDate` | `LocalDateTime` | `END_DATE` |
| `priority` | `Integer` | `PRIORITY` |
| `amount` | `BigDecimal` | `PRICE` |
| `currency` | `String` | `CURR` |

**Regla de precedencia (RF-03 + RN-04)**, como constante del dominio:

```java
public static final Comparator<Price> PRECEDENCE =
        Comparator.comparing(Price::priority)
                  .thenComparing(Price::startDate);
```

La tarifa aplicable es el **máximo** según `PRECEDENCE`. La regla de negocio queda en el dominio, tiene nombre y se puede testear de forma aislada.

### 4.2 `PriceNotFoundException`

`RuntimeException` sin dependencias de framework. El mensaje incluye producto, cadena y fecha: `No applicable price for product 35455 and brand 1 at 2019-01-01T00:00`.

## 5. Aplicación

```java
// port.in
public interface GetApplicablePriceUseCase {
    Price getApplicablePrice(LocalDateTime applicationDate, Long productId, Long brandId);
}

// port.out
public interface PriceRepositoryPort {
    List<Price> findCandidates(LocalDateTime applicationDate, Long productId, Long brandId);
}

// service (sin anotaciones de Spring)
public class GetApplicablePriceService implements GetApplicablePriceUseCase {
    // findCandidates(...).stream().max(Price.PRECEDENCE)
    //     .orElseThrow(() -> new PriceNotFoundException(...))
}
```

## 6. Contrato REST (API first)

### 6.1 Endpoint

`GET /api/v1/prices?applicationDate={ISO-8601 local}&productId={int64 ≥ 1}&brandId={int64 ≥ 1}`

| Código | Cuándo | Cuerpo |
|---|---|---|
| 200 | Hay precio | `PriceResponse` (`application/json`) |
| 400 | Parámetro ausente, con formato inválido o < 1 | `Problem` (`application/problem+json`) |
| 404 | Sin tarifa candidata | `Problem` (`application/problem+json`) |

Ejemplo de 200:
```json
{
  "productId": 35455,
  "brandId": 1,
  "priceList": 2,
  "startDate": "2020-06-14T15:00:00",
  "endDate": "2020-06-14T18:30:00",
  "price": 25.45,
  "currency": "EUR"
}
```

### 6.2 `openapi.yaml`

```yaml
openapi: 3.0.3
info:
  title: Prices API
  description: Returns the price that applies to a product of a brand at a given date.
  version: 1.0.0
servers:
  - url: http://localhost:8080
tags:
  - name: Prices
paths:
  /api/v1/prices:
    get:
      tags: [Prices]
      operationId: getApplicablePrice
      summary: Get the price that applies at a given date
      parameters:
        - name: applicationDate
          in: query
          required: true
          description: Application date, ISO-8601 without offset.
          schema: { type: string, format: date-time }
          example: "2020-06-14T10:00:00"
        - name: productId
          in: query
          required: true
          schema: { type: integer, format: int64, minimum: 1 }
          example: 35455
        - name: brandId
          in: query
          required: true
          schema: { type: integer, format: int64, minimum: 1 }
          example: 1
      responses:
        "200":
          description: Applicable price found.
          content:
            application/json:
              schema: { $ref: "#/components/schemas/PriceResponse" }
        "400":
          description: Invalid or missing parameters.
          content:
            application/problem+json:
              schema: { $ref: "#/components/schemas/Problem" }
        "404":
          description: No price applies for the given criteria.
          content:
            application/problem+json:
              schema: { $ref: "#/components/schemas/Problem" }
components:
  schemas:
    PriceResponse:
      type: object
      required: [productId, brandId, priceList, startDate, endDate, price, currency]
      properties:
        productId: { type: integer, format: int64, example: 35455 }
        brandId:   { type: integer, format: int64, example: 1 }
        priceList: { type: integer, format: int32, example: 1 }
        startDate: { type: string, format: date-time, example: "2020-06-14T00:00:00" }
        endDate:   { type: string, format: date-time, example: "2020-12-31T23:59:59" }
        price:     { type: number, example: 35.50 }
        currency:  { type: string, description: ISO 4217 code, example: EUR }
    Problem:
      type: object
      description: RFC 7807 Problem Details.
      properties:
        type:     { type: string, example: about:blank }
        title:    { type: string, example: Not Found }
        status:   { type: integer, example: 404 }
        detail:   { type: string }
        instance: { type: string, example: /api/v1/prices }
```

> El orden de los parámetros en el contrato (`applicationDate`, `productId`, `brandId`) fija el orden en la firma generada. `productId` y `brandId` son ambos `Long`: si se cambia el orden, el código compila igual y los valores se intercambian sin que nada avise. **No reordenar.**

### 6.3 Configuración del generador (`openapi-generator-maven-plugin`)

| Opción | Valor | Motivo |
|---|---|---|
| `generatorName` | `spring` | |
| `inputSpec` | `src/main/resources/static/openapi.yaml` | Un único fichero, que además sirve a Swagger UI |
| `apiPackage` | `com.inditex.pricing.infrastructure.adapter.in.rest.api` | |
| `modelPackage` | `com.inditex.pricing.infrastructure.adapter.in.rest.dto` | |
| `generateSupportingFiles` | `false` | Evita `ApiUtil` y otras clases que no se usan |
| `interfaceOnly` | `true` | Solo la interfaz; el controller es nuestro |
| `skipDefaultInterface` | `true` | Sin métodos `default` muertos |
| `useSpringBoot4` | `true` | Boot 4 + `jakarta.*`. Desactiva `useSpringBoot3` por sí sola: **no** se declara `useSpringBoot3` |
| `useJackson3` | `true` | Boot 4 trae Jackson 3 |
| `useTags` | `true` | La interfaz se llama `PricesApi` |
| `useBeanValidation` | `true` | `@NotNull` y `@Min(1)` a partir del contrato (RF-06) |
| `openApiNullable` | `false` | Evita la dependencia `jackson-databind-nullable` |
| `documentationProvider` / `annotationLibrary` | `none` | La documentación es el propio yaml |
| `typeMappings` | `OffsetDateTime=LocalDateTime` | RN-01: fechas sin zona horaria |
| `importMappings` | `OffsetDateTime=java.time.LocalDateTime` | Acompaña al anterior: la clave es el nombre del tipo, así desaparece el import de `OffsetDateTime` en `PricesApi`. En los DTOs se queda porque `model.mustache` lo importa siempre |
| `generateJsonIncludeAnnotations` | `false` | Es el valor por defecto efectivo. Se declara para eliminar el warning del generador (≥ 7.24) |
| `generateJsonSetterNullsAnnotations` | `false` | Es el valor por defecto efectivo. Se declara para eliminar el warning del generador (≥ 7.24) |
| `useJspecify` | `true` | Spring 7 depreca `org.springframework.lang` en favor de JSpecify, que ya llega de forma transitiva con `spring-core`. Los DTOs usan `org.jspecify.annotations.Nullable` y desaparece el warning de deprecación |

**Verificación obligatoria tras generar** (`target/generated-sources/openapi`):
- (a) los parámetros son `LocalDateTime applicationDate, Long productId, Long brandId`, en ese orden;
- (b) aparecen `@NotNull` y `@Min(1L)`, importados de `jakarta.validation`;
- (c) no se importa nada de `io.swagger` ni de `jackson.nullable`;
- (d) no hay ninguna importación de Jackson 2 (`com.fasterxml.jackson.databind`). Si aparece Jackson, es `tools.jackson.*` o `com.fasterxml.jackson.annotation`.

Si algo de esto no se cumple, se para y se consulta. No se parchea el código generado.

## 7. Persistencia

### 7.1 `schema.sql`

```sql
CREATE TABLE BRANDS (
    ID   BIGINT      PRIMARY KEY,
    NAME VARCHAR(50) NOT NULL
);

CREATE TABLE PRICES (
    ID         BIGINT        AUTO_INCREMENT PRIMARY KEY,
    BRAND_ID   BIGINT        NOT NULL,
    START_DATE TIMESTAMP     NOT NULL,
    END_DATE   TIMESTAMP     NOT NULL,
    PRICE_LIST INT           NOT NULL,
    PRODUCT_ID BIGINT        NOT NULL,
    PRIORITY   INT           NOT NULL,
    PRICE      DECIMAL(10,2) NOT NULL,
    CURR       VARCHAR(3)    NOT NULL,
    CONSTRAINT FK_PRICES_BRAND FOREIGN KEY (BRAND_ID) REFERENCES BRANDS (ID),
    CONSTRAINT CK_PRICES_DATES CHECK (START_DATE <= END_DATE)
);

CREATE INDEX IDX_PRICES_LOOKUP ON PRICES (BRAND_ID, PRODUCT_ID, START_DATE, END_DATE);
```

### 7.2 `data.sql`

`INSERT INTO BRANDS VALUES (1, 'ZARA');`, seguido de las 4 filas de `01-requirements.md §6`.

### 7.3 Mapeo

- `PriceEntity`: `@Entity @Table(name = "PRICES")`, con `@Column(name = ...)` explícito en todos los campos, constructor `protected` sin argumentos (lo exige JPA), sin setters ni getters y con un único método `toDomain()` (los getters no tendrían uso, `00-constitution.md §1.2`).
- `SpringDataPriceRepository extends Repository<PriceEntity, Long>`. Se extiende `Repository` y no `JpaRepository` para exponer solo lo que se usa (RNF-05).

```java
@Query("""
       SELECT p FROM PriceEntity p
        WHERE p.brandId = :brandId
          AND p.productId = :productId
          AND :applicationDate BETWEEN p.startDate AND p.endDate
       """)
List<PriceEntity> findCandidates(LocalDateTime applicationDate, Long productId, Long brandId);
```

`BETWEEN` es inclusivo en los dos extremos (RF-04).

- `PricePersistenceAdapter` (`@Component`) implementa `PriceRepositoryPort`.

### 7.4 `application.yml`

```yaml
spring:
  application.name: prices-service
  datasource:
    url: jdbc:h2:mem:pricesdb;DB_CLOSE_DELAY=-1
    username: sa
    password:
  jpa:
    hibernate.ddl-auto: none     # the schema is defined by schema.sql
    open-in-view: false
  h2.console.enabled: true       # /h2-console, so the data can be inspected (requires spring-boot-h2console)
  web:
    locale: en                   # validation messages always in English, whatever the JVM locale (02-design.md §8)
    locale-resolver: fixed       # ignores Accept-Language
springdoc:
  swagger-ui:
    url: /openapi.yaml           # Swagger UI shows the real contract, not one inferred from the code
```

## 8. Gestión de errores

`GlobalExceptionHandler extends ResponseEntityExceptionHandler` (`@RestControllerAdvice`). Todas las respuestas son `ProblemDetail` (RF-07).

| Excepción | Origen | Estado | Quién la maneja |
|---|---|---|---|
| `PriceNotFoundException` | Caso de uso | 404 | Handler propio |
| `ConstraintViolationException` | `@Min(1)`: validación AOP, por el `@Validated` de la interfaz generada | 400 | Handler propio |
| `MissingServletRequestParameterException` | Falta un parámetro | 400 | Clase base |
| `MethodArgumentTypeMismatchException` | Fecha o id con formato inválido | 400 | Clase base |
| `HandlerMethodValidationException` | `@Min(1)` si la validación la hace Spring MVC en lugar de AOP | 400 | Clase base |

Solo se escriben dos handlers. El resto ya lo resuelve `ResponseEntityExceptionHandler`.

**`detail` del 400 por `ConstraintViolationException`.** Tiene el formato `<parámetro>: <mensaje>`, por ejemplo `productId: must be greater than or equal to 1`.
- El nombre del parámetro sale del último nodo del *property path* de cada `ConstraintViolation`, así que no se exponen nombres de métodos Java (`getApplicablePrice.productId`).
- Si hay varias violaciones, se ordenan y se unen con `; `, para que el resultado sea determinista.
- Los mensajes salen siempre en inglés, gracias a `spring.web.locale: en` y `spring.web.locale-resolver: fixed` (§7.4). El `LocalValidatorFactoryBean` interpola con el locale de `LocaleContextHolder`, que con el resolver `fixed` no depende ni del locale de la JVM ni de `Accept-Language`.
- Motivo: una respuesta determinista y sin detalles internos. **Punto de riesgo:** el camino que siga la validación de `@Min` lo decide el `@Validated` generado. El test e2e de `productId=-1` tiene que dar 400; si da 500, se para y se consulta.

## 9. Estrategia de tests

| Clase | Tipo | Cubre |
|---|---|---|
| `PriceTest` | Unitario | `PRECEDENCE`: mayor prioridad y desempate por `startDate` (RN-04) |
| `GetApplicablePriceServiceTest` | Unitario (Mockito) | Devuelve la ganadora; lanza `PriceNotFoundException` si no hay candidatas |
| `PricePersistenceAdapterTest` | Slice `@DataJpaTest` | La query sobre los datos reales: candidatas solapadas, límites inclusivos, producto inexistente, mapeo |
| `PriceControllerTest` | Slice `@WebMvcTest` | JSON de respuesta, 404 y 400 (parámetro ausente y fecha inválida) con formato Problem |
| `PriceApiIT` | **E2E** (RestAssured, `RANDOM_PORT`) | T1–T5, límite inclusivo, los dos 404 y todos los 400 de `01-requirements.md §7` |
| `HexagonalArchitectureTest` | ArchUnit | Las reglas de `00-constitution.md §3` |

Notas sobre Boot 4 (verificar en la documentación de 4.1 antes de usarlas):
- `@DataJpaTest` está en el paquete `org.springframework.boot.data.jpa.test.autoconfigure` (módulo `spring-boot-data-jpa-test`).
- `@WebMvcTest` está en `org.springframework.boot.webmvc.test.autoconfigure` (módulo `spring-boot-webmvc-test`).
- `@MockitoBean` está en `org.springframework.test.context.bean.override.mockito` (Spring Framework).
- `@LocalServerPort` está en `org.springframework.boot.test.web.server` (verificado en Boot 4.1.3).

Notas sobre `PriceApiIT`:
- JsonPath se configura con `NumberReturnType.BIG_DECIMAL` y los precios se comparan con `comparesEqualTo(new BigDecimal("25.45"))`, para evitar los problemas de precisión de `float`. En RestAssured 7 es `io.restassured.common.config.NumberReturnType` y se pasa con `JsonConfig.jsonConfig().numberReturnType(...)`.
- El escenario de empate solo se prueba en unitarios, porque los datos iniciales no tienen empates. No se añaden datos artificiales a `data.sql`.

## 10. Entrega

- **Dockerfile** multi-stage: `maven:3.9-eclipse-temurin-21` para compilar y `eclipse-temurin:21-jre-alpine` para ejecutar, con un usuario no root. También un `.dockerignore`.
  - **El build de la imagen no ejecuta tests** (`mvn package -DskipTests`). Ya los ejecuta `mvn clean verify`, así que repetirlos solo alargaría el build y obligaría a levantar la app dentro de Docker para los `*IT`.
  - **Capa de dependencias aparte del código.** Primero se copia `pom.xml` y se ejecuta `mvn dependency:go-offline`; después se copia `src/`. Si solo cambia el código, Docker reutiliza la capa de dependencias de la caché.
  - Usuario no root (`app`) y `EXPOSE 8080`. No hay `HEALTHCHECK`, porque no hay Actuator, ni flags de JVM, porque Java 21 ya respeta los límites de memoria y CPU del contenedor.
- **README**: requisitos, `mvn spring-boot:run`, `docker build/run`, URLs (API, Swagger UI, H2 console), ejemplos con `curl` de T1–T5, cómo ejecutar los tests, arquitectura y resumen de los ADR.

## 11. Decisiones de arquitectura (ADR)

| ID | Decisión | Alternativa descartada | Motivo |
|---|---|---|---|
| ADR-01 | La BD filtra por fechas; el **dominio** elige por precedencia | `ORDER BY PRIORITY DESC LIMIT 1` en la query | La regla de negocio queda en el dominio, con nombre y testeable. Hay muy pocas candidatas por consulta, así que el coste es despreciable |
| ADR-02 | Interfaz del controller generada desde OpenAPI | Controller escrito a mano y springdoc infiriendo el contrato | API first: si el contrato y el código divergen, no compila |
| ADR-03 | Errores con `ProblemDetail` (RFC 7807) | DTO de error propio | Es un estándar, viene soportado de serie en Spring y supone menos código |
| ADR-04 | Servicio de aplicación registrado con `@Bean` | `@Service` | La capa de aplicación queda libre de Spring |
| ADR-05 | E2E con RestAssured 7 y versión fijada manualmente | `RestTestClient` de Spring Framework 7; Karate; Cucumber | Herramienta estándar de e2e de caja negra sobre HTTP, que el evaluador valora explícitamente. `RestTestClient` no necesita dependencias, pero se reconoce menos como e2e. **Plan B** si RestAssured 7 no es compatible con Boot 4.1. **Coste real:** dos dependencias de test, `rest-assured` y `json-path-gpath`, porque la 7.0.0 ya no incluye Groovy ni ningún motor de rutas. Además se ejecuta con las versiones que fija Boot 4.1.3, no con las que declara RestAssured 7.0.0: Groovy 5.0.8 en lugar de 5.1.3 y Jackson 3.1.8 en lugar de 3.2.4. Que funciona con esas versiones lo demuestran los tests (`PriceApiIT`, en verde) |
| ADR-06 | `BRANDS` y FK solo en SQL | Sin tabla / entidad `Brand` | Fiel al enunciado sin código Java innecesario |
| ADR-07 | Records y mappers manuales | Lombok, MapStruct | Java 21 ya lo cubre; solo hay dos mappers triviales; menos dependencias |
| ADR-08 | Spring Boot 4.1.x | 3.5 (sin soporte OSS desde jun-2026); 4.2.0 (publicada en nov-2026) | 4.1 tiene soporte OSS hasta jul-2027 y lleva seis meses de madurez en el ecosistema (springdoc, generador). Con 4.2.0, al ser un `.0` tan reciente, hay riesgo de compatibilidad |

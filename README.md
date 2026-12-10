# Prices Service

Servicio REST que devuelve el precio que se aplica a un producto de una cadena en una fecha dada. Si en esa fecha se solapan varias tarifas, devuelve la de mayor prioridad.

**Stack:** Java 21 · Spring Boot 4.1.3 (Spring Framework 7, Jackson 3) · H2 en memoria · OpenAPI 3 (API first) · Maven.

## Requisitos

- Para ejecutar con Maven: JDK 21 y Maven 3.9+.
- Para ejecutar con Docker: solo Docker.

## Arranque

**Maven**

```bash
mvn spring-boot:run
```

**Docker**

```bash
docker build -t prices-service .
docker run --rm -p 8080:8080 prices-service
```

El build de la imagen no ejecuta los tests (`-DskipTests`), porque ya los ejecuta `mvn verify`. La imagen se ejecuta con un usuario no root.

## URLs

| Recurso | URL |
|---|---|
| API | `http://localhost:8080/api/v1/prices` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Contrato OpenAPI | `http://localhost:8080/openapi.yaml` |
| Consola H2 | `http://localhost:8080/h2-console`. Solo al arrancar con Maven: con Docker, H2 rechaza las conexiones que no vienen de `localhost` y no se habilitan (`webAllowOthers`). JDBC URL `jdbc:h2:mem:pricesdb`, usuario `sa`, contraseña vacía |

## API

`GET /api/v1/prices?applicationDate={ISO-8601 sin zona}&productId={entero ≥ 1}&brandId={entero ≥ 1}`

| Código | Cuándo | Cuerpo |
|---|---|---|
| 200 | Hay una tarifa aplicable | `PriceResponse` (`application/json`) |
| 400 | Falta un parámetro, tiene un formato inválido o es < 1 | Problem Details (`application/problem+json`) |
| 404 | No hay ninguna tarifa aplicable, o el producto o la cadena no existen | Problem Details (`application/problem+json`) |

### Casos del enunciado

Producto `35455` y cadena `1` (ZARA), con la app arrancada en `localhost:8080`.

| Caso | `applicationDate` | Tarifa | Precio | Vigencia | Comando |
|---|---|---|---|---|---|
| T1 | 2020-06-14T10:00:00 | 1 | 35.50 EUR | 2020-06-14T00:00:00 → 2020-12-31T23:59:59 | `curl "http://localhost:8080/api/v1/prices?applicationDate=2020-06-14T10:00:00&productId=35455&brandId=1"` |
| T2 | 2020-06-14T16:00:00 | 2 | 25.45 EUR | 2020-06-14T15:00:00 → 2020-06-14T18:30:00 | `curl "http://localhost:8080/api/v1/prices?applicationDate=2020-06-14T16:00:00&productId=35455&brandId=1"` |
| T3 | 2020-06-14T21:00:00 | 1 | 35.50 EUR | 2020-06-14T00:00:00 → 2020-12-31T23:59:59 | `curl "http://localhost:8080/api/v1/prices?applicationDate=2020-06-14T21:00:00&productId=35455&brandId=1"` |
| T4 | 2020-06-15T10:00:00 | 3 | 30.50 EUR | 2020-06-15T00:00:00 → 2020-06-15T11:00:00 | `curl "http://localhost:8080/api/v1/prices?applicationDate=2020-06-15T10:00:00&productId=35455&brandId=1"` |
| T5 | 2020-06-16T21:00:00 | 4 | 38.95 EUR | 2020-06-15T16:00:00 → 2020-12-31T23:59:59 | `curl "http://localhost:8080/api/v1/prices?applicationDate=2020-06-16T21:00:00&productId=35455&brandId=1"` |

Respuesta de T2:

```json
{"productId":35455,"brandId":1,"priceList":2,"startDate":"2020-06-14T15:00:00","endDate":"2020-06-14T18:30:00","price":25.45,"currency":"EUR"}
```

### Errores

```bash
curl -i "http://localhost:8080/api/v1/prices?applicationDate=2019-01-01T00:00:00&productId=35455&brandId=1"
```
```
HTTP/1.1 404
Content-Type: application/problem+json
{"detail":"No applicable price for product 35455 and brand 1 at 2019-01-01T00:00","instance":"/api/v1/prices","status":404,"title":"Not Found"}
```

```bash
curl -i "http://localhost:8080/api/v1/prices?applicationDate=2020-06-14T10:00:00&productId=-1&brandId=1"
```
```
HTTP/1.1 400
Content-Type: application/problem+json
{"detail":"productId: must be greater than or equal to 1","instance":"/api/v1/prices","status":400,"title":"Bad Request"}
```

> **Windows (PowerShell):** usa `curl.exe` en lugar de `curl`, porque `curl` es un alias de `Invoke-WebRequest`. El resto de comandos es igual.

## Tests

```bash
mvn test            # unitarios y slices (*Test), con Surefire
mvn clean verify    # además, los e2e (*IT) con Failsafe
```

| Clase | Tipo | Qué cubre |
|---|---|---|
| `PriceTest` | Unitario | Regla de precedencia: gana la mayor prioridad y, a igual prioridad, el `startDate` más reciente |
| `GetApplicablePriceServiceTest` | Unitario (Mockito) | Devuelve la candidata ganadora o la única candidata, y lanza `PriceNotFoundException` si no hay ninguna |
| `PricePersistenceAdapterTest` | Slice `@DataJpaTest` | Query sobre los datos iniciales: solapamientos, límites inclusivos, producto inexistente y mapeo |
| `PriceControllerTest` | Slice `@WebMvcTest` | JSON de respuesta, 404 y 400 con Problem Details |
| `HexagonalArchitectureTest` | ArchUnit | `domain` y `application` no dependen de capas externas ni de frameworks |
| `PriceApiIT` | E2E (RestAssured, puerto aleatorio) | T1–T5 con todos los campos, límite inclusivo, los dos 404 y los cuatro 400 |

`mvn test` ejecuta 16 tests y `mvn clean verify` añade los 13 de `PriceApiIT`.

## Arquitectura

Arquitectura hexagonal. Las dependencias van hacia dentro (`infrastructure → application → domain`). `domain` y `application` no dependen de Spring, Jakarta ni Jackson, y `HexagonalArchitectureTest` lo comprueba en cada build.

```
src/main/java/com/inditex/pricing
├── PricingApplication.java
├── domain
│   ├── model/Price.java                      record + regla de precedencia (PRECEDENCE)
│   └── exception/PriceNotFoundException.java
├── application
│   ├── port/in/GetApplicablePriceUseCase.java
│   ├── port/out/PriceRepositoryPort.java
│   └── service/GetApplicablePriceService.java sin anotaciones de Spring
└── infrastructure
    ├── config/UseCaseConfiguration.java       registra el caso de uso con @Bean
    └── adapter
        ├── in/rest                            PriceController (implementa PricesApi), PriceRestMapper, GlobalExceptionHandler
        └── out/persistence                    PriceEntity, SpringDataPriceRepository, PricePersistenceAdapter

src/main/resources
├── application.yml
├── schema.sql, data.sql                       tablas PRICES y BRANDS y datos del enunciado
└── static/openapi.yaml                        contrato; fuente de verdad y origen de Swagger UI
```

`PricesApi`, `PriceResponse` y `Problem` se generan a partir de `openapi.yaml` en `target/generated-sources/openapi`, con `openapi-generator-maven-plugin`. No se versionan ni se editan. `Problem` no se usa en el código: documenta el contrato de error, y los errores se devuelven como `ProblemDetail`.

## Decisiones de diseño

Resumen de los ADR. El detalle, con las alternativas descartadas, está en [specs/02-design.md §11](specs/02-design.md#11-decisiones-de-arquitectura-adr).

| ADR | Decisión | Motivo principal |
|---|---|---|
| ADR-01 | La BD filtra las candidatas por fechas y el dominio elige la ganadora | La regla de negocio queda en el dominio, con nombre propio y testeable |
| ADR-02 | La interfaz del controller se genera desde OpenAPI | API first: si el contrato y el código divergen, no compila |
| ADR-03 | Errores con `ProblemDetail` (RFC 7807) | Es un estándar, Spring lo soporta de serie y supone menos código |
| ADR-04 | El servicio de aplicación se registra con `@Bean` | La capa de aplicación queda libre de Spring |
| ADR-05 | E2E con RestAssured 7 | Herramienta estándar de e2e de caja negra. Cuesta dos dependencias de test (`rest-assured` y `json-path-gpath`) |
| ADR-06 | `BRANDS` y la FK solo en SQL | Fiel al enunciado, sin código Java innecesario |
| ADR-07 | Records y mappers manuales, sin Lombok ni MapStruct | Java 21 ya lo cubre y hay menos dependencias |
| ADR-08 | Spring Boot 4.1.x | Tiene soporte OSS vigente y el ecosistema (springdoc, generador) es estable |

## Supuestos

| ID | Supuesto |
|---|---|
| RN-01 | Las fechas no llevan zona horaria. La API recibe y devuelve ISO-8601 local (`2020-06-14T10:00:00`) |
| RN-02 | El precio es un decimal exacto con 2 decimales, sin redondeos ni conversiones |
| RN-03 | Que el producto o la cadena no existan se trata igual que no tener precio (404) |
| RN-04 | A igual prioridad máxima, gana la tarifa con `START_DATE` más reciente (el enunciado no contempla el caso) |
| RN-05 | La moneda (`CURR`, ISO 4217) se devuelve tal cual está almacenada |

## Metodología

Desarrollado con Spec-Driven Development. Los requisitos, el diseño y las decisiones de arquitectura (specs/) los definí y aprobé yo, apoyándome en IA para su redacción. La implementación se hizo con Claude Code, tarea a tarea, con revisión y verificación manual de cada una. Cada commit indica la tarea a la que pertenece (T1–T9), así que el historial muestra el proceso tarea a tarea.

Las specs están en [`specs/`](specs/):

| Fichero | Contenido |
|---|---|
| [`enunciado.md`](specs/enunciado.md) | Enunciado original |
| [`00-constitution.md`](specs/00-constitution.md) | Reglas no negociables (stack, arquitectura, convenciones, Definition of Done) |
| [`01-requirements.md`](specs/01-requirements.md) | Requisitos (EARS) y criterios de aceptación (Gherkin) |
| [`02-design.md`](specs/02-design.md) | Diseño técnico y ADR |
| [`03-tasks.md`](specs/03-tasks.md) | Plan de tareas (T1–T9) con sus criterios de "hecho" |

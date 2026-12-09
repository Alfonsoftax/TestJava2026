# 01 · Especificación funcional — Prices Service

> Estado: **APROBADO** · Fase SDD: Requirements · Siguiente fase: `02-design.md`

## 1. Contexto

La base de datos de e-commerce contiene la tabla `PRICES`, que indica el precio final (PVP) y la tarifa que se aplican a un producto de una cadena durante un rango de fechas. Varias tarifas pueden solaparse en el tiempo. En ese caso se aplica la de mayor prioridad.

Se necesita un servicio REST que, dada una fecha, un producto y una cadena, devuelva el precio que se aplica.

## 2. Glosario

| Término | Definición |
|---|---|
| Cadena (brand) | Marca del grupo. `1 = ZARA`. |
| Tarifa (price list) | Identificador de la lista de precios aplicada. |
| Fecha de aplicación | Instante en que se consulta el precio. |
| Tarifa candidata | Tarifa de la cadena y el producto cuyo rango de fechas contiene la fecha de aplicación. |
| Prioridad | Desambiguador entre candidatas. Gana el valor numérico mayor. |

## 3. Historia de usuario

**HU-01.** Como consumidor de la API de precios, quiero consultar el precio de un producto de una cadena en un instante concreto para mostrar al cliente el PVP correcto.

## 4. Requisitos funcionales (EARS)

| ID | Requisito |
|---|---|
| RF-01 | El sistema **debe** exponer un endpoint REST de consulta que reciba fecha de aplicación, identificador de producto e identificador de cadena. |
| RF-02 | **Cuando** exista al menos una tarifa candidata, el sistema **debe** devolver: identificador de producto, identificador de cadena, tarifa, fecha de inicio, fecha de fin y precio final. |
| RF-03 | **Cuando** existan varias tarifas candidatas, el sistema **debe** devolver la de mayor prioridad. |
| RF-04 | Una tarifa **debe** considerarse candidata si `START_DATE ≤ fecha de aplicación ≤ END_DATE`. Ambos límites son inclusivos. |
| RF-05 | **Si** no existe ninguna tarifa candidata, **entonces** el sistema **debe** responder "precio no encontrado" (404). |
| RF-06 | **Si** falta algún parámetro obligatorio, la fecha no tiene un formato válido o algún identificador no es un entero positivo, **entonces** el sistema **debe** responder "petición incorrecta" (400) sin consultar los datos. |
| RF-07 | Las respuestas de error **deben** seguir un formato homogéneo (RFC 7807, Problem Details). |
| RF-08 | La respuesta **debe** incluir también la moneda (`CURR`). *(No lo exige el enunciado, pero un precio sin moneda es ambiguo.)* |

## 5. Reglas de negocio y supuestos

- **RN-01.** Las fechas no llevan zona horaria. Se interpretan en la misma zona en que están almacenadas, y la API recibe y devuelve ISO-8601 local (`2020-06-14T10:00:00`).
- **RN-02.** El precio es un decimal exacto con 2 decimales. No hay redondeos ni conversiones de moneda.
- **RN-03.** Que el producto o la cadena no existan se trata igual que no tener precio (404). No se distingue entre ambos casos.
- **RN-04.** Si varias candidatas comparten la prioridad máxima, se devuelve la de `START_DATE` más reciente (desempate determinista; el enunciado no contempla este caso).
- **RN-05.** La moneda se devuelve tal cual está almacenada (`CURR`, ISO 4217; en los datos iniciales, `EUR`). No hay conversión.

## 6. Datos iniciales

| BRAND_ID | START_DATE | END_DATE | PRICE_LIST | PRODUCT_ID | PRIORITY | PRICE | CURR |
|---|---|---|---|---|---|---|---|
| 1 | 2020-06-14 00:00:00 | 2020-12-31 23:59:59 | 1 | 35455 | 0 | 35.50 | EUR |
| 1 | 2020-06-14 15:00:00 | 2020-06-14 18:30:00 | 2 | 35455 | 1 | 25.45 | EUR |
| 1 | 2020-06-15 00:00:00 | 2020-06-15 11:00:00 | 3 | 35455 | 1 | 30.50 | EUR |
| 1 | 2020-06-15 16:00:00 | 2020-12-31 23:59:59 | 4 | 35455 | 1 | 38.95 | EUR |

## 7. Criterios de aceptación (Gherkin)

```gherkin
Feature: Consulta del precio aplicable

  Background:
    Given la tabla PRICES contiene los datos iniciales

  Scenario Outline: Casos del enunciado
    When consulto el precio del producto 35455 de la cadena 1 en "<fecha>"
    Then la respuesta es 200
    And la tarifa es <tarifa>, el precio <precio> EUR, válido de "<inicio>" a "<fin>"

    Examples:
      | caso | fecha               | tarifa | precio | inicio              | fin                 |
      | T1   | 2020-06-14T10:00:00 | 1      | 35.50  | 2020-06-14T00:00:00 | 2020-12-31T23:59:59 |
      | T2   | 2020-06-14T16:00:00 | 2      | 25.45  | 2020-06-14T15:00:00 | 2020-06-14T18:30:00 |
      | T3   | 2020-06-14T21:00:00 | 1      | 35.50  | 2020-06-14T00:00:00 | 2020-12-31T23:59:59 |
      | T4   | 2020-06-15T10:00:00 | 3      | 30.50  | 2020-06-15T00:00:00 | 2020-06-15T11:00:00 |
      | T5   | 2020-06-16T21:00:00 | 4      | 38.95  | 2020-06-15T16:00:00 | 2020-12-31T23:59:59 |

  Scenario: Límites inclusivos
    When consulto el precio del producto 35455 de la cadena 1 en "2020-06-14T18:30:00"
    Then la tarifa es 2

  Scenario: Sin precio aplicable
    When consulto el precio del producto 35455 de la cadena 1 en "2019-01-01T00:00:00"
    Then la respuesta es 404 con formato Problem Details

  Scenario: Empate de prioridad
    Given dos tarifas candidatas con la misma prioridad máxima
    When consulto el precio en un instante que ambas cubren
    Then se devuelve la de START_DATE más reciente

  Scenario: Producto inexistente
    When consulto el precio del producto 99999 de la cadena 1 en "2020-06-14T10:00:00"
    Then la respuesta es 404

  Scenario Outline: Parámetros incorrectos
    When consulto con <parametros>
    Then la respuesta es 400 con formato Problem Details

    Examples:
      | parametros                         |
      | sin brandId                        |
      | applicationDate = "14/06/2020"     |
      | productId = "abc"                  |
      | productId = -1                     |
```

## 8. Requisitos no funcionales

| ID | Requisito |
|---|---|
| RNF-01 | Java 21 y Spring Boot 4.1 (una versión con soporte OSS vigente), con build en Maven. |
| RNF-02 | Base de datos en memoria H2, inicializada con los datos de §6. |
| RNF-03 | Arquitectura hexagonal **obligatoria**: el dominio y la aplicación no dependen de frameworks. |
| RNF-04 | API first: el contrato OpenAPI es la fuente de verdad y el código se genera a partir de él. |
| RNF-05 | Código mínimo: sin funcionalidad no pedida, sin código muerto y con dependencias justificadas. |
| RNF-06 | Tests unitarios y tests e2e que cubran todos los escenarios de §7. |
| RNF-07 | Documentación navegable con Swagger UI. |
| RNF-08 | Ejecutable con Docker. |
| RNF-09 | README con instrucciones para ejecutar y testear, y con las decisiones de diseño. |

## 9. Preguntas abiertas

| # | Pregunta | Propuesta |
|---|---|---|
| P-01 | ¿Qué ocurre si dos candidatas tienen la misma prioridad? | ✅ **Decidido:** gana la de `START_DATE` más reciente (RN-04). |
| P-02 | ¿Se incluye la moneda en la respuesta (RF-08)? | ✅ **Decidido:** sí (RN-05). |
| P-03 | ¿Se modela la FK `BRAND_ID` → cadena? | ✅ **Decidido:** tabla `BRANDS` y FK solo en el esquema SQL; sin entidad ni código Java (RNF-05). |

## 10. Fuera de alcance

Alta, baja y modificación de precios. Autenticación. Paginación. Caché. Conversión de moneda. Base de datos persistente.

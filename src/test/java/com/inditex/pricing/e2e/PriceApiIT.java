package com.inditex.pricing.e2e;

import io.restassured.common.config.NumberReturnType;
import io.restassured.config.JsonConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Named.named;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PriceApiIT {

    private static final String PRICES_PATH = "/api/v1/prices";
    private static final RestAssuredConfig BIG_DECIMAL_CONFIG = RestAssuredConfig.config()
            .jsonConfig(JsonConfig.jsonConfig().numberReturnType(NumberReturnType.BIG_DECIMAL));

    @LocalServerPort
    private int port;

    @ParameterizedTest(name = "{0}: {1} -> price list {2}")
    @CsvSource({
            "T1, 2020-06-14T10:00:00, 1, 35.50, 2020-06-14T00:00:00, 2020-12-31T23:59:59",
            "T2, 2020-06-14T16:00:00, 2, 25.45, 2020-06-14T15:00:00, 2020-06-14T18:30:00",
            "T3, 2020-06-14T21:00:00, 1, 35.50, 2020-06-14T00:00:00, 2020-12-31T23:59:59",
            "T4, 2020-06-15T10:00:00, 3, 30.50, 2020-06-15T00:00:00, 2020-06-15T11:00:00",
            "T5, 2020-06-16T21:00:00, 4, 38.95, 2020-06-15T16:00:00, 2020-12-31T23:59:59"
    })
    void shouldReturnApplicablePrice_forStatementScenarios(String scenario, String applicationDate, int priceList,
                                                           BigDecimal price, String startDate, String endDate) {
        request()
                .queryParam("applicationDate", applicationDate)
                .queryParam("productId", 35455)
                .queryParam("brandId", 1)
        .when()
                .get(PRICES_PATH)
        .then()
                .statusCode(HttpStatus.OK.value())
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body("productId", equalTo(35455))
                .body("brandId", equalTo(1))
                .body("priceList", equalTo(priceList))
                .body("startDate", equalTo(startDate))
                .body("endDate", equalTo(endDate))
                .body("price", comparesEqualTo(price))
                .body("currency", equalTo("EUR"));
    }

    @Test
    void shouldIncludePriceList_whenApplicationDateEqualsEndDate() {
        request()
                .queryParam("applicationDate", "2020-06-14T18:30:00")
                .queryParam("productId", 35455)
                .queryParam("brandId", 1)
        .when()
                .get(PRICES_PATH)
        .then()
                .statusCode(HttpStatus.OK.value())
                .body("priceList", equalTo(2));
    }

    @Test
    void shouldReturnNotFoundProblem_whenNoPriceApplies() {
        request()
                .queryParam("applicationDate", "2019-01-01T00:00:00")
                .queryParam("productId", 35455)
                .queryParam("brandId", 1)
        .when()
                .get(PRICES_PATH)
        .then()
                .statusCode(HttpStatus.NOT_FOUND.value())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .body("status", equalTo(404));
    }

    @Test
    void shouldReturnNotFoundProblem_whenProductDoesNotExist() {
        request()
                .queryParam("applicationDate", "2020-06-14T10:00:00")
                .queryParam("productId", 99999)
                .queryParam("brandId", 1)
        .when()
                .get(PRICES_PATH)
        .then()
                .statusCode(HttpStatus.NOT_FOUND.value())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .body("status", equalTo(404));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRequests")
    void shouldReturnBadRequestProblem_whenParametersAreInvalid(Map<String, ?> queryParams) {
        request()
                .queryParams(queryParams)
        .when()
                .get(PRICES_PATH)
        .then()
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .body("status", equalTo(400));
    }

    @Test
    void shouldDescribeViolatedParameter_whenProductIdIsNotPositive() {
        request()
                .queryParam("applicationDate", "2020-06-14T10:00:00")
                .queryParam("productId", -1)
                .queryParam("brandId", 1)
        .when()
                .get(PRICES_PATH)
        .then()
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .body("detail", equalTo("productId: must be greater than or equal to 1"));
    }

    private static Stream<Arguments> invalidRequests() {
        return Stream.of(
                invalidRequest("missing brandId",
                        Map.of("applicationDate", "2020-06-14T10:00:00", "productId", "35455")),
                invalidRequest("applicationDate=14/06/2020",
                        Map.of("applicationDate", "14/06/2020", "productId", "35455", "brandId", "1")),
                invalidRequest("productId=abc",
                        Map.of("applicationDate", "2020-06-14T10:00:00", "productId", "abc", "brandId", "1")),
                invalidRequest("productId=-1",
                        Map.of("applicationDate", "2020-06-14T10:00:00", "productId", "-1", "brandId", "1")));
    }

    private static Arguments invalidRequest(String name, Map<String, String> queryParams) {
        return Arguments.of(named(name, queryParams));
    }

    private RequestSpecification request() {
        return given().port(port).config(BIG_DECIMAL_CONFIG);
    }
}

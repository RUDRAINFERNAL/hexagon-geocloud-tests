package com.hexagon.geocloud.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.hexagon.geocloud.Config;
import com.hexagon.geocloud.support.TestContext;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ApiStepDefinitions {
    private static final String SHARED_GROUPED_ASSET_QUERY = """
            query sharedGroupedAsset($sharingCodeId: ID!) {
              sharedGroupedAsset(sharingCodeId: $sharingCodeId) {
                __typename
                ... on SharedGroupedAssetOutput { id auth }
                ... on BaseErrorInterface { message }
              }
            }
            """;

    private static final String ANNOTATION_MEASUREMENTS_QUERY = """
            query getAnnotationMeasurements($groupedAssetId: ID!) {
              asset(groupedAssetId: $groupedAssetId) {
                __typename
                ... on GroupedAssetOutput {
                  id
                  measurementAnnotations {
                    title
                    data {
                      measurementType
                      points { x y z }
                    }
                  }
                }
                ... on BaseErrorInterface { message }
              }
            }
            """;

    private static final String SHARING_CODES_QUERY = """
            query getAssetSharingCodes($groupedAssetId: ID!) {
              asset(groupedAssetId: $groupedAssetId) {
                __typename
                ... on GroupedAssetOutput {
                  id
                  sharingCodes { sharingCodeId expireAt }
                }
                ... on BaseErrorInterface { message }
              }
            }
            """;

    private final TestContext context;
    private String signature;
    private JsonNode response;

    public ApiStepDefinitions(TestContext context) {
        this.context = context;
    }

    @Given("I authenticate with the public sharing code")
    public void authenticateWithPublicSharingCode() throws Exception {
        JsonNode payload = execute(
                "sharedGroupedAsset",
                SHARED_GROUPED_ASSET_QUERY,
                Map.of("sharingCodeId", Config.SHARING_CODE),
                null);
        JsonNode sharedAsset = payload.path("data").path("sharedGroupedAsset");
        verify("data.sharedGroupedAsset identifies the expected shared asset",
                () -> {
                    assertEquals("SharedGroupedAssetOutput", sharedAsset.path("__typename").asText());
                    assertEquals(Config.GROUPED_ASSET_ID, sharedAsset.path("id").asText());
                },
                "Expected __typename=SharedGroupedAssetOutput and asset id=" + Config.GROUPED_ASSET_ID
                        + "; actual response object: " + sharedAsset);
        JsonNode auth = sharedAsset.path("auth");
        verify("data.sharedGroupedAsset.auth contains a non-empty signature",
                () -> {
                    assertTrue(auth.isTextual(), "Authentication auth value must be a string");
                    assertFalse(auth.asText().isBlank(), "Authentication signature must not be blank");
                },
                "A non-empty signature was extracted; its value is intentionally not included in the report.");
        signature = auth.asText();
    }

    @When("I request the shared asset measurements")
    public void requestSharedAssetMeasurements() throws Exception {
        response = execute(
                "getAnnotationMeasurements",
                ANNOTATION_MEASUREMENTS_QUERY,
                Map.of("groupedAssetId", Config.GROUPED_ASSET_ID),
                signature);
    }

    @Then("the response contains both measurement names and point coordinates")
    public void verifyMeasurementNamesAndCoordinates() {
        JsonNode asset = groupedAsset();
        JsonNode measurements = asset.path("measurementAnnotations");
        verify("data.asset.measurementAnnotations is an array containing exactly two entries",
                () -> {
                    assertTrue(measurements.isArray(), "measurementAnnotations must be a JSON array");
                    assertEquals(2, measurements.size(), "Expected two annotation measurements");
                },
                "Expected 2 measurements; actual value: " + measurements);

        Map<String, JsonNode> measurementsByName = new HashMap<>();
        for (JsonNode measurement : measurements) {
            verify("measurementAnnotations[].title is a non-empty unique string",
                    () -> {
                        assertTrue(measurement.isObject(), "Each measurement must be a JSON object");
                        assertTrue(measurement.path("title").isTextual(),
                                "Each measurement title must be a string");
                        String title = measurement.path("title").asText();
                        assertFalse(title.isBlank(), "Every measurement must have a title");
                        assertNull(measurementsByName.putIfAbsent(title, measurement),
                                "Duplicate measurement title: " + title);
                    },
                    "Measurement entry: " + measurement);
        }
        verify("measurementAnnotations[].title values match the expected names",
                () -> assertEquals(Set.of("measurement1", "measurement2"), measurementsByName.keySet()),
                "Expected [measurement1, measurement2]; actual titles: " + measurementsByName.keySet());

        JsonNode firstPoints = measurementPoints(measurementsByName, "measurement1");
        verifyPointArray("measurement1", firstPoints);
        assertPoint("measurement1", 1, firstPoints.get(0),
                16.25867527790936, -10.579873615667026, 8.377598115243018);
        assertPoint("measurement1", 2, firstPoints.get(1),
                24.619057880806338, -8.137530433900253, 8.395526081323624);

        JsonNode secondPoints = measurementPoints(measurementsByName, "measurement2");
        verifyPointArray("measurement2", secondPoints);
        assertPoint("measurement2", 1, secondPoints.get(0),
                25.066753712012186, -8.081949689609615, 8.352087453007698);
        assertPoint("measurement2", 2, secondPoints.get(1),
                32.21741748342676, -3.8821982927314878, 8.374864705838263);
    }

    @When("I request the shared asset sharing codes")
    public void requestSharedAssetSharingCodes() throws Exception {
        response = execute(
                "getAssetSharingCodes",
                SHARING_CODES_QUERY,
                Map.of("groupedAssetId", Config.GROUPED_ASSET_ID),
                signature);
    }

    @Then("the response contains the expected sharing code and expiration time")
    public void verifySharingCodeAndExpiration() {
        JsonNode codes = groupedAsset().path("sharingCodes");
        verify("data.asset.sharingCodes is a JSON array",
                () -> assertTrue(codes.isArray(), "sharingCodes must be a JSON array"),
                "Actual value: " + codes);
        JsonNode expectedCode = null;
        for (JsonNode code : codes) {
            verify("sharingCodes[].sharingCodeId is a string",
                    () -> assertTrue(code.path("sharingCodeId").isTextual(),
                            "Each sharing code ID must be a string"),
                    "Sharing-code entry: " + code);
            if (Config.SHARING_CODE.equals(code.path("sharingCodeId").asText())) {
                JsonNode matchedCode = expectedCode;
                verify("sharingCodes[].sharingCodeId contains the expected code at most once",
                        () -> assertNull(matchedCode, "The expected sharing code must appear only once"),
                        "Expected code: " + Config.SHARING_CODE);
                expectedCode = code;
            }
        }
        JsonNode matchedCode = expectedCode;
        verify("data.asset.sharingCodes contains the expected code",
                () -> assertNotNull(matchedCode, "Expected sharing code was not returned"),
                "Expected sharing code: " + Config.SHARING_CODE);
        JsonNode expirationCode = expectedCode;
        verify("Expected sharingCodes[].expireAt is a string",
                () -> assertTrue(expirationCode.path("expireAt").isTextual(), "expireAt must be a string"),
                "Actual entry: " + expirationCode);
        String expireAt = expirationCode.path("expireAt").asText();
        verify("Expected sharingCodes[].expireAt matches the configured timestamp",
                () -> {
                    assertFalse(expireAt.isBlank(), "expireAt must not be blank");
                    assertEquals(Config.EXPECTED_SHARING_CODE_EXPIRY, expireAt);
                },
                "Expected: " + Config.EXPECTED_SHARING_CODE_EXPIRY + "; actual: " + expireAt);
        verify("Expected sharingCodes[].expireAt is in the future",
                () -> assertTrue(Instant.parse(expireAt).isAfter(Instant.now()),
                        "Sharing code should not be expired"),
                "Verified expiration: " + expireAt + "; comparison: expiration > current UTC time");
    }

    private JsonNode execute(
            String operationName,
            String query,
            Map<String, Object> variables,
            String authToken) throws Exception {
        GraphQLClient.Result result = GraphQLClient.execute(operationName, query, variables, authToken);
        context.attachApiResponse(result);
        verify("HTTP status is 200",
                () -> assertEquals(200, result.statusCode(), "Unexpected GraphQL HTTP status"),
                "Actual HTTP status: " + result.statusCode());
        JsonNode body = result.body();
        verify("Response body is a JSON object",
                () -> assertTrue(body.isObject(), "GraphQL response body must be a JSON object"),
                "Actual JSON node type: " + body.getNodeType());
        verify("GraphQL response contains no errors",
                () -> assertFalse(body.has("errors"), () -> "GraphQL errors present: " + body.path("errors")),
                "errors field absent; actual errors: " + body.path("errors"));
        verify("GraphQL response contains non-null data",
                () -> assertTrue(body.hasNonNull("data"), "GraphQL response must contain non-null data"),
                "data field: " + body.path("data"));
        return body;
    }

    private JsonNode groupedAsset() {
        JsonNode asset = response.path("data").path("asset");
        verify("data.asset is the expected grouped asset",
                () -> {
                    assertTrue(asset.isObject(), "asset must be a JSON object");
                    assertEquals("GroupedAssetOutput", asset.path("__typename").asText());
                    assertEquals(Config.GROUPED_ASSET_ID, asset.path("id").asText());
                },
                "Expected object __typename=GroupedAssetOutput and id=" + Config.GROUPED_ASSET_ID
                        + "; actual: " + asset);
        return asset;
    }

    private static JsonNode measurementPoints(Map<String, JsonNode> measurements, String name) {
        JsonNode measurement = measurements.get(name);
        assertNotNull(measurement, "Missing measurement: " + name);
        return measurement.path("data").path("points");
    }

    private void assertPoint(String measurementName, int pointIndex, JsonNode point,
                             double x, double y, double z) {
        verify("data.asset.measurementAnnotations[title=" + measurementName + "].data.points["
                        + (pointIndex - 1) + "] has expected finite X/Y/Z coordinates",
                () -> {
                    assertTrue(point.isObject(),
                            measurementName + " point " + pointIndex + " must be a JSON object");
                    assertCoordinate(measurementName, pointIndex, point, "x", x);
                    assertCoordinate(measurementName, pointIndex, point, "y", y);
                    assertCoordinate(measurementName, pointIndex, point, "z", z);
                },
                "Expected {x=" + x + ", y=" + y + ", z=" + z + "} within tolerance 1e-9; actual: " + point);
    }

    private static void assertCoordinate(
            String measurementName, int pointIndex, JsonNode point, String axis, double expected) {
        JsonNode coordinate = point.get(axis);
        assertNotNull(coordinate, measurementName + " point " + pointIndex + " is missing " + axis);
        assertTrue(coordinate.isNumber(),
                measurementName + " point " + pointIndex + " coordinate " + axis + " must be numeric");
        double actual = coordinate.asDouble();
        assertTrue(Double.isFinite(actual),
                measurementName + " point " + pointIndex + " coordinate " + axis + " must be finite");
        assertEquals(expected, actual, 1e-9,
                measurementName + " point " + pointIndex + " coordinate " + axis);
    }

    private void verifyPointArray(String measurementName, JsonNode points) {
        verify("data.asset.measurementAnnotations[title=" + measurementName
                        + "].data.points contains exactly two entries",
                () -> {
                    assertTrue(points.isArray(), measurementName + " points must be a JSON array");
                    assertEquals(2, points.size(), "Expected two points for " + measurementName);
                },
                "Expected 2 point objects; actual value: " + points);
    }

    private void verify(String checkpoint, Runnable assertion, String details) {
        try {
            assertion.run();
        } catch (AssertionError failure) {
            context.attachValidation(checkpoint, "FAIL", details + System.lineSeparator()
                    + "Assertion: " + failure.getMessage());
            throw failure;
        }
        context.attachValidation(checkpoint, "PASS", details);
    }
}

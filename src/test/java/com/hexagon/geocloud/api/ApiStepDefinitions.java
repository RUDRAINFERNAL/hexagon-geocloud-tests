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
        assertEquals("SharedGroupedAssetOutput", sharedAsset.path("__typename").asText());
        assertEquals(Config.GROUPED_ASSET_ID, sharedAsset.path("id").asText());
        signature = GraphQLClient.extractSignature(payload);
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
        assertEquals(2, measurements.size(), "Expected two annotation measurements");

        Map<String, JsonNode> measurementsByName = new HashMap<>();
        for (JsonNode measurement : measurements) {
            String title = measurement.path("title").asText();
            assertFalse(title.isBlank(), "Every measurement must have a title");
            assertNull(measurementsByName.putIfAbsent(title, measurement),
                    "Duplicate measurement title: " + title);
        }
        assertEquals(Set.of("measurement1", "measurement2"), measurementsByName.keySet());

        JsonNode firstPoints = measurementPoints(measurementsByName, "measurement1");
        assertEquals(2, firstPoints.size());
        assertPoint(firstPoints.get(0), 16.25867527790936, -10.579873615667026, 8.377598115243018);
        assertPoint(firstPoints.get(1), 24.619057880806338, -8.137530433900253, 8.395526081323624);

        JsonNode secondPoints = measurementPoints(measurementsByName, "measurement2");
        assertEquals(2, secondPoints.size());
        assertPoint(secondPoints.get(0), 25.066753712012186, -8.081949689609615, 8.352087453007698);
        assertPoint(secondPoints.get(1), 32.21741748342676, -3.8821982927314878, 8.374864705838263);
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
        JsonNode expectedCode = null;
        for (JsonNode code : codes) {
            if (Config.SHARING_CODE.equals(code.path("sharingCodeId").asText())) {
                assertNull(expectedCode, "The expected sharing code must appear only once");
                expectedCode = code;
            }
        }
        assertNotNull(expectedCode, "Expected sharing code was not returned");
        String expireAt = expectedCode.path("expireAt").asText();
        assertEquals(Config.EXPECTED_SHARING_CODE_EXPIRY, expireAt);
        assertTrue(Instant.parse(expireAt).isAfter(Instant.now()), "Sharing code should not be expired");
    }

    private JsonNode execute(
            String operationName,
            String query,
            Map<String, Object> variables,
            String authToken) throws Exception {
        GraphQLClient.Result result = GraphQLClient.execute(operationName, query, variables, authToken);
        context.attachRequestTiming(result);
        assertEquals(200, result.statusCode(), "Unexpected GraphQL HTTP status");
        JsonNode body = result.body();
        assertFalse(body.has("errors"), () -> "GraphQL errors present: " + body.path("errors"));
        return body;
    }

    private JsonNode groupedAsset() {
        JsonNode asset = response.path("data").path("asset");
        assertEquals("GroupedAssetOutput", asset.path("__typename").asText());
        assertEquals(Config.GROUPED_ASSET_ID, asset.path("id").asText());
        return asset;
    }

    private static JsonNode measurementPoints(Map<String, JsonNode> measurements, String name) {
        JsonNode measurement = measurements.get(name);
        assertNotNull(measurement, "Missing measurement: " + name);
        return measurement.path("data").path("points");
    }

    private static void assertPoint(JsonNode point, double x, double y, double z) {
        assertEquals(x, point.path("x").asDouble(), 1e-9);
        assertEquals(y, point.path("y").asDouble(), 1e-9);
        assertEquals(z, point.path("z").asDouble(), 1e-9);
    }
}

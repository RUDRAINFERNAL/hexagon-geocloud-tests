package com.hexagon.geocloud.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hexagon.geocloud.Config;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

public final class GraphQLClient {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private GraphQLClient() {}

    public static Result execute(
            String operationName,
            String query,
            Map<String, Object> variables,
            String authToken) throws Exception {
        Map<String, Object> body = Map.of(
                "operationName", operationName,
                "query", query,
                "variables", variables);
        String json = MAPPER.writeValueAsString(body);

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(Config.GRAPHQL_ENDPOINT))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));

        if (authToken != null && !authToken.isBlank()) {
            builder.header("Authorization", "Signature " + authToken);
        }

        Instant sentAt = Instant.now();
        long startNanos = System.nanoTime();
        HttpResponse<String> resp = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        long elapsedNanos = System.nanoTime() - startNanos;
        Instant receivedAt = Instant.now();
        JsonNode responseBody = MAPPER.readTree(resp.body());
        return new Result(operationName, responseBody, resp.statusCode(), sentAt, receivedAt, elapsedNanos);
    }

    public static String extractSignature(JsonNode response) {
        JsonNode auth = response.path("data").path("sharedGroupedAsset").path("auth");
        if (!auth.isTextual() || auth.asText().isBlank()) {
            throw new IllegalStateException("No auth signature in response: " + response);
        }
        return auth.asText();
    }

    public record Result(
            String operationName,
            JsonNode body,
            int statusCode,
            Instant sentAt,
            Instant receivedAt,
            long elapsedNanos) {}
}

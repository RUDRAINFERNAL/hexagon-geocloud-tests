package com.hexagon.geocloud.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hexagon.geocloud.api.GraphQLClient;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import io.cucumber.java.Scenario;

import java.util.Locale;

public final class TestContext {
    private static final ObjectMapper JSON = new ObjectMapper();
    private Playwright playwright;
    private Browser browser;
    private BrowserContext browserContext;
    private Page page;
    private Scenario scenario;
    private int screenshotIndex;

    public void startBrowser() {
        playwright = Playwright.create();
        String browserName = System.getProperty("browser", "chromium").toLowerCase(Locale.ROOT);
        BrowserType browserType = switch (browserName) {
            case "chromium" -> playwright.chromium();
            case "firefox" -> playwright.firefox();
            case "webkit" -> playwright.webkit();
            default -> throw new IllegalArgumentException(
                    "Unsupported browser '" + browserName + "'. Choose chromium, firefox, or webkit.");
        };
        boolean headless = Boolean.parseBoolean(System.getProperty("headless", "true"));
        browser = browserType.launch(new BrowserType.LaunchOptions().setHeadless(headless));
        browserContext = browser.newContext();
        page = browserContext.newPage();
        page.setDefaultTimeout(30_000);
    }

    public Page page() {
        if (page == null) {
            throw new IllegalStateException("The browser has not been started for this scenario.");
        }
        return page;
    }

    public void setScenario(Scenario scenario) {
        this.scenario = scenario;
        screenshotIndex = 0;
    }

    public void attachApiResponse(GraphQLClient.Result result) {
        String report = String.format(Locale.ROOT, """
                GraphQL operation: %s
                HTTP status: %d
                Request sent (UTC): %s
                Response received (UTC): %s
                Round-trip time: %.3f ms
                Response body (JSON): attached separately; authentication values are redacted.
                """,
                result.operationName(),
                result.statusCode(),
                result.sentAt(),
                result.receivedAt(),
                result.elapsedNanos() / 1_000_000.0);
        scenario.attach(report, "text/plain", "API exchange - " + result.operationName());
        JsonNode response = result.body().deepCopy();
        redactSecrets(response);
        try {
            scenario.attach(JSON.writerWithDefaultPrettyPrinter().writeValueAsString(response),
                    "text/plain", "API response JSON - " + result.operationName());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not format the GraphQL response for the test report", exception);
        }
    }

    public void attachValidation(String checkpoint, String status, String details) {
        scenario.attach(String.format("%s: %s%n%s", status, checkpoint, details),
                "text/plain", "API validation - " + checkpoint);
    }

    private static void redactSecrets(JsonNode node) {
        if (node.isObject()) {
            ObjectNode object = (ObjectNode) node;
            object.fields().forEachRemaining(entry -> {
                String fieldName = entry.getKey().toLowerCase(Locale.ROOT);
                if (fieldName.equals("auth") || fieldName.equals("authorization")
                        || fieldName.equals("signature") || fieldName.equals("token")) {
                    object.put(entry.getKey(), "[REDACTED]");
                } else {
                    redactSecrets(entry.getValue());
                }
            });
        } else if (node.isArray()) {
            node.forEach(TestContext::redactSecrets);
        }
    }

    public void attachScreenshot() {
        if (page != null && scenario != null) {
            screenshotIndex++;
            scenario.attach(
                    page.screenshot(new Page.ScreenshotOptions().setFullPage(true)),
                    "image/png",
                    "UI step screenshot " + screenshotIndex);
        }
    }

    public void closeBrowser() {
        if (browserContext != null) {
            browserContext.close();
            browserContext = null;
        }
        if (browser != null) {
            browser.close();
            browser = null;
        }
        if (playwright != null) {
            playwright.close();
            playwright = null;
        }
        page = null;
    }
}

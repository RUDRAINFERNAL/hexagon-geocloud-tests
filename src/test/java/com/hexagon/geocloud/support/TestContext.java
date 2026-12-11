package com.hexagon.geocloud.support;

import com.hexagon.geocloud.api.GraphQLClient;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import io.cucumber.java.Scenario;

import java.util.Locale;

public final class TestContext {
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

    public void attachRequestTiming(GraphQLClient.Result result) {
        String report = String.format(Locale.ROOT, """
                GraphQL operation: %s
                HTTP status: %d
                Request sent (UTC): %s
                Response received (UTC): %s
                Round-trip time: %.3f ms
                """,
                result.operationName(),
                result.statusCode(),
                result.sentAt(),
                result.receivedAt(),
                result.elapsedNanos() / 1_000_000.0);
        scenario.attach(report, "text/plain", "API timing - " + result.operationName());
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

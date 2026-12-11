package com.hexagon.geocloud.ui;

import com.hexagon.geocloud.Config;
import com.hexagon.geocloud.support.TestContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class UiStepDefinitions {
    private final TestContext context;

    public UiStepDefinitions(TestContext context) {
        this.context = context;
    }

    @Given("I open the shared point cloud using {string} units")
    public void openSharedPointCloud(String measurementUnit) {
        context.startBrowser();
        context.page().navigate(Config.sharedAssetUrl(measurementUnit));
    }

    @When("I open the Measurements panel")
    public void openMeasurementsPanel() {
        Page page = context.page();
        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Open measurement tool")).click();
        page.getByText("Measurements", new Page.GetByTextOptions().setExact(true)).waitFor();
    }

    @Then("I see two measurements with the expected metric distances")
    public void verifyMetricMeasurements() {
        assertMeasurements("8.7098 m", "8.2928 m");
    }

    @Then("I see two measurements with the expected distances in feet")
    public void verifyImperialMeasurements() {
        assertMeasurements("28.5756'", "27.2073'");
    }

    private void assertMeasurements(String firstDistance, String secondDistance) {
        Locator rows = context.page().getByRole(AriaRole.LISTITEM);
        rows.first().waitFor();
        assertEquals(2, rows.count(), "Expected exactly two measurements");
        List<String> renderedMeasurements = rows.allInnerTexts();
        assertTrue(renderedMeasurements.get(0).contains("measurement1"));
        assertTrue(renderedMeasurements.get(0).contains(firstDistance));
        assertTrue(renderedMeasurements.get(1).contains("measurement2"));
        assertTrue(renderedMeasurements.get(1).contains(secondDistance));
    }
}

package com.hexagon.geocloud.ui;

import com.hexagon.geocloud.Config;
import com.hexagon.geocloud.support.TestContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        assertMeasurements(Map.of(
                "measurement1", "8.7098 m",
                "measurement2", "8.2928 m"));
    }

    @Then("I see two measurements with the expected distances in feet")
    public void verifyImperialMeasurements() {
        assertMeasurements(Map.of(
                "measurement1", "28.5756'",
                "measurement2", "27.2073'"));
    }

    private void assertMeasurements(Map<String, String> expectedDistances) {
        Locator measurementLists = context.page()
                .getByRole(AriaRole.LIST)
                .filter(new Locator.FilterOptions().setHas(
                        context.page().getByText("measurement1", new Page.GetByTextOptions().setExact(true))));
        measurementLists.first().waitFor();
        assertEquals(1, measurementLists.count(), "Expected one list containing the saved measurements");

        Locator rows = measurementLists.getByRole(AriaRole.LISTITEM);
        rows.first().waitFor();
        assertEquals(2, rows.count(), "Expected exactly two measurements");

        Set<String> actualNames = new HashSet<>();
        for (int index = 0; index < rows.count(); index++) {
            Locator row = rows.nth(index);
            List<String> matchedNames = expectedDistances.keySet().stream()
                    .filter(name -> row.getByText(name, new Locator.GetByTextOptions().setExact(true)).count() == 1)
                    .toList();
            assertEquals(1, matchedNames.size(), "Each measurement row must contain exactly one expected name");
            String name = matchedNames.getFirst();
            assertTrue(actualNames.add(name),
                    "Duplicate measurement row for " + name);
        }

        assertEquals(expectedDistances.keySet(), actualNames, "Unexpected measurement names");
        for (Map.Entry<String, String> expected : expectedDistances.entrySet()) {
            Locator row = rows.filter(new Locator.FilterOptions().setHas(
                    context.page().getByText(expected.getKey(), new Page.GetByTextOptions().setExact(true))));
            assertEquals(1, row.count(), "Expected one row for " + expected.getKey());
            assertEquals(1, row.getByText(expected.getValue(),
                    new Locator.GetByTextOptions().setExact(true)).count(),
                    "Unexpected displayed distance for " + expected.getKey());
        }
    }
}

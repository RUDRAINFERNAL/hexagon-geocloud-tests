package com.hexagon.geocloud.support;

import io.cucumber.java.After;
import io.cucumber.java.AfterStep;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;

public final class ScenarioHooks {
    private final TestContext context;

    public ScenarioHooks(TestContext context) {
        this.context = context;
    }

    @Before
    public void startScenario(Scenario scenario) {
        context.setScenario(scenario);
    }

    @AfterStep
    public void captureUiStep(Scenario scenario) {
        context.attachScreenshot();
    }

    @After
    public void closeScenario() {
        context.closeBrowser();
    }
}

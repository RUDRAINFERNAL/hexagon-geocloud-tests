@ui
Feature: View shared point-cloud measurements in the selected units
  As a GeoCloud user
  I want the shared asset measurements displayed in my selected unit system
  So that I can interpret their distances correctly

  Scenario: Display measurement distances in metric units
    Given I open the shared point cloud using "METRIC" units
    When I open the Measurements panel
    Then I see two measurements with the expected metric distances

  Scenario: Display measurement distances in international feet
    Given I open the shared point cloud using "IMPERIAL_INTERNATIONAL_FEET" units
    When I open the Measurements panel
    Then I see two measurements with the expected distances in feet

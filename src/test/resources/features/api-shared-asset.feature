@api
Feature: Verify shared point-cloud asset data through GraphQL
  As a consumer of a public shared asset
  I want to verify its measurements and sharing-code metadata
  So that the shared asset is accurate and accessible

  Background:
    Given I authenticate with the public sharing code

  Scenario: Retrieve the two measurement names and point coordinates
    When I request the shared asset measurements
    Then the response contains both measurement names and point coordinates

  Scenario: Retrieve the sharing code and its expiration time
    When I request the shared asset sharing codes
    Then the response contains the expected sharing code and expiration time

# Hexagon GeoCloud shared-asset tests

This repository contains an automated acceptance-test suite for the public shared point-cloud asset specified in the Hexagon GeoCloud pre-interview assignment. It exercises the existing GeoCloud UAT application; it does not contain or build the GeoCloud application itself.

The suite checks the asset through both its browser interface and GraphQL API. Browser scenarios use Playwright, and all four scenarios are described in Gherkin and executed through Cucumber on the JUnit Platform.

## Scope

| Tag | Scenario | Expected result |
| --- | --- | --- |
| `@ui` | Open the asset with metric units and view Measurements | Exactly two measurements: `measurement1` at `8.7098 m` and `measurement2` at `8.2928 m`. |
| `@ui` | Open the asset with international-feet units and view Measurements | Exactly two measurements: `measurement1` at `28.5756'` and `measurement2` at `27.2073'`. |
| `@api` | Fetch annotation measurements | The two named measurements and their two X/Y/Z points match the shared asset data, within `1e-9` numeric tolerance. |
| `@api` | Fetch asset sharing codes | The expected sharing code is present once, with the configured expiration timestamp; the timestamp must also be in the future. |

The grouped asset ID and sharing code are the public test values from the assignment. The browser uses a new Playwright context for each UI scenario so local storage and cookies from one unit setting cannot affect the other.

For the API scenarios, the test first calls `sharedGroupedAsset` without authentication, reads `data.sharedGroupedAsset.auth`, then sends the signature as `Authorization: Signature <signature>` on subsequent GraphQL requests. Assertions check the response type, GraphQL errors, HTTP status, and requested data; HTTP 200 by itself is not treated as a successful GraphQL result.

## Validation approach

- **UI:** Measurement rows are scoped to the Measurements list and matched to their exact names, so validation does not depend on display order. The suite checks the expected row count and exact distance text for each measurement.
- **API measurements:** The response must have the expected JSON structure, exactly the two expected unique measurement titles, and two points per measurement. Each point must provide finite numeric X, Y, and Z coordinates that match the fixture within `1e-9`.
- **Sharing code:** The expected code must appear exactly once. Its expiry must match the configured fixture value and be in the future.
- **Diagnostics:** Assertions identify the relevant measurement, point, or coordinate when a response is malformed or an expected value differs.

### API report details

Each API request adds an exchange summary and a formatted JSON response attachment to the Cucumber scenario. The response is the payload received from GraphQL; `auth`, `authorization`, `signature`, and `token` fields are redacted before attaching it. The exchange summary includes the operation name, HTTP status, send/receive timestamps, and client-observed round-trip time. No authorization header or signature value is reported.

The API `Then` steps add individual validation attachments as they execute. Each attachment is marked **PASS** or **FAIL**, names the exact GraphQL JSON path being checked, and includes the expected value/rule and actual value where useful. These appear under the relevant `Then` step in the report; HTTP/GraphQL envelope checks are attached under the request `When` step. The checks cover:

- HTTP 200, JSON object response, absence of GraphQL errors, and non-null `data`.
- For authentication: the returned type and asset ID, and presence of a non-empty signature (the signature itself is never shown).
- For measurements: `data.asset` has type `GroupedAssetOutput` and the configured ID; `data.asset.measurementAnnotations` has exactly two entries; their `title` values are non-empty, unique strings matching `measurement1` and `measurement2`; each `data.points` array contains two points; and all four points' X/Y/Z values are finite numbers matching their fixtures within `1e-9`.
- For sharing codes: `data.asset.sharingCodes` is an array of entries with string `sharingCodeId` fields; the configured code occurs exactly once; its `expireAt` is a non-empty string equal to the configured timestamp; and the timestamp is later than the current time.

## Prerequisites

- **JDK 25 or newer.** The compiler is configured with `--release 25`.
- **Network access** to `geocloud.uat-hxdr.com` and `uat-hxdr.com`; tests call the live UAT service.
- **Playwright browser binaries** for UI tests. Chromium is the default.
- On Linux, the Playwright browser's required system libraries must be installed on the machine or CI agent.

The included Maven Wrapper downloads and runs Maven **3.9.9**. A separate Maven installation is not required.

Check Java and the wrapper from the project root:

```bash
java -version
./mvnw -version
```

If Java is not on `PATH`, set `JAVA_HOME` to an installed JDK 25+ before running. For example, on macOS:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
export PATH="$JAVA_HOME/bin:$PATH"
```

## First-time setup and execution

1. From the project root, install the Playwright Chromium binary:

   ```bash
   ./mvnw exec:java \
     -Dexec.mainClass=com.microsoft.playwright.CLI \
     -Dexec.args="install chromium"
   ```

   Install `firefox` or `webkit` instead if you plan to use that browser. Browser binaries are installed once per machine/user environment, not on each test run.

2. Run the entire suite:

   ```bash
   ./run-tests.sh
   ```

The runner executes headless Chromium by default. Maven downloads project dependencies on the first run. A successful full run reports four scenarios; any test failure causes a non-zero process exit code.

### Select a suite or browser

```bash
./run-tests.sh --suite ui
./run-tests.sh --suite api
./run-tests.sh --suite ui --browser firefox
./run-tests.sh --suite ui --browser chromium --headed
./run-tests.sh --help
```

Supported suite values are `all`, `ui`, and `api`; supported browser values are `chromium`, `firefox`, and `webkit`. `--headed` displays the browser and therefore requires a desktop display. Install the selected browser binary before its first UI run.

The suite can also be started directly with Maven:

```bash
./mvnw test
./mvnw -Dcucumber.filter.tags=@ui test
./mvnw -Dcucumber.filter.tags=@api test
```

The shell runner is recommended for normal use because it validates the suite/browser options and passes them to Maven consistently.

## Project structure

```text
.
├── pom.xml                         Maven dependencies, compiler and test plugins
├── mvnw, .mvn/wrapper/             Maven 3.9.9 Wrapper
├── run-tests.sh                    Local test runner
├── Jenkinsfile                     Jenkins pipeline
└── src/test/
    ├── java/com/hexagon/geocloud/
    │   ├── Config.java             Asset identifiers, endpoints and expected expiry
    │   ├── GeoCloudCucumberTest.java Cucumber/JUnit Platform suite configuration
    │   ├── api/                    GraphQL client and API step definitions
    │   ├── ui/                     Playwright UI step definitions
    │   └── support/                Scenario context, lifecycle and report attachments
    └── resources/features/         Gherkin UI and API scenarios
```

There is no application source under `src/main`; this is an automation/test project. `pom.xml` declares the test dependencies and Maven plugins. Surefire discovers the JUnit Platform suite, which selects the Cucumber feature files. Cucumber maps Gherkin steps to the Java step definitions. PicoContainer provides scenario-scoped context shared by the definitions and hooks.

## Dependencies and their roles

All versions are pinned in `pom.xml`.

| Dependency | Version | Role |
| --- | --- | --- |
| Java | 25+ | Runtime and compiler target. |
| JUnit Jupiter | 5.11.4 | Assertions used by test step definitions. |
| JUnit Platform Suite | 1.11.4 | Launches the Cucumber engine through Surefire. |
| Cucumber Java, JUnit Platform Engine, PicoContainer | 7.20.1 | Gherkin execution, JUnit integration, and scenario-scoped dependency injection. |
| Playwright for Java | 1.49.0 | Browser automation and isolated browser contexts. |
| Jackson Databind | 2.18.2 | JSON serialization and parsing for GraphQL requests/responses. |
| Java `HttpClient` | JDK | Sends GraphQL HTTP requests; no separate HTTP-client library is used. |
| Maven Compiler Plugin | 3.13.0 | Compiles test sources for Java 25. |
| Maven Surefire Plugin | 3.5.2 | Runs the JUnit Platform suite during `test`. |
| Maven Exec Plugin | 3.5.0 | Runs the Playwright CLI to install browser binaries. |
| SLF4J Simple | 2.0.16 | Provides the test runtime's simple SLF4J logging implementation. |

## Test data configuration

The grouped asset ID, sharing code, service endpoints, and UI URL construction are centralized in `Config.java`. The expected sharing-code expiry defaults to `2027-03-31T16:04:30.836Z`, the value observed for the assignment fixture. The test compares the response to this expected timestamp and verifies it has not passed.

If Hexagon renews the sharing code, provide the new expected expiration in ISO-8601 UTC format:

```bash
GEOCLOUD_EXPECTED_SHARING_CODE_EXPIRY=2027-03-31T16:04:30.836Z ./run-tests.sh --suite api
```

This changes only the test's expected value; it does not renew or modify the asset. Update the value only after confirming the refreshed fixture's expiry.

## Reports

Each Maven test run writes reports under `target/`:

- `target/cucumber-reports/cucumber.html` — interactive Cucumber report with scenario and step statuses, durations, API timing attachments, and screenshots attached after UI steps.
- `target/cucumber-reports/cucumber.json` — machine-readable Cucumber results.
- `target/surefire-reports/` — Surefire/JUnit XML and text results for local inspection and CI publishing.

The API timing attachment records the operation name, HTTP status, client-side UTC request-send and response-received timestamps, and observed round-trip duration. This duration is measured by the test client and includes network time; it is not a measurement of server-only processing time. Authorization signatures and request headers are not included in the report attachment.

Open the HTML report after running the suite:

```bash
# macOS
open target/cucumber-reports/cucumber.html

# Linux desktop
xdg-open target/cucumber-reports/cucumber.html
```

## Jenkins

`Jenkinsfile` defines parameters for suite (`all`, `ui`, `api`), browser (`chromium`, `firefox`, `webkit`), and headed mode. The pipeline installs the selected Playwright browser when UI tests are included, runs `run-tests.sh`, publishes Surefire results, and archives/publishes the Cucumber report.

Configure the Jenkins agent with JDK 25+, network access to the UAT service, and the system libraries required by Playwright. Install the Jenkins **HTML Publisher** plugin for the HTML report stage; Jenkins' JUnit publisher is used for the Surefire XML results. Headed mode requires an available display and is normally left disabled on CI agents.

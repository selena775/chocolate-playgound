# Chocolate Playground

A small, standalone playground with three applications:

```text
Android (Kotlin + Compose + Apollo Kotlin)
    -> http://10.0.2.2:5000/graphql
GraphQL BFF (.NET 10 + Hot Chocolate)
    -> http://localhost:5001/api/chocolates
Catalogue REST API (.NET 10)
    -> immutable, in-memory sample data
```

## Prerequisites

- .NET 10 SDK. A local SDK is already installed in `.tools/dotnet` on this machine; `scripts/dotnet.sh` uses it automatically, falling back to your system SDK.
- Android Studio, JDK 17 or newer (JDK 21 recommended), Android SDK platform 36, and an emulator or connected device.
- Set the Android Studio Gradle JDK to its bundled JDK. On this Mac, command-line builds can use:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

No secrets, database, Docker, or external account is required.

## Start the backend

From this folder:

```bash
./scripts/run-backend.sh
```

This builds the solution and runs both servers. Ctrl+C stops both.
Open the GraphQL IDE at <http://localhost:5000/graphql> and run:

```graphql
query GetChocolates {
  chocolates {
    id
    name
    description
    cocoaPercentage
    priceInCents
    currency
  }
}
```

Or use curl:

```bash
curl --fail-with-body http://localhost:5000/graphql \
  -H 'Content-Type: application/json' \
  --data '{"query":"{ chocolates { id name priceInCents currency } }"}'
```

The REST API also supports `/api/chocolates/{id}`, returning 404 for unknown IDs.
Both services expose `/health` for process health; these endpoints do not check downstream availability.
The BFF uses a typed HTTP client, a five-second upstream timeout, cancellation propagation,
validated configuration, and logged failures with a `CATALOG_UNAVAILABLE` GraphQL error.

To run services independently in separate terminals:

```bash
./scripts/dotnet.sh run --project backend/Catalog.Api --no-launch-profile
./scripts/dotnet.sh run --project backend/Chocolate.Bff --no-launch-profile
```

Ports and the upstream address are in each service's `appsettings.json`.
Standard .NET environment overrides work, for example `Catalog__BaseUrl`.
Launch profiles are not used by these commands.

## Run Android

Open **`android/`** in Android Studio, sync Gradle, and run `app` on an emulator.
The screen loads chocolates through the BFF and offers Refresh and Retry. Tap a chocolate
to load its details with the `chocolateById` query; use Back to return to the catalogue.
The query returns a nullable chocolate: an unknown ID produces `null`, while upstream
failures produce a GraphQL error.

```bash
cd android
./gradlew :app:assembleDebug
```

The emulator's `10.0.2.2` address reaches your Mac's loopback interface.
For a USB-connected physical device, forward the BFF port and use localhost:

```bash
adb reverse tcp:5000 tcp:5000
./gradlew :app:installDebug -PgraphqlUrl=http://localhost:5000/graphql
adb shell am start -n com.example.chocolate/.MainActivity
```

Debug HTTP is permitted only for `10.0.2.2`, `localhost`, and `127.0.0.1`.
Other debug hosts need an explicit entry in the debug network security configuration.
Release builds disallow cleartext traffic and use a deliberately non-functional HTTPS localhost
placeholder. Set `-PreleaseGraphqlUrl=https://your-bff.example/graphql` for an actual deployment.
The local services bind to loopback by default; they are not exposed to your LAN.

## Schema and generated models

Apollo generates typed Kotlin models from `GetChocolates.graphql` and the committed
`schema.graphqls`; normal Gradle builds run code generation automatically.
After changing the BFF schema, start the backend and run:

```bash
./scripts/export-schema.sh
cd android
./gradlew :app:generateApolloSources
```

Always update the operations when a schema change requires it. Do not edit generated Kotlin.

## Tests

```bash
./scripts/dotnet.sh test ChocolatePlayground.slnx
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug
# Optional Compose UI tests; requires a running emulator or connected device:
./gradlew :app:connectedDebugAndroidTest
```

With both backend services running, you can also exercise the complete generated
Apollo-to-BFF-to-REST request path without a device:

```bash
# From android/:
PLAYGROUND_GRAPHQL_URL=http://localhost:5000/graphql \
  ./gradlew :app:testDebugUnitTest --tests '*LiveBffTest' --rerun-tasks
```

The live test is explicitly skipped when `PLAYGROUND_GRAPHQL_URL` is unset.

.NET integration tests exercise the real BFF-to-REST pipeline in memory and verify upstream
failure reporting. Android JVM tests cover generated Apollo requests, response mapping,
GraphQL/HTTP errors, ViewModel loading, retry, duplicate refresh, and cancellation.

## Design choices

- One Android module, constructor injection with an application-scoped dependency container,
  a repository boundary, a ViewModel, immutable UI state, and lifecycle-aware StateFlow collection.
- One shared Apollo client; no network calls directly from composables.
- Integer cents plus an ISO currency code avoid floating-point money calculations.
- Server models and Android models are separated; GraphQL is the client contract.
- No authentication, persistence, mutations, pagination, or offline cache yet. This is a local
  learning project, not a production deployment. Add those only when the playground needs them.

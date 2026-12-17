# Simple instructions

## Start the backend

From the project root, run:

```bash
./scripts/run-backend.sh
```

Keep this terminal open while using the app. Press Ctrl+C to stop the servers.

- Catalogue API JSON: <http://localhost:5001/api/chocolates>
- GraphQL BFF IDE: <http://localhost:5000/graphql>

### Add a chocolate

Open the GraphQL BFF IDE and run:

```graphql
mutation {
  createChocolate(input: {
    name: "Hazelnut chocolate"
    description: "Chocolate with roasted hazelnuts."
    cocoaPercentage: 50
    priceInCents: 600
    currency: "AUD"
  }) {
    id
    name
  }
}
```

The server generates the ID. The app receives the new chocolate automatically
through its GraphQL subscription. Changes are in memory and are lost when the
catalogue server restarts.
Alternatively, press **Add chocolate** in the app, complete the form, and press
**Save**. If the subscription disconnects, press **Retry** to reconnect.
Press **Fetch chocolates (query)** to send a separate GraphQL HTTP request, which
can be inspected in Proxyman. It also retrieves changes made directly through
the REST API without disconnecting the subscription.

## Run on an Android emulator

### Emulator without Proxyman proxy settings

Open the `android/` folder in Android Studio, select the emulator, and press
**Run**. The debug app defaults to `http://10.0.2.2:5000/graphql`, where
`10.0.2.2` lets the emulator reach the backend on your Mac.

### Emulator configured with Proxyman

If the emulator configured for Proxyman cannot reach `10.0.2.2`, use the
following workaround. With the emulator and backend running, open a second
terminal and run:

```bash
adb reverse tcp:5000 tcp:5000
cd android
./gradlew :app:installDebug -PgraphqlUrl=http://localhost:5000/graphql
```

Then open **Chocolate Playground** on the emulator. `adb reverse` forwards
port 5000 on the emulator to port 5000 on your Mac; it does not configure
Proxyman itself. You may need to run it again after restarting the emulator.
Running the app from Android Studio without the `graphqlUrl` property may
reinstall it with the default `10.0.2.2` address.

Proxyman's proxy settings, rather than the certificate alone, may affect
connectivity. If the workaround also fails, check whether the emulator's
proxy settings allow requests to `localhost`.

## Original project request

Create a basic playground with a local .NET server, a Hot Chocolate GraphQL
BFF, and a Kotlin Android app using Apollo Client, following best practices.

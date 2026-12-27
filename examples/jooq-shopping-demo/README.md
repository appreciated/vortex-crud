# Ridgeline

<img src="src/main/resources/static/logo.png" width="72" alt="Ridgeline logo">

An outdoor gear shop built with Vortex CRUD, Vaadin, jOOQ and SQLite.

![Ridgeline storefront showing product categories and gear](../../img/screenshot-ridgeline.png)

## Run locally

From the repository root with Java 21, run `./gradlew :examples:jooq-shopping-demo:bootRun` and open [Ridgeline](http://localhost:8085/). Use `gradlew.bat` on Windows.

## Try it

1. Filter by **Packs**, **Apparel** or **Camp**, search by product name or color, and sort by price.
2. Open **Cirrus Rain Shell**. Some sizes are sold out. Save the shell or add an available size to your cart.
3. At checkout, choose **Central station**. A time window appears as a required step. Go back and switch locations to see the path change.
4. To test limited stock, add **Meadow 2P Tent** to the cart in two separate browser sessions before either places an order. One order claims the last tent. The other cart remains intact with an availability error.
5. The **Orders** page shows the exact prices and variants from checkout.

![Checkout review with three steps and the order summary](../../img/screenshot-ridgeline-checkout.png)

## What it exercises

- `PageRoute` composes the storefront, detail, cart, checkout and receipt views.
- `StepperForm` supports adding and removing steps by ID, preserving input components and returning to a step when validation fails. Supply a validator for each step and use the form validator for rules across steps.
- Checkout uses a programmatic transaction with configured Vortex CRUD data stores. Inventory, receipt rows and cart removal commit together. The test retries the same submission key and verifies that the losing checkout rolls back earlier writes.
- SQLite uses a single connection for this demo. A multi-instance storefront would need database-level coordination for competing inventory updates. The small catalog filters in memory. Guest carts and receipts are scoped to a browser session. Saved gear is held in that session. Checkout simulates pickup and collects no payment or address.

To regenerate the screenshots, run `./gradlew -DcaptureScreenshots=true :examples:jooq-shopping-demo:test --tests '*ReadmeScreenshotCaptureTest'` with Playwright Chromium installed.

The built-in image generator created [gear.png](src/main/resources/static/gear.png) from a prompt for a 3×3 product photo sheet on a neutral studio backdrop and [ridge.png](src/main/resources/static/ridge.png) from a prompt for a panoramic photograph of a hiker looking out over the Alps.

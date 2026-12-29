# Ridgeline

<img src="src/main/resources/static/logo.png" width="72" alt="Ridgeline logo">

An outdoor gear shop built with Vortex CRUD, Vaadin, jOOQ and PostgreSQL.

![Ridgeline storefront showing product categories and gear](../../img/screenshot-ridgeline.png)

## Run locally

The database runs in a PostgreSQL container that Gradle starts with Podman or Docker. From the repository root with Java 21, run `./gradlew :examples:ridgeline:bootRun` and open [Ridgeline](http://localhost:8085/). Use `gradlew.bat` on Windows.

## Try it

1. Filter by **Packs**, **Apparel** or **Camp**, search by product name or color, and sort by price.
2. Open **Cirrus Rain Shell**. Some sizes are sold out. Save the shell or add an available size to your cart.
3. At checkout, choose **Central station**. A time window appears as a required step. Go back and switch locations to see the path change.
   Enter a name and an email address, then choose how to pay. Payments are simulated: one test card is accepted, one is declined, and nothing asks for real card details. After a declined payment the cart and the stock are unchanged, so you can choose another way to pay.
4. To test limited stock, add **Meadow 2P Tent** to the cart in two separate browser sessions before either places an order. One order claims the last tent. The other cart remains intact with an availability error.
5. The **Orders** page shows the exact prices and variants from checkout. **Cancel order** returns the items to the stock.

![Checkout review with its steps and the order summary](../../img/screenshot-ridgeline-checkout.png)

## What it exercises

- `PageRoute` composes the storefront, detail, cart, checkout and receipt views.
- `StepperForm` supports adding and removing steps by ID, preserving input components and returning to a step when validation fails. Supply a validator for each step and use the form validator for rules across steps.
- `CheckoutService` handles cart changes, pickup rules, and order placement through configured datastores. It loads the variants and products for a cart in two batch reads and snapshots the items and prices shown for review.
- Order placement uses `VortexCrudTransactions` to commit inventory, receipt rows and cart removal together. The simulated payment runs last in the same transaction, so a declined card rolls everything back. Each stock update checks the previously read quantity in the same SQL statement. The database also enforces nonnegative stock and a unique request key per shopper.
- The checkout tests run two competing shoppers through one app instance, verify rollback for the losing cart, and retry the winning submission key. A separate test checks that a stale stock update leaves the newer value intact.
- The catalog filters, searches and sorts with a direct jOOQ query. All writes go through the datastores. Guest carts and receipts are scoped to a browser session. Saved gear is held in that session. Pickup and payment are simulated.

To regenerate the screenshots, run `./gradlew -DcaptureScreenshots=true :examples:ridgeline:test --tests '*ReadmeScreenshotCaptureTest'` with Playwright Chromium installed.

The built-in image generator created [gear.png](src/main/resources/static/gear.png) from a prompt for a 3×3 product photo sheet on a neutral studio backdrop and [ridge.png](src/main/resources/static/ridge.png) from a prompt for a panoramic photograph of a hiker looking out over the Alps.

# Ridgeline

<img src="src/main/resources/static/VAADIN/branding/logo.png" width="72" alt="Ridgeline logo">

An outdoor gear shop built with Vortex Forge, Vaadin, jOOQ and PostgreSQL.

![Ridgeline storefront showing product categories and gear](../../img/screenshot-ridgeline.png)

## Run locally

The database runs in a PostgreSQL container that Gradle starts with Podman or Docker. From the repository root with Java 25, run `./gradlew :examples:ridgeline:bootRun` and open [Ridgeline](http://localhost:8085/). Use `gradlew.bat` on Windows.

## Try it

1. Filter by **Packs**, **Apparel** or **Camp**, search by product name or color, and sort by price.
2. Open **Cirrus Rain Shell**. Some sizes are sold out. Save the shell or add an available size to your cart.
3. At checkout, choose **Central station**. A time window appears as a required step. Go back and switch locations to see the path change.
   Enter a name and an email address, then choose how to pay. Payments are simulated: one test card is accepted, one is declined, and nothing asks for real card details. After a declined payment the cart and the stock are unchanged, so you can choose another way to pay.
4. To test limited stock, add **Meadow 2P Tent** to the cart in two separate browser sessions before either places an order. One order claims the last tent. The other cart remains intact with an availability error.
5. The **Orders** page shows the exact prices and variants from checkout. **Cancel order** returns the items to the stock. Close the browser and come back later: the cart and the orders are still there.
   With a mail server, the shopper also gets a confirmation by email. The link in it opens the order in any browser, where the shopper follows its status or cancels it.
6. Choose **Staff sign-in** at the bottom of the shop and sign in as `max@mustermann.de` with the password `password`. Under **Staff**, drag an order to **Ready for pickup**, which also tells the shopper by email, and then to **Picked up**. The shopper sees the new status under **Orders**. Click an order to see its items.
7. New staff choose **Sign up** on the login page. Their account opens nothing until a colleague approves it under **Accounts**.
8. Under **Products**, staff create products, change prices and keep the options with their stock. A product appears in the shop once **Show in the shop** is set and it has an option. **Low stock** lists the options of which three or fewer are left; open one to enter a delivery. Products and options that were ordered can't be deleted, but products can be taken out of the shop.

![Product page with its options, price and stock](../../img/screenshot-ridgeline-product.png)

![Checkout review with its steps and the order summary](../../img/screenshot-ridgeline-checkout.png)

Staff drag orders through the statuses on a Kanban board:

![Staff board with an order to prepare](../../img/screenshot-ridgeline-staff.png)

They edit a product with its photo, options and stock in one form:

![Product form with photos, options and stock](../../img/screenshot-ridgeline-products.png)

![Options of which three or fewer are left](../../img/screenshot-ridgeline-low-stock.png)

## Emails

Without a mail server Ridgeline sends no emails. To read them, start [Mailpit](https://mailpit.axllent.org) and connect Ridgeline to it. All emails then appear at [localhost:54326](http://localhost:54326), and none leaves your computer:

```bash
./gradlew mailpit
./gradlew :examples:ridgeline:bootRun --args='--spring.mail.host=localhost --spring.mail.port=54325'
```

Shoppers get an email when they place an order, when staff mark it as ready for pickup and when it is cancelled, no matter by whom. The second one says whether they still have to pay. Emails leave only after the order is saved, so a declined payment sends none, and a mail server that fails doesn't undo anything. `OrderMailTest` reads the emails from Mailpit and cancels an order with its link. Set `ridgeline.public-url` to the address shoppers can reach.

## What it exercises

- `PageRoute` composes the storefront, detail, cart, checkout and receipt views.
- `StepperForm` supports adding and removing steps by ID, preserving input components and returning to a step when validation fails. Supply a validator for each step and use the form validator for rules across steps.
- The shop pages are `PageRoute`s with `publicAccess(true)`, so visitors open them without an account, while the staff board needs a sign-in.
- The staff board is a `KanbanRoute` over the orders. One `StateWorkflow` in `ShopTables` defines which status can follow and returns the items of a cancelled order to the stock, no matter whether the shopper or the staff cancel it.
- `ProductAdmin` configures the product and stock pages with a `GridRoute`, a `ListRoute` and a form with a collection. `PriceField` edits cents as dollars. The low stock list is the same datastore with a `visibleRecords` condition.
- `StockStore` only saves a stock if nobody changed the one staff saw, so an order that arrives in the meantime isn't overwritten.
- `CheckoutService` handles cart changes, pickup rules, and order placement through configured datastores. It loads the variants and products for a cart in two batch reads and snapshots the items and prices shown for review.
- Order placement uses `VortexTransactions` to commit inventory, receipt rows and cart removal together. The simulated payment runs last in the same transaction, so a declined card rolls everything back. Each stock update checks the previously read quantity in the same SQL statement. The database also enforces nonnegative stock and a unique request key per shopper.
- The checkout tests run two competing shoppers through one app instance, verify rollback for the losing cart, and retry the winning submission key. A separate test checks that a stale stock update leaves the newer value intact.
- The catalog filters, searches and sorts with a direct jOOQ query. All writes go through the datastores. A cookie that is valid for a year and that scripts can't read connects a browser with its cart and orders. Another browser or deleted cookies start with an empty cart. Saved gear is only kept until the session ends. Pickup and payment are simulated.

To regenerate the screenshots, run `./gradlew -DcaptureScreenshots=true :examples:ridgeline:test --tests '*ReadmeScreenshotCaptureTest'` with Playwright Chromium installed.

The built-in image generator created [gear.png](src/main/resources/static/VAADIN/branding/gear.png) from a prompt for a 3×3 product photo sheet on a neutral studio backdrop and [ridge.png](src/main/resources/static/VAADIN/branding/ridge.png) from a prompt for a panoramic photograph of a hiker looking out over the Alps.

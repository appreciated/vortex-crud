package com.github.appreciated.vortex_crud.demo.shopping;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.PickupLocation.CENTRAL;
import static com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.PickupLocation.RIVERFRONT;
import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class CheckoutTest {
    @Autowired ShopTables tables;
    @Autowired CheckoutService checkout;

    @Test
    void racingCheckoutsRollBackTheLosingCartAndKeepThePricePaid() throws Exception {
        var first = UUID.randomUUID().toString();
        var second = UUID.randomUUID().toString();
        // Both carts contain a pack followed by the last tent. A losing checkout must
        // roll back its earlier pack decrement, purchase line and cart deletion.
        for (var shopperId : List.of(first, second)) {
            checkout.changeQuantity(shopperId, 1, 1);
            checkout.changeQuantity(shopperId, 2, 1);
        }
        var firstReview = checkout.review(first);
        var secondReview = checkout.review(second);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> tryOrder(first, firstReview, ready, start));
            var b = executor.submit(() -> tryOrder(second, secondReview, ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int firstId = a.get(15, TimeUnit.SECONDS);
            int secondId = b.get(15, TimeUnit.SECONDS);
            assertTrue(firstId > 0 ^ secondId > 0);
            var winner = firstId > 0 ? first : second;
            var winningReview = firstId > 0 ? firstReview : secondReview;
            var loser = firstId > 0 ? second : first;
            int order = Math.max(firstId, secondId);
            assertEquals(order, checkout.placeOrder(winner, winningReview, RIVERFRONT, null));
            assertEquals(1, tables.purchases.dataStoreInstance().count());
            assertEquals(2, tables.lines.dataStoreInstance().count());
            assertTrue(checkout.cart(winner).isEmpty());
            assertEquals(2, checkout.cart(loser).size());
            assertTrue(checkout.receipts(loser).isEmpty());
            assertEquals(7, stock(1));
            assertEquals(0, stock(2));

            changePackPrice(15900);
            var receipt = checkout.receipts(winner).getFirst();
            var line = receipt.items().stream().filter(item -> item.skuId() == 1).findFirst().orElseThrow();
            assertEquals(14900, line.priceCents());
            changePackPrice(14900);
        }
    }

    @Test
    void priceChangesRequireAFreshReview() {
        var shopperId = UUID.randomUUID().toString();
        checkout.changeQuantity(shopperId, 4, 1);
        var review = checkout.review(shopperId);
        var products = tables.products.dataStoreInstance();
        var shell = products.getRecordById(3);
        shell.setPriceCents(12900);
        products.updateRecordById(shell);
        assertThrows(CheckoutService.CartChanged.class, () -> checkout.placeOrder(shopperId, review, RIVERFRONT, null));
        assertEquals(12900, checkout.review(shopperId).total());
        assertEquals(6, stock(4));
    }

    @Test
    void staleStockUpdatePreservesTheNewerValue() {
        var inventory = tables.variants.dataStoreInstance();
        var first = inventory.getRecordById(3);
        var stale = inventory.getRecordById(3);
        int originalStock = first.getStock();
        first.setStock(originalStock - 1);
        stale.setStock(originalStock - 2);

        assertTrue(inventory.updateRecordByIdIfUnchanged(first, SKU.STOCK, originalStock));
        assertFalse(inventory.updateRecordByIdIfUnchanged(stale, SKU.STOCK, originalStock));
        assertEquals(originalStock - 1, stock(3));
    }

    @Test
    void centralStationRequiresAnOfferedPickupWindow() {
        var shopperId = UUID.randomUUID().toString();
        checkout.changeQuantity(shopperId, 7, 1);
        var review = checkout.review(shopperId);
        assertThrows(IllegalArgumentException.class, () -> checkout.placeOrder(shopperId, review, CENTRAL, null));
        assertThrows(IllegalArgumentException.class, () -> checkout.placeOrder(shopperId, review, CENTRAL, "Midnight"));
        assertTrue(checkout.receipts(shopperId).isEmpty());
        assertEquals(1, checkout.itemCount(shopperId));
        assertEquals(15, stock(7));
    }

    private int tryOrder(String shopperId, CheckoutService.Review review, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        assertTrue(start.await(5, TimeUnit.SECONDS));
        try {
            return checkout.placeOrder(shopperId, review, RIVERFRONT, null);
        } catch (CheckoutService.CartChanged expected) {
            assertTrue(expected.getMessage().toLowerCase().contains("stock"));
            return 0;
        }
    }

    private int stock(int id) {
        return tables.variants.dataStoreInstance().getRecordById(id).getStock();
    }

    private void changePackPrice(int price) {
        var products = tables.products.dataStoreInstance();
        var pack = products.getRecordById(1);
        pack.setPriceCents(price);
        products.updateRecordById(pack);
    }
}

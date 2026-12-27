package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.jooq.TableField;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionOperations;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:file:shop_test?mode=memory&cache=shared")
class CheckoutTest {
    @Autowired ShopTables tables;
    @Autowired ReflectionService<TableField<?, ?>> fields;
    @Autowired TransactionOperations transactions;

    @Test
    void racingCheckoutsRollBackTheLosingCartAndKeepThePricePaid() throws Exception {
        var first = shopper();
        var second = shopper();
        // Both carts contain a pack followed by the last tent. A losing checkout must
        // roll back its earlier pack decrement, purchase line and cart deletion.
        for (var shop : List.of(first, second)) {
            shop.change(1, 1);
            shop.change(2, 1);
        }
        var firstReview = first.review();
        var secondReview = second.review();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> tryOrder(first, firstReview, start));
            var b = executor.submit(() -> tryOrder(second, secondReview, start));
            start.countDown();
            int firstId = a.get(15, TimeUnit.SECONDS);
            int secondId = b.get(15, TimeUnit.SECONDS);
            assertTrue(firstId > 0 ^ secondId > 0);
            var winner = firstId > 0 ? first : second;
            var winningReview = firstId > 0 ? firstReview : secondReview;
            var loser = firstId > 0 ? second : first;
            int order = Math.max(firstId, secondId);
            assertEquals(order, winner.place(winningReview, "Riverfront store", null));
            assertEquals(1, tables.purchases.dataStoreInstance().count());
            assertEquals(2, tables.lines.dataStoreInstance().count());
            assertTrue(winner.review().lines().isEmpty());
            assertEquals(2, loser.review().lines().size());
            assertEquals(7, stock(1));
            assertEquals(0, stock(2));

            changePackPrice(15900);
            var line = tables.lines.dataStoreInstance().getRecordsFromTableWhereColumnEquals(
                    PURCHASE_LINE.SKU_ID, 1, 0, 1).getFirst();
            assertEquals(14900, fields.getValue(line, PURCHASE_LINE.PRICE_CENTS));
            changePackPrice(14900);
        }
    }

    @Test
    void priceChangesRequireAFreshReview() {
        var shop = shopper();
        shop.change(4, 1);
        var review = shop.review();
        var products = tables.products.dataStoreInstance();
        var shell = products.getRecordById(3);
        fields.setValue(shell, PRODUCT.PRICE_CENTS, 12900);
        products.updateRecordById(shell);
        assertThrows(Storefront.CartChanged.class, () -> shop.place(review, "Riverfront store", null));
        assertEquals(12900, shop.review().total());
        assertEquals(6, stock(4));
    }

    private int tryOrder(Storefront view, Storefront.Review review, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            return view.place(review, "Riverfront store", null);
        } catch (Storefront.CartChanged expected) {
            assertTrue(expected.getMessage().contains("Insufficient stock"));
            return 0;
        }
    }

    private Storefront shopper() {
        return new Storefront(tables, fields, transactions, new Storefront.Shopper());
    }

    private int stock(int id) {
        return (int) fields.getValue(tables.variants.dataStoreInstance().getRecordById(id), SKU.STOCK);
    }

    private void changePackPrice(int price) {
        var products = tables.products.dataStoreInstance();
        var pack = products.getRecordById(1);
        fields.setValue(pack, PRODUCT.PRICE_CENTS, price);
        products.updateRecordById(pack);
    }
}

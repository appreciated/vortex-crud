package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.ProductRecord;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.SkuRecord;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.SKU;
import static org.junit.jupiter.api.Assertions.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class ProductAdminTest {
    @Autowired ShopTables tables;
    @Autowired CheckoutService checkout;
    @Autowired DSLContext dsl;
    @Autowired VortexCrudConfigService<?, ?, ?> configService;

    @Test
    void newProductsAppearInTheShopOnceTheyAreOfferedWithAnOption() {
        var stove = product("Ember Stove", false);
        var option = option(stove, "One burner", 5);
        assertFalse(shopShows("Ember Stove"));
        String shopper = UUID.randomUUID().toString();
        assertThrows(CheckoutService.CartChanged.class, () -> checkout.changeQuantity(shopper, option.getId(), 1));

        stove.setOffered(true);
        tables.products.dataStoreInstance().updateRecordById(stove);
        assertTrue(shopShows("Ember Stove"));
        checkout.changeQuantity(shopper, option.getId(), 1);

        product("Pine Lantern", true);
        assertFalse(shopShows("Pine Lantern"));
    }

    @Test
    void productsTakenOutOfTheShopCanNoLongerBeOrdered() {
        var hammock = product("Drift Hammock", true);
        String shopper = UUID.randomUUID().toString();
        checkout.changeQuantity(shopper, option(hammock, "Single", 5).getId(), 1);
        var review = checkout.review(shopper);

        hammock.setOffered(false);
        tables.products.dataStoreInstance().updateRecordById(hammock);
        assertThrows(CheckoutService.CartChanged.class, () -> order(shopper, review));
    }

    @Test
    void anOrderIsNotLostWhenStaffSaveTheStockTheySawBefore() {
        var option = option(product("Trail Poles", true), "Pair", 5);
        var inventory = tables.variants.dataStoreInstance();
        var delivery = inventory.getRecordById(option.getId());
        var renamed = inventory.getRecordById(option.getId());
        String shopper = UUID.randomUUID().toString();
        checkout.changeQuantity(shopper, option.getId(), 2);
        order(shopper, checkout.review(shopper));

        delivery.setStock(15);
        assertThrows(HookValidationException.class, () -> inventory.updateRecordById(delivery));
        renamed.setVariant("One pair");
        inventory.updateRecordById(renamed);
        assertEquals(3, inventory.getRecordById(option.getId()).getStock());

        var current = inventory.getRecordById(option.getId());
        current.setStock(13);
        inventory.updateRecordById(current);
        assertEquals(13, inventory.getRecordById(option.getId()).getStock());
    }

    @Test
    void onlyProductsWithoutOrdersCanBeDeleted() {
        var ordered = product("Dune Sandals", true);
        var orderedOption = option(ordered, "42", 5);
        var unsold = product("Fjord Gloves", true);
        var unsoldOption = option(unsold, "M", 5);
        String shopper = UUID.randomUUID().toString();
        checkout.changeQuantity(shopper, orderedOption.getId(), 1);
        order(shopper, checkout.review(shopper));
        checkout.changeQuantity(shopper, unsoldOption.getId(), 1);

        assertThrows(HookValidationException.class, () -> tables.products.dataStoreInstance().deleteRecord(ordered));
        assertThrows(HookValidationException.class, () -> tables.variants.dataStoreInstance().deleteRecord(orderedOption));
        tables.products.dataStoreInstance().deleteRecord(unsold);
        assertTrue(checkout.cart(shopper).isEmpty());
    }

    @Test
    void optionsOfAProductHaveDifferentNames() {
        var socks = product("Ridge Socks", true);
        option(socks, "M", 5);
        assertThrows(HookValidationException.class, () -> option(socks, "M", 5));
    }

    @Test
    void lowStockListsWhatHasToBeReordered() {
        var pan = product("Basalt Pan", true);
        var low = option(pan, "20 cm", 3);
        option(pan, "28 cm", 4);
        option(product("Old Pan", false), "20 cm", 0);

        List<?> listed = configService.configuration().routes().get("low-stock").dataStoreConfig().dataStoreInstance().getRecordsFromTable(0, 100);
        assertEquals(List.of(low.getId()), listed.stream().map(SkuRecord.class::cast).filter(sku -> sku.getId() >= low.getId()).map(SkuRecord::getId).toList());
    }

    private ProductRecord product(String name, boolean offered) {
        var product = new ProductRecord();
        product.setName(name);
        product.setCategory("Camp");
        product.setDescription("For the trail");
        product.setColor("Moss");
        product.setPriceCents(4900);
        product.setPhoto(2);
        product.setOffered(offered);
        tables.products.dataStoreInstance().insertRecord(product);
        return product;
    }

    private SkuRecord option(ProductRecord product, String variant, int stock) {
        var option = new SkuRecord();
        option.setProductId(product.getId());
        option.setVariant(variant);
        option.setStock(stock);
        tables.variants.dataStoreInstance().insertRecord(option);
        return tables.variants.dataStoreInstance().getRecordById(option.getId());
    }

    private void order(String shopper, CheckoutService.Review review) {
        checkout.placeOrder(shopper, review, new CheckoutService.OrderDetails(CheckoutService.PickupLocation.RIVERFRONT, null,
                new CheckoutService.Contact("Robin Hill", "robin@example.org"), CheckoutService.Payment.TEST_CARD, Locale.ENGLISH));
    }

    private boolean shopShows(String name) {
        return !Storefront.findProducts(dsl, "All gear", name, "Featured", 0).isEmpty();
    }
}

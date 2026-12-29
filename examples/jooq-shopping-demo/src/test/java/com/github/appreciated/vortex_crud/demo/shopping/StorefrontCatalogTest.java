package com.github.appreciated.vortex_crud.demo.shopping;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.ProductRecord;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class StorefrontCatalogTest {
    @Autowired DSLContext dsl;

    @Test
    void filtersByCategoryAndSortsByPrice() {
        assertEquals(List.of("Alpine 24L", "Basecamp Duffel", "Traverse 32L"), find("Packs", "", "Price low to high"));
        assertEquals(List.of("Traverse 32L", "Basecamp Duffel", "Alpine 24L"), find("Packs", "", "Price high to low"));
        assertEquals(List.of("Traverse 32L", "Alpine 24L", "Basecamp Duffel"), find("Packs", "", "Featured"));
    }

    @Test
    void searchesNameCategoryAndColorAsPlainText() {
        assertEquals(List.of("Glacier Bottle"), find("All gear", "CHALK", "Featured"));
        assertEquals(List.of("Traverse 32L"), find("All gear", "32l packs", "Featured"));
        assertEquals(List.of(), find("All gear", "%", "Featured"));
    }

    private List<String> find(String category, String term, String order) {
        return Storefront.findProducts(dsl, category, term, order, 0).stream().map(ProductRecord::getName).toList();
    }
}

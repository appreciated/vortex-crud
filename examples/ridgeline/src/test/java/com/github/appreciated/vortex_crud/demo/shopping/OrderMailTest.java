package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Contact;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.OrderDetails;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Payment;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.PickupLocation.RIVERFRONT;
import static org.junit.jupiter.api.Assertions.*;

/** Sends the mails to the Mailpit server that the Gradle task mailpit starts. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(properties = {
        "spring.mail.host=${MAILPIT_HOST:127.0.0.1}",
        "spring.mail.port=${MAILPIT_SMTP_PORT:54325}",
        "mailpit.api=http://${MAILPIT_HOST:127.0.0.1}:${MAILPIT_HTTP_PORT:54326}/api/v1/"
})
class OrderMailTest {
    @Autowired CheckoutService checkout;
    @Autowired ShopTables tables;
    @Value("${mailpit.api}") String mailpit;

    @Test
    void shoppersGetOneEmailForAPlacedOrderAndCancelItWithTheLink() {
        String shopper = UUID.randomUUID().toString();
        String email = shopper + "@example.org";
        checkout.changeQuantity(shopper, 1, 2);
        var review = checkout.review(shopper);

        assertThrows(CheckoutService.PaymentDeclined.class,
                () -> checkout.placeOrder(shopper, review, details(email, Payment.DECLINED_TEST_CARD)));
        assertEquals(List.of(), subjects(email));

        int id = checkout.placeOrder(shopper, review, details(email, Payment.TEST_CARD));
        checkout.placeOrder(shopper, review, details(email, Payment.TEST_CARD));
        assertEquals(List.of("Your Ridgeline order #" + id), subjects(email));

        String text = newestText(email);
        assertTrue(text.contains("Hello Robin Hill"), text);
        assertTrue(text.contains("2 × Traverse 32L · "), text);
        assertTrue(text.contains("Total: $298.00"), text);
        String token = text.replaceAll("(?s).*http://localhost:8085/order\\?token=(\\S+).*", "$1");

        assertTrue(checkout.orderOf(token.substring(1)).isEmpty());
        assertEquals(id, checkout.orderOf(token).orElseThrow().getId());
        checkout.cancelOrderOf(token);
        assertEquals(OrderStatus.CANCELLED, checkout.receipts(shopper).getFirst().status());
        assertEquals("Your Ridgeline order #" + id + " was cancelled", subjects(email).getFirst());
        assertTrue(newestText(email).contains("nothing to refund"), newestText(email));

        checkout.cancelOrderOf(token);
        assertEquals(2, subjects(email).size());
    }

    @Test
    void shoppersAreToldWhenTheirOrderIsReadyAndWhatIsLeftToPay() {
        String shopper = UUID.randomUUID().toString();
        String email = shopper + "@example.org";
        checkout.changeQuantity(shopper, 1, 1);
        int id = checkout.placeOrder(shopper, checkout.review(shopper), details(email, Payment.AT_PICKUP));

        move(id, OrderStatus.READY);
        assertEquals("Your Ridgeline order #" + id + " is ready for pickup", subjects(email).getFirst());
        String text = newestText(email);
        assertTrue(text.contains("Pickup: Riverfront store"), text);
        assertTrue(text.contains("To pay at pickup: $149.00"), text);
        assertTrue(text.contains("/order?token=" + tables.purchases.dataStoreInstance().getRecordById(id).getToken()), text);

        move(id, OrderStatus.PICKED_UP);
        assertEquals(2, subjects(email).size());
    }

    @Test
    void shoppersAreToldWhenStaffCancelTheirOrder() {
        String shopper = UUID.randomUUID().toString();
        String email = shopper + "@example.org";
        checkout.changeQuantity(shopper, 1, 1);
        int id = checkout.placeOrder(shopper, checkout.review(shopper), details(email, Payment.AT_PICKUP));

        move(id, OrderStatus.CANCELLED);
        assertEquals("Your Ridgeline order #" + id + " was cancelled", subjects(email).getFirst());
        assertTrue(newestText(email).contains("You don't have to pay anything."), newestText(email));
    }

    @Test
    void emailsUseTheLanguageOfTheOrder() {
        String shopper = UUID.randomUUID().toString();
        String email = shopper + "@example.org";
        checkout.changeQuantity(shopper, 1, 1);
        int id = checkout.placeOrder(shopper, checkout.review(shopper), new OrderDetails(RIVERFRONT, null, new Contact("Robin Hill", email), Payment.AT_PICKUP, Locale.GERMANY));
        assertEquals("Deine Ridgeline-Bestellung #" + id, subjects(email).getFirst());
        assertTrue(newestText(email).contains("Zahlung: Bei Abholung zahlen"), newestText(email));

        move(id, OrderStatus.READY);
        assertEquals("Deine Ridgeline-Bestellung #" + id + " ist abholbereit", subjects(email).getFirst());
    }

    private void move(int id, OrderStatus status) {
        var order = tables.purchases.dataStoreInstance().getRecordById(id);
        order.setStatus(status);
        tables.purchases.dataStoreInstance().updateRecordById(order);
    }

    private static OrderDetails details(String email, Payment payment) {
        return new OrderDetails(RIVERFRONT, null, new Contact("Robin Hill", email), payment, Locale.ENGLISH);
    }

    private List<String> subjects(String recipient) {
        return JsonPath.read(get("search?query=to:" + recipient), "$.messages[*].Subject");
    }

    private String newestText(String recipient) {
        String id = JsonPath.read(get("search?query=to:" + recipient), "$.messages[0].ID");
        return JsonPath.read(get("message/" + id), "$.Text");
    }

    private String get(String path) {
        return RestClient.create().get().uri(mailpit + path).retrieve().body(String.class);
    }
}

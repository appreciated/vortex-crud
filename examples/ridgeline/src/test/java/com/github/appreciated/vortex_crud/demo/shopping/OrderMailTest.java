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
    }

    private static OrderDetails details(String email, Payment payment) {
        return new OrderDetails(RIVERFRONT, null, new Contact("Robin Hill", email), payment);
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

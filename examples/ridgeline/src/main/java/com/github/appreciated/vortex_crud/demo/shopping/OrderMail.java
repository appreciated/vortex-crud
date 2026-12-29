package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Payment;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Receipt;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.PurchaseRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

import static com.github.appreciated.vortex_crud.demo.shopping.ShopUi.money;

@Component
class OrderMail {
    private static final Logger LOGGER = LoggerFactory.getLogger(OrderMail.class);

    private final ObjectProvider<JavaMailSender> mailServer;
    private final String publicUrl;
    private final String sender;

    OrderMail(ObjectProvider<JavaMailSender> mailServer, @Value("${ridgeline.public-url}") String publicUrl,
              @Value("${ridgeline.mail-sender}") String sender) {
        this.mailServer = mailServer;
        this.publicUrl = publicUrl;
        this.sender = sender;
    }

    void confirm(Receipt receipt, String token) {
        send(receipt.contact().email(), "Your Ridgeline order #" + receipt.id(), confirmation(receipt, link(token)));
    }

    void readyForPickup(PurchaseRecord order) {
        boolean unpaid = Payment.valueOf(order.getPayment()) == Payment.AT_PICKUP;
        send(order.getCustomerEmail(), "Your Ridgeline order #" + order.getId() + " is ready for pickup", """
                Hello %s,

                your order #%d is ready for pickup.

                Pickup: %s
                %s: %s

                See your order:
                %s
                """.formatted(order.getCustomerName(), order.getId(), order.getPickup(),
                unpaid ? "To pay at pickup" : "Already paid", money(order.getTotalCents()), link(order.getToken())));
    }

    void cancelled(PurchaseRecord order) {
        boolean unpaid = Payment.valueOf(order.getPayment()) == Payment.AT_PICKUP;
        send(order.getCustomerEmail(), "Your Ridgeline order #" + order.getId() + " was cancelled", """
                Hello %s,

                your order #%d for %s was cancelled.

                %s

                See your order:
                %s
                """.formatted(order.getCustomerName(), order.getId(), money(order.getTotalCents()),
                unpaid ? "You don't have to pay anything." : "The payment was simulated, so there is nothing to refund.",
                link(order.getToken())));
    }

    private String link(String token) {
        return publicUrl + "/order?token=" + token;
    }

    /** The change of the order is already saved, so a mail server that fails must not show up as an error there. */
    private void send(String recipient, String subject, String text) {
        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(text);
        try {
            mailServer.ifAvailable(server -> server.send(message));
            LOGGER.info("Email \"{}\" {}", subject, mailServer.getIfAvailable() == null ? "not sent, there is no mail server" : "sent");
        } catch (MailException e) {
            LOGGER.error("Could not send the email \"{}\"", subject, e);
        }
    }

    private static String confirmation(Receipt receipt, String link) {
        var items = receipt.items().stream()
                .map(item -> item.quantity() + " × " + item.name() + " · " + item.option() + ": " + money(item.priceCents() * item.quantity()))
                .collect(Collectors.joining("\n"));
        return """
                Hello %s,

                thank you for your order #%d.

                %s

                Total: %s
                Payment: %s
                Pickup: %s

                Follow your order or cancel it before the pickup:
                %s

                Everyone with this link can see and cancel the order, so keep it to yourself.
                """.formatted(receipt.contact().name(), receipt.id(), items, money(receipt.totalCents()),
                receipt.payment().label(), receipt.pickup(), link);
    }
}

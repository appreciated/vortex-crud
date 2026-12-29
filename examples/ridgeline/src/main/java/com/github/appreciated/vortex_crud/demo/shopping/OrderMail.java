package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Receipt;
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

    /** The order is already placed, so a mail server that fails must not turn the checkout into an error. */
    void confirm(Receipt receipt, String token) {
        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(receipt.contact().email());
        message.setSubject("Your Ridgeline order #" + receipt.id());
        message.setText(text(receipt, publicUrl + "/order?token=" + token));
        try {
            mailServer.ifAvailable(server -> server.send(message));
            LOGGER.info("Confirmation of order {} {}", receipt.id(), mailServer.getIfAvailable() == null ? "not sent, there is no mail server" : "sent");
        } catch (MailException e) {
            LOGGER.error("Could not send the confirmation of order {}", receipt.id(), e);
        }
    }

    private static String text(Receipt receipt, String link) {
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

package com.github.appreciated.vortex_forge.demo.shopping;

import com.vaadin.flow.i18n.I18NProvider;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.Payment;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.Receipt;
import com.github.appreciated.vortex_forge.demo.shopping.jooq.tables.records.PurchaseRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.github.appreciated.vortex_forge.demo.shopping.ShopUi.money;

@Component
class OrderMail {
    private static final Logger LOGGER = LoggerFactory.getLogger(OrderMail.class);

    private final ObjectProvider<JavaMailSender> mailServer;
    private final ObjectProvider<I18NProvider> translations;
    private final String publicUrl;
    private final String sender;

    OrderMail(ObjectProvider<JavaMailSender> mailServer, ObjectProvider<I18NProvider> translations,
              @Value("${ridgeline.public-url}") String publicUrl, @Value("${ridgeline.mail-sender}") String sender) {
        this.mailServer = mailServer;
        this.translations = translations;
        this.publicUrl = publicUrl;
        this.sender = sender;
    }

    void confirm(PurchaseRecord order, Receipt receipt) {
        String items = receipt.items().stream()
                .map(item -> item.quantity() + " × " + item.name() + " · " + item.option() + ": " + money(item.priceCents() * item.quantity()))
                .collect(Collectors.joining("\n"));
        send(order, "confirmation", items, text(order, receipt.payment().key()));
    }

    void readyForPickup(PurchaseRecord order) {
        send(order, "ready", text(order, unpaid(order) ? "mail.to-pay" : "mail.paid"));
    }

    void cancelled(PurchaseRecord order) {
        send(order, "cancelled", text(order, unpaid(order) ? "mail.nothing-to-pay" : "mail.nothing-to-refund"));
    }

    private static boolean unpaid(PurchaseRecord order) {
        return Payment.valueOf(order.getPayment()) == Payment.AT_PICKUP;
    }

    /** In the language the shopper ordered in, because staff can use another one. */
    private String text(PurchaseRecord order, String key, Object... parameters) {
        return translations.getObject().getTranslation(key, Locale.of(order.getLanguage()), parameters);
    }

    private void send(PurchaseRecord order, String mail, Object... details) {
        String number = String.valueOf(order.getId());
        var parameters = Stream.concat(Stream.of(order.getCustomerName(), number, money(order.getTotalCents()), order.getPickup(), link(order.getToken())),
                Stream.of(details)).toArray();
        send(order.getCustomerEmail(), text(order, "mail." + mail + ".subject", number), text(order, "mail." + mail + ".text", parameters));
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
}

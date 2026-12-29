package com.github.appreciated.vortex_crud.demo.resourceplanner;

import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Sends the mails to the Mailpit server that the Gradle task mailpit starts. */
@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(properties = {
        "spring.mail.host=${MAILPIT_HOST:127.0.0.1}",
        "spring.mail.port=${MAILPIT_SMTP_PORT:54325}",
        "mailpit.api=http://${MAILPIT_HOST:127.0.0.1}:${MAILPIT_HTTP_PORT:54326}/api/v1/"
})
class AppointmentMailTest {
    @Autowired AppointmentBusinessService bookings;
    @Value("${mailpit.api}") String mailpit;

    @Test
    void guestsGetAConfirmationAndCancelWithItsLink() {
        String guest = UUID.randomUUID() + "@example.org";
        var date = LocalDate.now().plusDays(30);
        var person = bookings.specialists(1).getFirst();
        var slot = bookings.availableSlots(1, person.getId(), date).getFirst();
        bookings.bookGuest(1, person.getId(), slot, "Robin Hill", guest);

        assertEquals(List.of("Appointment Confirmed - " + date + " at " + slot.start().toLocalTime()), subjects(guest));
        String confirmation = newestText(guest);
        assertTrue(confirmation.contains("Dear Robin Hill"), confirmation);
        assertTrue(confirmation.contains("with " + person.getName()), confirmation);
        assertFalse(confirmation.contains("{{"), confirmation);

        String token = confirmation.replaceAll("(?s).*/cancel\\?token=(\\S+).*", "$1");
        assertTrue(bookings.cancel(token), confirmation);
        assertEquals("Appointment Cancelled - " + date + " at " + slot.start().toLocalTime(), subjects(guest).getFirst());
        assertFalse(newestText(guest).contains("{{"));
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

package com.github.appreciated.vortex_forge.demo.resourceplanner;

import org.jooq.DSLContext;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.jayway.jsonpath.JsonPath;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.Staff.HARBOR;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.PERSON;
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
    @Autowired DSLContext dsl;
    @Value("${mailpit.api}") String mailpit;

    @Test
    void guestsMoveAndCancelWithTheirLinkAndTheSpecialistIsTold() {
        Staff.clearCalendars(dsl);
        String guest = UUID.randomUUID() + "@example.org";
        var date = LocalDate.now().plusDays(30);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        String staff = UUID.randomUUID() + "@example.org";
        dsl.update(PERSON).set(PERSON.EMAIL, staff).where(PERSON.ID.eq(person.getId())).execute();
        var slot = bookings.availableSlots(HARBOR, 1, person.getId(), date).getFirst();
        bookings.bookGuest(HARBOR, 1, person.getId(), slot, "Robin <i>Hill</i>", guest);

        assertEquals(List.of("Appointment Confirmed - " + date + " at " + slot.start().toLocalTime()), subjects(guest));
        String confirmation = newestText(guest);
        assertTrue(confirmation.contains("Dear Robin <i>Hill</i>"), confirmation);
        assertTrue(confirmation.contains("with " + person.getName()), confirmation);
        assertFalse(confirmation.contains("{{"), confirmation);

        assertTrue(newestHtml(guest).startsWith("<p>Dear "), newestHtml(guest));
        assertTrue(newestHtml(guest).contains("<br>- Type: Initial Consultation"), newestHtml(guest));

        String token = URI.create(Jsoup.parse(newestHtml(guest)).selectFirst("a").attr("href")).getQuery().replace("token=", "");
        String when = date + " at " + slot.start().toLocalTime();
        assertEquals("New booking: Initial Consultation on " + when, subjects(staff).getFirst());
        assertTrue(newestText(staff).contains("Robin <i>Hill</i> (" + guest + ")"), newestText(staff));

        var later = bookings.otherSlots(bookings.changeable(token).orElseThrow(), date.plusDays(1)).getLast();
        bookings.reschedule(token, later);
        String newTime = date.plusDays(1) + " at " + later.start().toLocalTime();
        assertEquals("Appointment Confirmed - " + newTime, subjects(guest).getFirst());
        assertEquals("Appointment moved: Initial Consultation on " + newTime, subjects(staff).getFirst());
        assertTrue(newestText(staff).contains("Previous time: " + when), newestText(staff));

        assertTrue(bookings.cancel(token), confirmation);
        assertEquals("Appointment Cancelled - " + newTime, subjects(guest).getFirst());
        assertEquals("Appointment cancelled: Initial Consultation on " + newTime, subjects(staff).getFirst());
        assertEquals(3, subjects(staff).size());
        assertFalse(newestText(staff).contains("{{"));
        assertFalse(newestText(guest).contains("{{"));
    }

    private List<String> subjects(String recipient) {
        return JsonPath.read(get("search?query=to:" + recipient), "$.messages[*].Subject");
    }

    private String newestText(String recipient) {
        return Jsoup.parse(newestHtml(recipient)).text();
    }

    private String newestHtml(String recipient) {
        String id = JsonPath.read(get("search?query=to:" + recipient), "$.messages[0].ID");
        return JsonPath.read(get("message/" + id), "$.HTML");
    }

    private String get(String path) {
        return RestClient.create().get().uri(mailpit + path).retrieve().body(String.class);
    }
}

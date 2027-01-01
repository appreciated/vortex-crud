package com.github.appreciated.vortex_forge.demo.resourceplanner;

import org.jooq.DSLContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.ABSENCE;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.SETTINGS;

/** Companies and users of the sample data. */
public final class Staff {
    public static final int HARBOR = 1;
    public static final int LINDENHOF = 2;

    private Staff() {
    }

    public static void signIn(String username) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
    }

    public static void signInAtHarbor() {
        signIn("max@mustermann.de");
    }

    /** The sample data depends on the day, so tests that book appointments start without any from today on, and every company is always open. */
    public static void clearCalendars(DSLContext dsl) {
        dsl.update(SETTINGS).set(SETTINGS.OPENING_DAYS, EnumSet.allOf(DayOfWeek.class))
                .setNull(SETTINGS.OPENS_AT).setNull(SETTINGS.CLOSES_AT).execute();
        dsl.deleteFrom(ABSENCE).execute();
        dsl.deleteFrom(APPOINTMENT).where(APPOINTMENT.START_TIME.ge(LocalDate.now().atStartOfDay())).execute();
    }
}

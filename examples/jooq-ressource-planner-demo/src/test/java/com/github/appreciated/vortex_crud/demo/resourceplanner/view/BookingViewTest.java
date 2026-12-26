package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.ResourcePlannerConfig;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Stream;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:file:guest_test?mode=memory&cache=shared")
class BookingViewTest {
    @Autowired VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config;
    @Autowired ResourcePlannerConfig planner;
    @Autowired ReflectionService<TableField<?, ?>> fields;

    @Test
    void sameSlotCanOnlyBeBookedOnce() {
        var first = visitor("1");
        var second = visitor("1");
        for (var view : new BookingView[]{first, second}) {
            button(view, "09:00").click();
            find(view, TextField.class).setValue("Demo Guest");
            find(view, EmailField.class).setValue("guest@example.org");
            find(view, Checkbox.class).setValue(true);
            button(view, "Confirm appointment").click();
        }
        var appointments = config.configuration().routes().get("appointments").dataStoreInstance();
        var rows = appointments.getRecordsFromTable(0, Integer.MAX_VALUE).stream()
                .filter(row -> "guest@example.org".equals(fields.getString(row, APPOINTMENT.CUSTOMER_EMAIL))).toList();
        assertEquals(1, rows.size());
        var row = rows.getFirst();
        assertEquals(LocalDate.now().plusDays(1).atTime(10, 0), fields.getValue(row, APPOINTMENT.END_TIME));
        assertNotNull(fields.getValue(row, APPOINTMENT.ROOM_ID));
        assertTrue(children(second).anyMatch(c -> c instanceof Span s && s.getText().contains("no longer available")));
    }

    @Test
    void unknownServiceDoesNotOfferSlots() {
        assertFalse(children(visitor("9999")).anyMatch(Button.class::isInstance));
    }

    private BookingView visitor(String service) {
        var view = new BookingView(config, planner, fields);
        var event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location("booking", QueryParameters.simple(Map.of("service", service))));
        view.beforeEnter(event);
        return view;
    }

    private static Button button(Component view, String text) {
        return children(view).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }

    private static <T> T find(Component view, Class<T> type) {
        return children(view).filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    private static Stream<Component> children(Component view) {
        return Stream.concat(Stream.of(view), view.getChildren().flatMap(BookingViewTest::children));
    }
}

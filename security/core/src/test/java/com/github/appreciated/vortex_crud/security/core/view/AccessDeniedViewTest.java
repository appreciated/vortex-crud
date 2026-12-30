package com.github.appreciated.vortex_crud.security.core.view;

import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContextProvider;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.di.Instantiator;
import com.vaadin.flow.i18n.I18NProvider;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccessDeniedViewTest {

    private UI ui;

    @BeforeEach
    void setUp() {
        VaadinService service = mock(VaadinService.class);
        Instantiator instantiator = mock(Instantiator.class);
        I18NProvider i18n = new I18NProvider() {
            @Override public List<Locale> getProvidedLocales() { return List.of(Locale.ENGLISH); }
            @Override public String getTranslation(String key, Locale locale, Object... params) { return key; }
        };
        when(service.getInstantiator()).thenReturn(instantiator);
        when(instantiator.getI18NProvider()).thenReturn(i18n);

        VaadinSession session = mock(VaadinSession.class);
        when(session.hasLock()).thenReturn(true);
        when(session.getService()).thenReturn(service);
        when(session.getLocale()).thenReturn(Locale.ENGLISH);

        ui = new UI();
        ui.getInternals().setSession(session);
        ui.setLocale(Locale.ENGLISH);

        VaadinService.setCurrent(service);
        VaadinSession.setCurrent(session);
        UI.setCurrent(ui);
    }

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
        VaadinSession.setCurrent(null);
        VaadinService.setCurrent(null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void constructsWithDefaultAndProvidedContextAndHandlesQueryParameters() {
        AccessDeniedView defaultView = new AccessDeniedView();
        assertEquals("access-denied.title", defaultView.getPageTitle());

        VortexCrudContextProvider provider = mock(VortexCrudContextProvider.class);
        VortexCrudContext<Object, Object, Object> context = mock(VortexCrudContext.class);
        when(provider.getContext()).thenReturn(context);
        when(context.iconSet()).thenReturn(VortexCrudIconSet.vaadinDefaults());

        AccessDeniedView view = new AccessDeniedView(provider);
        ui.add(view);

        assertEquals("access-denied.contact", detailsParagraph(view).getText());

        view.beforeEnter(eventWithParams(Map.of("message", List.of("Custom reason"))));
        assertEquals("Custom reason", detailsParagraph(view).getText());

        view.beforeEnter(eventWithParams(Map.of("reason", List.of("insufficient_roles"))));
        assertEquals("access-denied.insufficient-roles", detailsParagraph(view).getText());

        view.beforeEnter(eventWithParams(Map.of("reason", List.of("readonly"))));
        assertEquals("access-denied.read-only", detailsParagraph(view).getText());

        view.beforeEnter(eventWithParams(Map.of("reason", List.of("other"))));
        assertEquals("access-denied.read-only", detailsParagraph(view).getText());

        // Exercise back button click handler
        List<Button> buttons = findButtons(view);
        assertEquals(2, buttons.size());
        assertDoesNotThrow(() -> buttons.get(0).click());
    }

    private BeforeEnterEvent eventWithParams(Map<String, List<String>> params) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location("access-denied", new QueryParameters(params)));
        return event;
    }

    private Paragraph detailsParagraph(AccessDeniedView view) {
        VerticalLayout content = (VerticalLayout) view.getComponentAt(0);
        return content.getChildren()
                .filter(Paragraph.class::isInstance)
                .map(Paragraph.class::cast)
                .toList()
                .get(1);
    }

    private List<Button> findButtons(Component root) {
        return root.getChildren()
                .flatMap(c -> c instanceof Button b ? java.util.stream.Stream.of(b) : findButtons(c).stream())
                .toList();
    }
}

package com.github.appreciated.vortex_forge.core.testsupport;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.di.Instantiator;
import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.i18n.I18NProvider;
import com.vaadin.flow.server.Command;
import com.vaadin.flow.server.StreamResourceRegistry;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinSession;

import java.util.List;
import java.util.Locale;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Installs a lightweight Vaadin {@link UI} and {@link VaadinService} for unit tests so
 * {@code getTranslation(...)}, {@code Notification.show(...)}, and {@code ui.access(...)} work
 * without a servlet container.
 */
public final class VaadinTestEnv implements AutoCloseable {

    private final UI ui;

    private VaadinTestEnv(UI ui) {
        this.ui = ui;
    }

    public static VaadinTestEnv install() {
        VaadinService service = mock(VaadinService.class);
        Instantiator instantiator = mock(Instantiator.class);
        I18NProvider i18n = new I18NProvider() {
            @Override
            public List<Locale> getProvidedLocales() {
                return List.of(Locale.ENGLISH);
            }

            @Override
            public String getTranslation(String key, Locale locale, Object... params) {
                if (params != null && params.length > 0) {
                    return key + ":" + params[0];
                }
                return key;
            }
        };
        DeploymentConfiguration deploymentConfig = mock(DeploymentConfiguration.class);
        when(service.getInstantiator()).thenReturn(instantiator);
        when(service.getDeploymentConfiguration()).thenReturn(deploymentConfig);
        when(instantiator.getI18NProvider()).thenReturn(i18n);

        VaadinSession session = mock(VaadinSession.class);
        when(session.hasLock()).thenReturn(true);
        when(session.getService()).thenReturn(service);
        when(session.getConfiguration()).thenReturn(deploymentConfig);
        when(session.getResourceRegistry()).thenReturn(new StreamResourceRegistry(session));
        when(session.getLocale()).thenReturn(Locale.ENGLISH);
        doAnswer(inv -> {
            ((Command) inv.getArgument(0)).execute();
            return null;
        }).when(session).access(any(Command.class));

        UI ui = new UI();
        ui.getInternals().setSession(session);
        ui.setLocale(Locale.ENGLISH);

        VaadinService.setCurrent(service);
        VaadinSession.setCurrent(session);
        UI.setCurrent(ui);
        return new VaadinTestEnv(ui);
    }

    public UI ui() {
        return ui;
    }

    @Override
    public void close() {
        UI.setCurrent(null);
        VaadinSession.setCurrent(null);
        VaadinService.setCurrent(null);
    }
}

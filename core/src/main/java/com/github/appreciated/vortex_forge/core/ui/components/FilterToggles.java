package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.config.model.FilterToggle;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.server.VaadinSession;
import org.springframework.lang.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The buttons of {@link FilterToggle}s, styled like the options of the filter bar in lists. */
@CssImport("./vortex-filter-bar.css")
public class FilterToggles<FieldType> extends Div {
    private final List<FilterToggle<FieldType>> toggles;
    private final Set<String> active;

    /** @param path the page whose choice the session keeps, because saving a record opens the page anew */
    public FilterToggles(@Nullable List<FilterToggle<FieldType>> toggles, String path, Runnable onChange) {
        this.toggles = toggles == null ? List.of() : toggles.stream().filter(FilterToggle::isAvailable).toList();
        this.active = remembered(path);
        addClassName("vortex-filter-options");
        setVisible(!this.toggles.isEmpty());
        for (FilterToggle<FieldType> toggle : this.toggles) {
            Button button = new Button(getTranslation(toggle.label()));
            button.addThemeVariants(ButtonVariant.LUMO_SMALL);
            showState(button, toggle);
            button.addClickListener(event -> {
                if (!active.remove(toggle.label())) {
                    active.add(toggle.label());
                }
                showState(button, toggle);
                onChange.run();
            });
            add(button);
        }
    }

    public List<RouteFilter<FieldType>> activeFilters() {
        return toggles.stream().filter(toggle -> active.contains(toggle.label())).map(FilterToggle::filter).toList();
    }

    private void showState(Button button, FilterToggle<FieldType> toggle) {
        button.getElement().setAttribute("aria-pressed", String.valueOf(active.contains(toggle.label())));
    }

    @SuppressWarnings("unchecked")
    private static Set<String> remembered(String path) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return new HashSet<>();
        }
        String key = "vortex.filter-toggles." + path;
        var active = (Set<String>) session.getAttribute(key);
        if (active == null) {
            active = new HashSet<>();
            session.setAttribute(key, active);
        }
        return active;
    }
}

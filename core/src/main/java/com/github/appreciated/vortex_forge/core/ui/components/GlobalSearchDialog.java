package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.config.model.SearchResult;
import com.github.appreciated.vortex_forge.core.config.model.SearchRoute;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.List;
import java.util.Locale;

/** The global search: an input above its results, which the arrow keys and Enter choose from. */
@CssImport("./vortex-global-search.css")
public class GlobalSearchDialog<ModelClass, FieldType, RepositoryType> extends Dialog {
    private static final int TYPING_PAUSE_MILLIS = 250;

    /** Moves the selection in the browser, so that it follows the keys without waiting for the server. */
    private static final String KEYBOARD = """
            const field = this, results = $0, input = field.inputElement;
            input.setAttribute('role', 'combobox');
            input.setAttribute('aria-controls', results.id);
            input.setAttribute('aria-expanded', 'true');
            const items = () => [...results.querySelectorAll('.vortex-search-result')];
            const select = item => {
                items().forEach(other => other.setAttribute('aria-selected', String(other === item)));
                if (item) {
                    input.setAttribute('aria-activedescendant', item.id);
                    item.scrollIntoView({block: 'nearest'});
                } else {
                    input.removeAttribute('aria-activedescendant');
                }
            };
            new MutationObserver(() => select(items()[0])).observe(results, {childList: true});
            results.addEventListener('mousemove', event => {
                const item = event.target.closest('.vortex-search-result');
                if (item && item.getAttribute('aria-selected') !== 'true') select(item);
            });
            field.addEventListener('keydown', event => {
                const all = items(), index = all.findIndex(item => item.getAttribute('aria-selected') === 'true');
                if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
                    event.preventDefault();
                    if (all.length) select(all[(index + (event.key === 'ArrowDown' ? 1 : -1) + all.length) % all.length]);
                } else if (event.key === 'Enter' && index >= 0 && results.dataset.query === input.value) {
                    // Results of an earlier text are not what the user means
                    event.preventDefault();
                    all[index].click();
                }
            });
            """;

    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final SearchRoute<ModelClass, FieldType, RepositoryType> searchRoute;
    private final Div results = new Div();

    public GlobalSearchDialog(VortexContext<ModelClass, FieldType, RepositoryType> context,
                              SearchRoute<ModelClass, FieldType, RepositoryType> searchRoute) {
        this.context = context;
        this.searchRoute = searchRoute;
        String caption = getTranslation("search.caption");
        addClassName("vortex-global-search-dialog");
        getElement().setAttribute("aria-label", caption);
        setWidth("min(42rem, calc(100vw - 2rem))");
        setTop("12vh");

        TextField input = new TextField();
        input.addClassName("vortex-global-search-input");
        input.setPlaceholder(caption);
        input.setAriaLabel(caption);
        input.setPrefixComponent(icon(context.iconSet().create(VortexIcon.SEARCH)));
        input.setClearButtonVisible(true);
        input.setWidthFull();
        input.setAutofocus(true);
        input.setValueChangeMode(ValueChangeMode.LAZY);
        input.setValueChangeTimeout(TYPING_PAUSE_MILLIS);
        input.addValueChangeListener(event -> show(event.getValue()));

        results.addClassName("vortex-global-search-results");
        results.setId("vortex-global-search-results");
        results.getElement().setAttribute("role", "listbox");
        results.getElement().setAttribute("aria-label", caption);
        add(input, results);
        input.getElement().executeJs(KEYBOARD, results.getElement());
    }

    private void show(String text) {
        results.removeAll();
        results.getElement().setAttribute("data-query", text);
        if (text.isBlank()) {
            return;
        }
        if (context.globalSearchService().isTooShort(text, searchRoute)) {
            results.add(message(getTranslation("search.too-short", searchRoute.minSearchLength())));
            return;
        }
        List<SearchResult> found = context.globalSearchService().search(text, searchRoute);
        if (found.isEmpty()) {
            results.add(message(getTranslation("search.no-results")));
        }
        String group = null;
        for (int i = 0; i < found.size(); i++) {
            SearchResult result = found.get(i);
            if (!result.routePath().equals(group)) {
                group = result.routePath();
                Div heading = new Div(getTranslation(result.routeTitle()));
                heading.addClassName("vortex-search-group");
                heading.getElement().setAttribute("role", "presentation");
                results.add(heading);
            }
            Div item = item(result, text.strip());
            item.setId("vortex-search-result-" + i);
            results.add(item);
        }
    }

    private Div item(SearchResult result, String text) {
        Div title = new Div();
        title.addClassName("vortex-search-result-title");
        int match = result.title().toLowerCase(Locale.ROOT).indexOf(text.toLowerCase(Locale.ROOT));
        int end = match + text.length();
        if (match < 0 || end > result.title().length()) {
            title.setText(result.title());
        } else {
            Span found = new Span(result.title().substring(match, end));
            found.addClassName("vortex-search-match");
            title.add(new Span(result.title().substring(0, match)), found, new Span(result.title().substring(end)));
        }
        Div texts = new Div(title);
        texts.addClassName("vortex-search-result-texts");
        if (!result.description().isBlank()) {
            Div description = new Div(result.description());
            description.addClassName("vortex-search-result-description");
            texts.add(description);
        }
        var route = context.configService().configuration().routes().get(result.routePath());
        Div item = new Div(icon(route != null && route.iconFactory() != null
                ? route.iconFactory().get() : context.iconSet().create(VortexIcon.SEARCH)), texts);
        item.addClassName("vortex-search-result");
        item.getElement().setAttribute("role", "option");
        item.addClickListener(event -> open(result));
        return item;
    }

    private void open(SearchResult result) {
        UI ui = UI.getCurrent();
        close();
        ui.navigate(context.configService().configuration().prefixedPath(result.routePath() + "/" + result.id()));
    }

    private static Component icon(Component icon) {
        icon.getElement().setAttribute("aria-hidden", "true");
        return icon;
    }

    private static Div message(String text) {
        Div message = new Div(text);
        message.addClassName("vortex-global-search-message");
        message.getElement().setAttribute("role", "status");
        return message;
    }
}

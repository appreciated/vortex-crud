package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIconSet;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;

public class SearchField extends TextField {
    public SearchField(HasValue.ValueChangeListener<AbstractField.ComponentValueChangeEvent<TextField, String>> listener) {
        this(listener, VortexIconSet.vaadinDefaults());
    }

    public SearchField(HasValue.ValueChangeListener<AbstractField.ComponentValueChangeEvent<TextField, String>> listener,
                       VortexIconSet iconSet) {
        setValueChangeMode(ValueChangeMode.LAZY);
        var searchIcon = (iconSet != null ? iconSet : VortexIconSet.vaadinDefaults()).create(VortexIcon.SEARCH);
        searchIcon.getElement().setAttribute("aria-hidden", "true");
        setPrefixComponent(searchIcon);
        setClearButtonVisible(true);
        setWidthFull();
        setMaxWidth("500px");
        String caption = getTranslation("search.caption");
        setPlaceholder(caption);
        setAriaLabel(caption);
        addValueChangeListener(listener);
    }
}

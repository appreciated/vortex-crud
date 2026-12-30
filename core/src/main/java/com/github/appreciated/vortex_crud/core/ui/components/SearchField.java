package com.github.appreciated.vortex_crud.core.ui.components;

import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;

public class SearchField extends TextField {
    public SearchField(HasValue.ValueChangeListener<AbstractField.ComponentValueChangeEvent<TextField, String>> listener) {
        this(listener, VortexCrudIconSet.vaadinDefaults());
    }

    public SearchField(HasValue.ValueChangeListener<AbstractField.ComponentValueChangeEvent<TextField, String>> listener,
                       VortexCrudIconSet iconSet) {
        setValueChangeMode(ValueChangeMode.LAZY);
        setPrefixComponent((iconSet != null ? iconSet : VortexCrudIconSet.vaadinDefaults()).create(VortexCrudIcon.SEARCH));
        setWidthFull();
        setMaxWidth("500px");
        setPlaceholder(getTranslation("search.caption"));
        addValueChangeListener(listener);
    }
}

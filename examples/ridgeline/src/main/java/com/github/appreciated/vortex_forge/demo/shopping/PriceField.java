package com.github.appreciated.vortex_forge.demo.shopping;

import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.BigDecimalField;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Edits a price in dollars that is stored in cents. */
final class PriceField extends CustomField<Integer> {
    private final BigDecimalField dollars = new BigDecimalField();

    PriceField() {
        // As ShopUi.money shows it
        dollars.setLocale(Locale.US);
        dollars.setPrefixComponent(new Span("$"));
        dollars.setWidthFull();
        setWidthFull();
        add(dollars);
    }

    @Override
    protected Integer generateModelValue() {
        return dollars.getValue() == null ? null : dollars.getValue().movePointRight(2).setScale(0, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(Integer.MAX_VALUE)).max(BigDecimal.valueOf(-1)).intValue();
    }

    @Override
    protected void setPresentationValue(Integer cents) {
        dollars.setValue(cents == null ? null : BigDecimal.valueOf(cents, 2));
    }
}

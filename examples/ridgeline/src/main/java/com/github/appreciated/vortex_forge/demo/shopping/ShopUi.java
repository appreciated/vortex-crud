package com.github.appreciated.vortex_forge.demo.shopping;

import com.vaadin.flow.i18n.I18NProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;

import java.text.NumberFormat;
import java.util.Locale;

final class ShopUi {
    private ShopUi() {}

    @Tag("strong")
    static class Strong extends Component {
        Strong(String text) {
            getElement().setText(text);
        }
    }

    static String text(String key, Object... parameters) {
        return I18NProvider.translate(key, parameters);
    }

    static String money(int cents) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(java.math.BigDecimal.valueOf(cents, 2));
    }

    /** Categories and sort orders have fixed names in addresses and in the database. */
    static String choice(String kind, String name) {
        return text("shop." + kind + "." + name.toLowerCase(Locale.ROOT).replace(' ', '-'));
    }

    static String productUrl(int productId) { return "product?id=" + productId; }

    static Div photo(int photoNumber) {
        var photo = box("gear");
        int cell = photoNumber - 1;
        photo.getStyle().set("background-position", (cell % 3 * 50) + "% " + (cell / 3 * 50) + "%");
        return photo;
    }

    static Anchor link(String href, String title, String style) {
        var anchor = new Anchor(href, title);
        anchor.addClassName(style);
        return anchor;
    }

    static Div box(String css, Component... children) {
        var box = new Div(children);
        box.addClassNames(css.split(" "));
        return box;
    }
}

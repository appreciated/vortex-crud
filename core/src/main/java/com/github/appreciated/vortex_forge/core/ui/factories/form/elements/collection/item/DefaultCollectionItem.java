package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.item;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

@CssImport("./vortex-forge-default-card-item-styles.css")
public class DefaultCollectionItem extends Card {

    private final VerticalLayout contentLayout;
    private final VerticalLayout actionsLayout;

    public DefaultCollectionItem() {
        setWidthFull();
        addClassNames("hoverable");
        getStyle().set("--vaadin-card-padding", "var(--vaadin-padding-xs, 4px) var(--vaadin-padding-s, 8px)");

        contentLayout = new VerticalLayout();
        contentLayout.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        contentLayout.setPadding(false);
        contentLayout.setSpacing(false);
        actionsLayout = new VerticalLayout();
        actionsLayout.setPadding(false);
        actionsLayout.setSpacing(false);
        actionsLayout.setAlignItems(FlexComponent.Alignment.CENTER);
        actionsLayout.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        actionsLayout.getElement().getStyle().set("flex", "0 0 24px");

        contentLayout.addClassName("content");
        actionsLayout.addClassName("actions");

        HorizontalLayout horizontalLayout = new HorizontalLayout(contentLayout, actionsLayout);
        horizontalLayout.setWidthFull();
        horizontalLayout.setAlignItems(FlexComponent.Alignment.CENTER);
        horizontalLayout.setPadding(false);
        horizontalLayout.expand(contentLayout);
        horizontalLayout.getStyle().setPaddingLeft("var(--vaadin-padding-xs, 4px)");
        add(horizontalLayout);
    }

    public void addContent(Component content) {
        contentLayout.add(content);
    }

    public void addActions(Component actions) {
        actionsLayout.add(actions);
    }

    public VerticalLayout getContent() {
        return contentLayout;
    }

}

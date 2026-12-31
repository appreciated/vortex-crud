package com.github.appreciated.vortex_forge.demo.devplatform.view;

import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.OrganizationRecord;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.RouterLink;

/** Overview page for an organization (project group) in Mergeyard. */
public class OrganizationDetailView extends VerticalLayout {

    public OrganizationDetailView(OrganizationRecord organization) {
        setPadding(true);
        setSpacing(true);
        setMaxWidth("900px");

        String heading = organization.getDisplayName() != null && !organization.getDisplayName().isBlank()
                ? organization.getDisplayName()
                : organization.getName();
        add(new H2(heading));

        if (organization.getDescription() != null && !organization.getDescription().isBlank()) {
            add(new Paragraph(organization.getDescription()));
        }

        if (organization.getWebsite() != null && !organization.getWebsite().isBlank()) {
            Anchor website = new Anchor(organization.getWebsite(), organization.getWebsite());
            website.setTarget("_blank");
            add(website);
        }

        String basePath = "organizations/" + organization.getId();
        HorizontalLayout links = new HorizontalLayout(
                new Anchor(basePath + "/repositories", getTranslation("route.repositories.title")),
                new Anchor(basePath + "/edit", getTranslation("route.settings.title")));
        links.setSpacing(true);
        add(links);
    }
}

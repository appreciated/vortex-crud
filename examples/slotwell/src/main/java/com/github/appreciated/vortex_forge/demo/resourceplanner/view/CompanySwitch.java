package com.github.appreciated.vortex_forge.demo.resourceplanner.view;

import com.github.appreciated.vortex_forge.core.security.VortexLogoutService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.router_layout.DefaultRouterLayoutFactory;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.CompanyRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.select.Select;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/** Adds the choice of the company above the menu, for everybody who works for more than one. */
@Component
@Primary
public class CompanySwitch<ModelClass, FieldType, RepositoryType> extends DefaultRouterLayoutFactory<ModelClass, FieldType, RepositoryType> {
    private final CurrentCompany company;

    public CompanySwitch(VortexContext<ModelClass, FieldType, RepositoryType> context, VortexLogoutService logoutService, CurrentCompany company) {
        super(context, logoutService);
        this.company = company;
    }

    @Override
    public AppLayout createAppLayout() {
        AppLayout layout = super.createAppLayout();
        var companies = company.ofUser();
        if (companies.size() > 1) {
            var choice = new Select<CompanyRecord>();
            choice.setLabel(choice.getTranslation("company.switch"));
            choice.setItemLabelGenerator(CompanyRecord::getName);
            choice.setItems(companies);
            companies.stream().filter(own -> own.getId().equals(company.id())).findFirst().ifPresent(choice::setValue);
            choice.addClassName("slotwell-company");
            choice.addValueChangeListener(event -> {
                if (!event.isFromClient() || event.getValue() == null) {
                    return;
                }
                company.switchTo(event.getValue().getId());
                // No page may keep showing records of the other company
                choice.getUI().ifPresent(ui -> ui.getPage().setLocation("/"));
            });
            choice.getElement().setAttribute("slot", "drawer");
            layout.getElement().insertChild(0, choice.getElement());
        }
        return layout;
    }
}

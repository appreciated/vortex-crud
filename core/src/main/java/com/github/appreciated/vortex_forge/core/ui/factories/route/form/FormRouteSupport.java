package com.github.appreciated.vortex_forge.core.ui.factories.route.form;

import com.github.appreciated.vortex_forge.core.ui.components.UnsavedChanges;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveObserver;

/**
 * Shared UX plumbing for full-page form routes: delete confirmation, unsaved-changes indicator,
 * and navigation guard when leaving a form with unsaved client edits.
 */
public final class FormRouteSupport {

    private FormRouteSupport() {
    }

    /** One column on narrow screens and in docks, otherwise two. */
    public static void useResponsiveColumns(FormLayout form) {
        form.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1, FormLayout.ResponsiveStep.LabelsPosition.TOP),
                new FormLayout.ResponsiveStep("500px", 2, FormLayout.ResponsiveStep.LabelsPosition.TOP));
    }

    public static Div createHelpBanner(String translatedText) {
        Icon icon = VaadinIcon.INFO_CIRCLE_O.create();
        icon.addClassName("vortex-form-help-banner-icon");
        icon.getElement().setAttribute("aria-hidden", "true");
        Div banner = new Div(icon, new Span(translatedText));
        banner.addClassName("vortex-form-help-banner");
        return banner;
    }

    static void confirmDelete(Component owner, boolean toTrash, Runnable onConfirm) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(owner.getTranslation("form.delete.confirm.title"));
        dialog.setText(owner.getTranslation(toTrash ? "form.delete.confirm.trash-message" : "form.delete.confirm.message"));
        dialog.setCancelable(true);
        dialog.setCancelText(owner.getTranslation("button.cancel.title"));
        dialog.setConfirmText(owner.getTranslation("button.delete.title"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(e -> onConfirm.run());
        dialog.open();
    }

    /** Asks before the user leaves with changes that aren't saved. */
    public static final class GuardedFormLayout extends VerticalLayout implements BeforeLeaveObserver {
        private final Span unsavedBadge = new Span();
        private final UnsavedChanges changes = new UnsavedChanges(this, unsavedBadge::setVisible);

        public GuardedFormLayout() {
            unsavedBadge.addClassName("vortex-unsaved-badge");
            unsavedBadge.setText(getTranslation("form.unsaved-changes"));
            unsavedBadge.setVisible(false);
        }

        public Span unsavedBadge() {
            return unsavedBadge;
        }

        public void trackChanges(Binder<?> binder, boolean enabled) {
            if (enabled) {
                changes.track(binder);
            }
        }

        public void markClean() {
            changes.markSaved();
        }

        void confirmLeave(Runnable onLeave) {
            changes.confirmLeave(onLeave);
        }

        @Override
        public void beforeLeave(BeforeLeaveEvent event) {
            changes.beforeLeave(event);
        }
    }
}

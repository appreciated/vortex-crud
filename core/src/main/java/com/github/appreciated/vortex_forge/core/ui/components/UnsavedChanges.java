package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.shared.Registration;

import java.util.function.Consumer;

/**
 * Knows whether a form has input that isn't saved, and asks before it gets lost. The browser asks itself when the page
 * is reloaded or closed.
 */
public final class UnsavedChanges {

    /** The server only hears of a text once its field loses the focus, so the browser watches the focused one. */
    private static final String WATCH_BROWSER = """
            const forms = window.vortexUnsavedForms ??= (() => {
                const all = new Set();
                window.addEventListener('beforeunload', event => {
                    if ([...all].some(form => form.isConnected && (form.vortexUnsaved || form.vortexTyping()))) {
                        event.preventDefault();
                    }
                });
                // Before the router reacts to the back button
                window.addEventListener('popstate', () => all.forEach(form => form.isConnected && form.vortexCommit()), true);
                return all;
            })();
            forms.forEach(form => form.isConnected || forms.delete(form));
            forms.add(this);
            if (!this.vortexTyping) {
                let input, before;
                this.addEventListener('focusin', event => {
                    input = event.composedPath()[0];
                    before = input.value;
                });
                this.vortexTyping = () => !!input && input.isConnected && input.matches(':focus') && input.value !== before;
                // Sends the text while the form still accepts input. Once a question covers the form, the server ignores it
                this.vortexCommit = () => {
                    const typing = this.vortexTyping();
                    if (typing) {
                        input.blur();
                        input.focus();
                    }
                    return typing;
                };
            }
            """;

    private final Component form;
    private final Consumer<Boolean> listener;
    private boolean unsaved;

    /** @param listener is told when there are unsaved changes, and when there are none any more */
    public UnsavedChanges(Component form, Consumer<Boolean> listener) {
        this.form = form;
        this.listener = listener;
    }

    public void track(Binder<?> binder) {
        binder.addValueChangeListener(event -> {
            if (event.isFromClient() && !isEditorNormalization(event.getOldValue(), event.getValue())) {
                setUnsaved(true);
            }
        });
        if (form.isAttached()) {
            form.getElement().executeJs(WATCH_BROWSER);
        }
        form.addAttachListener(event -> form.getElement().executeJs(WATCH_BROWSER));
    }

    /** Asks when the user navigates, for forms that are no part of the page, such as those in a dialog. */
    public void guardNavigation() {
        form.addAttachListener(event -> {
            Registration navigation = event.getUI().addBeforeLeaveListener(this::beforeLeave);
            form.addDetachListener(detached -> {
                detached.unregisterListener();
                navigation.remove();
            });
        });
    }

    public void markSaved() {
        setUnsaved(false);
    }

    private void setUnsaved(boolean value) {
        unsaved = value;
        form.getElement().setProperty("vortexUnsaved", value);
        listener.accept(value);
    }

    public void beforeLeave(BeforeLeaveEvent event) {
        if (unsaved) {
            BeforeLeaveEvent.ContinueNavigationAction navigation = event.postpone();
            // Without the cancellation the browser keeps waiting, and no link works any more
            ask(navigation::proceed, navigation::cancel);
        }
    }

    public void confirmLeave(Runnable onLeave) {
        if (unsaved) {
            ask(onLeave);
        } else {
            onLeave.run();
        }
    }

    /** Like {@link #confirmLeave}, but also notices a text that is still being typed, such as when Escape is pressed. */
    public void confirmClose(Runnable onClose) {
        if (unsaved) {
            ask(onClose);
            return;
        }
        form.getElement().executeJs("return !!this.vortexCommit && this.vortexCommit()").then(Boolean.class, typing -> {
            if (typing || unsaved) {
                ask(onClose);
            } else {
                onClose.run();
            }
        });
    }

    private void ask(Runnable onLeave) {
        ask(onLeave, () -> {});
    }

    private void ask(Runnable onLeave, Runnable onStay) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(form.getTranslation("form.unsaved.confirm.title"));
        dialog.setText(form.getTranslation("form.unsaved.confirm.message"));
        dialog.setCancelable(true);
        dialog.setCancelText(form.getTranslation("form.unsaved.confirm.stay"));
        dialog.setConfirmText(form.getTranslation("form.unsaved.confirm.leave"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addCancelListener(e -> onStay.run());
        dialog.addConfirmListener(e -> {
            setUnsaved(false);
            onLeave.run();
        });
        dialog.open();
    }

    /** Rich-text editors wrap plain text in <p> tags on client init and fire a synthetic change event. */
    private static boolean isEditorNormalization(Object oldValue, Object newValue) {
        return oldValue instanceof String oldText && newValue instanceof String newText
                && stripHtml(oldText).equals(stripHtml(newText));
    }

    private static String stripHtml(String s) {
        return s.replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }
}

package com.github.appreciated.vortex_forge.demo.devplatform.view;

import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.function.SerializableConsumer;

/** Asks an administrator whether a disabled user gets the old password and keys back. */
public class EnableUserDialog extends ConfirmDialog {

    public EnableUserDialog(String username, SerializableConsumer<Boolean> onEnable, Runnable onCancel) {
        setHeader(getTranslation("route.users.enable.title", username));
        setText(getTranslation("route.users.enable.text"));
        setConfirmText(getTranslation("route.users.enable.discard"));
        setRejectable(true);
        setRejectText(getTranslation("route.users.enable.keep"));
        setCancelable(true);
        setCancelText(getTranslation("button.cancel.title"));
        addConfirmListener(event -> onEnable.accept(true));
        addRejectListener(event -> onEnable.accept(false));
        addCancelListener(event -> onCancel.run());
    }
}

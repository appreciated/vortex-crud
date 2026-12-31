package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.function.SerializableRunnable;
import com.vaadin.flow.function.SerializableSupplier;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** A form with a replaceable sequence of steps. Reuse component instances to retain input values. */
@CssImport("./vortex-stepper.css")
public class StepperForm extends Div {
    public record Step(String id, String title, Component content, SerializableSupplier<Validation> validate)
            implements java.io.Serializable {
        public Step(String id, String title, Component content) {
            this(id, title, content, Validation::valid);
        }
    }

    /** Return a message and optionally name the step that contains the invalid input. */
    public record Validation(String stepId, String message) {
        public static Validation valid() { return new Validation(null, null); }
        public static Validation invalid(String message) { return invalid(null, message); }
        public static Validation invalid(String stepId, String message) {
            return new Validation(stepId, Objects.requireNonNull(message));
        }
    }

    private List<Step> steps = List.of();
    private final OrderedList progress = new OrderedList();
    private final Div body = new Div();
    private final Span feedback = new Span();
    private final Button back;
    private final Button next;
    private final String nextLabel;
    private final String finishLabel;
    private final SerializableSupplier<Validation> validateForm;
    private final SerializableRunnable finish;
    private int index;

    public StepperForm(List<Step> steps, String backLabel, String nextLabel, String finishLabel,
                       SerializableSupplier<Validation> validateForm, SerializableRunnable finish) {
        this.nextLabel = Objects.requireNonNull(nextLabel);
        this.finishLabel = Objects.requireNonNull(finishLabel);
        this.validateForm = Objects.requireNonNull(validateForm);
        this.finish = Objects.requireNonNull(finish);
        back = new Button(backLabel, event -> {
            if (index > 0) show(index - 1);
        });
        next = new Button(nextLabel, event -> advance());
        next.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addClassName("vortex-stepper");
        progress.addClassName("stepper-progress");
        body.addClassName("stepper-body");
        feedback.addClassName("stepper-feedback");
        feedback.getElement().setAttribute("role", "alert");
        var controls = new Div(back, next);
        controls.addClassName("stepper-controls");
        add(progress, body, feedback, controls);
        setSteps(steps);
    }

    /**
     * Replace the active path, keeping the current step by ID if possible.
     * If it was removed, return to its nearest surviving predecessor.
     */
    public final void setSteps(List<Step> path) {
        List<Step> updated = List.copyOf(path);
        if (updated.isEmpty()) throw new IllegalArgumentException("A form requires at least one step");
        var ids = new HashSet<String>();
        var components = new HashSet<Component>();
        for (Step step : updated) {
            if (step.id() == null || step.id().isBlank() || !ids.add(step.id())) {
                throw new IllegalArgumentException("Each step requires a unique ID");
            }
            if (!components.add(Objects.requireNonNull(step.content()))) {
                throw new IllegalArgumentException("A component can belong to only one step");
            }
            Objects.requireNonNull(step.validate());
        }
        int destination = 0;
        for (int i = Math.min(index, steps.size() - 1); i >= 0; i--) {
            int match = indexOf(updated, steps.get(i).id());
            if (match >= 0) {
                destination = match;
                break;
            }
        }
        body.removeAll();
        this.steps = updated;
        for (Step step : updated) body.add(step.content());
        show(destination);
    }

    public String currentStepId() { return steps.get(index).id(); }

    private static int indexOf(List<Step> path, String id) {
        for (int i = 0; i < path.size(); i++) {
            if (path.get(i).id().equals(id)) return i;
        }
        return -1;
    }

    private void advance() {
        String startingStep = currentStepId();
        if (!accept(steps.get(index).validate().get(), startingStep)) return;
        // A validator can update the path and redirect the user to a surviving step.
        if (!startingStep.equals(currentStepId())) return;
        if (index + 1 < steps.size()) {
            show(index + 1);
            return;
        }
        for (Step step : steps.subList(0, index)) {
            if (!accept(step.validate().get(), step.id())) return;
        }
        if (accept(validateForm.get(), startingStep)) finish.run();
    }

    private boolean accept(Validation result, String fallbackStep) {
        if (result.message() == null) return true;
        int target = indexOf(steps, result.stepId() == null ? fallbackStep : result.stepId());
        if (target >= 0) show(target);
        feedback.setText(result.message());
        return false;
    }

    private void show(int selected) {
        index = selected;
        feedback.setText("");
        progress.removeAll();
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            step.content().setVisible(i == index);
            var label = new ListItem(new Span(String.valueOf(i + 1)), new Span(step.title()));
            if (i == index) label.getElement().setAttribute("aria-current", "step");
            if (i < index) label.addClassName("complete");
            progress.add(label);
        }
        back.setVisible(index > 0);
        next.setText(index == steps.size() - 1 ? finishLabel : nextLabel);
    }
}

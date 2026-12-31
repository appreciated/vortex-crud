package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StepperFormTest {
    @Test
    void changingThePathPreservesValuesAndFinalValidationReturnsToTheRelevantStep() {
        var name = new TextField();
        var details = new TextField();
        var review = new TextField();
        var complete = new AtomicBoolean();
        var basic = new StepperForm.Step("basic", "Basic", name);
        var extra = new StepperForm.Step("extra", "Extra", details, () -> details.isEmpty()
                ? StepperForm.Validation.invalid("Enter details") : StepperForm.Validation.valid());
        var last = new StepperForm.Step("review", "Review", review);
        var form = new StepperForm(List.of(basic, last), "Back", "Next", "Finish",
                () -> name.isEmpty() ? StepperForm.Validation.invalid("basic", "Enter a name") : StepperForm.Validation.valid(),
                () -> complete.set(true));

        form.setSteps(List.of(basic, extra, last));
        click(form, "Next");
        click(form, "Next");
        assertEquals("extra", form.currentStepId());
        details.setValue("Retained");
        form.setSteps(List.of(basic, last));
        assertEquals("basic", form.currentStepId());
        form.setSteps(List.of(basic, extra, last));
        click(form, "Next");
        assertEquals("Retained", details.getValue());
        click(form, "Next");
        click(form, "Finish");
        assertEquals("basic", form.currentStepId());
        assertFalse(complete.get());
        name.setValue("Sam");
        click(form, "Next");
        click(form, "Next");
        click(form, "Finish");
        assertTrue(complete.get());
    }

    private static void click(Component component, String label) {
        walk(component).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> label.equals(button.getText())).findFirst().orElseThrow().click();
    }

    private static Stream<Component> walk(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(StepperFormTest::walk));
    }
}

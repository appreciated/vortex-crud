package com.github.appreciated.vortex_forge.core.ui.factories.form;

import com.github.appreciated.vortex_forge.core.config.model.fields.SliderField;
import com.github.appreciated.vortex_forge.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_forge.core.config.model.fields.DoubleField;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.data.binder.Binder;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DataBinderConverterTest {

    static class MapReflectionService implements ReflectionService<String> {
        private final Map<String, Object> values;

        MapReflectionService(Map<String, Object> values) {
            this.values = values;
        }

        @Override
        public <T> String getString(T entity, String fieldName) {
            Object v = values.get(fieldName);
            return v == null ? null : v.toString();
        }

        @Override
        public <T> Object getValue(T entity, String field) {
            return values.get(field);
        }

        @Override
        public <T> void setValue(T entity, String fieldName, Object value) {
            values.put(fieldName, value);
        }

        @Override
        public <T> Object getId(T entity) {
            return values.get("id");
        }

        @Override
        public <T> boolean addAll(T entity, String fieldName, Collection<?> elementsToAdd) {
            return false;
        }

        @Override
        public <T> boolean removeAll(T entity, String fieldName, Collection<?> elementsToRemove) {
            return false;
        }
    }

    @Test
    void passwordsAreHashedAndAnEmptyFieldKeepsTheCurrentOne() {
        Map<String, Object> store = new HashMap<>(Map.of("id", 1, "password", "old hash"));
        PasswordField input = new PasswordField();
        Binder<Object> binder = bindRequiredPassword(input, store);

        assertEquals("", input.getValue());
        assertTrue(binder.writeBeanIfValid(new Object()));
        assertEquals("old hash", store.get("password"));

        input.setValue("new");
        assertEquals("hash of new", store.get("password"));
        input.setValue("");
        assertEquals("old hash", store.get("password"));
    }

    @Test
    void newUsersNeedAPassword() {
        assertFalse(bindRequiredPassword(new PasswordField(), new HashMap<>()).validate().isOk());
    }

    private Binder<Object> bindRequiredPassword(PasswordField input, Map<String, Object> store) {
        Binder<Object> binder = new Binder<>(Object.class);
        new DataBinder<Object, String, Object>().bindNewPassword(input, "password",
                com.github.appreciated.vortex_forge.core.config.model.fields.PasswordField.<Object, String, Object>builder().required(true).build(),
                new Object(), binder, new MapReflectionService(store), password -> "hash of " + password);
        binder.setBean(new Object());
        return binder;
    }

    @Test
    void testCheckboxBindsToIntegerColumn() throws Exception {
        Map<String, Object> store = new HashMap<>();
        store.put("isActive", 1);

        DataBinder<Object, String, Object> dataBinder = new DataBinder<>();
        Checkbox checkbox = new Checkbox();
        Binder<Object> binder = new Binder<>(Object.class);

        dataBinder.bindComponent(
                checkbox,
                "isActive",
                CheckboxField.<Object, String, Object>builder().build(),
                new Object(),
                binder,
                new MapReflectionService(store),
                Integer.class
        );

        Object bean = new Object();
        binder.readBean(bean);
        assertEquals(Boolean.TRUE, checkbox.getValue());

        checkbox.setValue(false);
        binder.writeBean(bean);
        assertEquals(0, store.get("isActive"));

        checkbox.setValue(true);
        binder.writeBean(bean);
        assertEquals(1, store.get("isActive"));
    }

    @Test
    void testNumberFieldBindsToFloatColumn() throws Exception {
        Map<String, Object> store = new HashMap<>();
        store.put("hours", 3.5f);

        DataBinder<Object, String, Object> dataBinder = new DataBinder<>();
        NumberField numberField = new NumberField();
        Binder<Object> binder = new Binder<>(Object.class);

        dataBinder.bindComponent(
                numberField,
                "hours",
                DoubleField.<Object, String, Object>builder().build(),
                new Object(),
                binder,
                new MapReflectionService(store),
                Float.class
        );

        Object bean = new Object();
        binder.readBean(bean);
        assertEquals(3.5, numberField.getValue());

        numberField.setValue(7.25);
        binder.writeBean(bean);
        assertEquals(7.25f, store.get("hours"));
    }

    @Test
    void slidersCanEditIntegers() {
        Map<String, Object> values = new HashMap<>(Map.of("progress", 40));
        var slider = new SliderField.RangeSliderField(0, 100, 5, "%");
        Binder<Object> binder = new Binder<>(Object.class);
        new DataBinder<Object, String, Object>().bindComponent(slider, "progress", SliderField.<Object, String, Object>builder().build(),
                values, binder, new MapReflectionService(values), Integer.class);

        binder.setBean(values);
        assertEquals(40.0, slider.getValue());

        slider.setValue(65.0);
        assertEquals(65, values.get("progress"));
        slider.clear();
        assertNull(values.get("progress"));
    }
}

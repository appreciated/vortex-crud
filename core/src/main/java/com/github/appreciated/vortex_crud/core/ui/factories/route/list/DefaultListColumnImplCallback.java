package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.Selects;
import com.github.appreciated.vortex_crud.core.config.model.fields.BigDecimalField;
import com.github.appreciated.vortex_crud.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_crud.core.config.model.fields.CurrencyField;
import com.github.appreciated.vortex_crud.core.config.model.fields.DoubleField;
import com.github.appreciated.vortex_crud.core.config.model.fields.DurationField;
import com.github.appreciated.vortex_crud.core.config.model.fields.ImageField;
import com.github.appreciated.vortex_crud.core.config.model.fields.IntegerField;
import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.ui.components.ImageDisplayComponent;
import com.github.appreciated.vortex_crud.core.ui.components.SelectChip;
import com.vaadin.flow.component.Unit;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

public class DefaultListColumnImplCallback<ModelClass, FieldType, RepositoryType> implements VortexCrudListColumnCallback<ModelClass, FieldType, RepositoryType> {

    private final ReflectionService<FieldType> reflectionService;
    private final ReferenceFieldValueStrategy references;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService;

    public DefaultListColumnImplCallback(ReflectionService<FieldType> reflectionService, ReferenceFieldValueStrategy references,
                                         VortexCrudDataStoreUtilStrategy dataStoreUtil) {
        this(reflectionService, references, dataStoreUtil, null);
    }

    public DefaultListColumnImplCallback(ReflectionService<FieldType> reflectionService, ReferenceFieldValueStrategy references,
                                         VortexCrudDataStoreUtilStrategy dataStoreUtil,
                                         VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService) {
        this.references = references;
        this.dataStoreUtil = dataStoreUtil;
        this.reflectionService = reflectionService;
        this.configService = configService;
    }

    @Override
    public void addColumn(Grid<Object> grid, InternalFormElement<FieldType> field, Object table, Field<ModelClass, FieldType, RepositoryType> dataStoreField) {
        if (dataStoreField instanceof ImageField<?, ?, ?>) {
            ImageField<ModelClass, FieldType, RepositoryType> imageField = (ImageField<ModelClass, FieldType, RepositoryType>) dataStoreField;
            if (imageField.resourceProvider() == null) {
                throw new IllegalArgumentException("The image field '" + field.field() + "' does not provide a resourceProvider");
            }
            grid.addComponentColumn(entity -> {
                        String string = reflectionService.getString(entity, field.field());
                        ImageDisplayComponent image = new ImageDisplayComponent(imageField.resourceProvider());
                        image.setImageSource(string);
                        image.setWidth(30, Unit.PIXELS);
                        image.setHeight(30, Unit.PIXELS);
                        return image;
                    }).setHeader(grid.getTranslation(field.label()))
                    .setResizable(true)
                    .setAutoWidth(true);
        } else if (dataStoreField instanceof SelectField<?, ?, ?> selectField) {
            Selects selects = configService != null && configService.configuration() != null
                    ? configService.configuration().selects()
                    : null;
            grid.addComponentColumn(entity -> SelectChip.create(grid, reflectionService.getValue(entity, field.field()), selectField, selects))
                    .setHeader(grid.getTranslation(field.label()))
                    .setResizable(true)
                    .setAutoWidth(true);
        } else if (dataStoreField instanceof CheckboxField<?, ?, ?>) {
            grid.addComponentColumn(entity -> booleanChip(reflectionService.getValue(entity, field.field())))
                    .setHeader(grid.getTranslation(field.label()))
                    .setResizable(true)
                    .setAutoWidth(true);
        } else {
            var labels = new ReferenceLabels<>(reflectionService, references, dataStoreUtil);
            if (grid instanceof GenericEntityGrid<?, ?, ?> pagedGrid) {
                pagedGrid.addPageListener(page -> labels.load(page, field.field(), dataStoreField));
            }
            Grid.Column<Object> column = grid.addColumn(entity -> formatValue(labels.of(entity, field.field(), dataStoreField), dataStoreField))
                    .setHeader(grid.getTranslation(field.label()))
                    .setResizable(true)
                    .setAutoWidth(true);
            if (isQuantityField(dataStoreField)) {
                column.setTextAlign(ColumnTextAlign.END);
            }
        }
    }

    public static Object formatValue(Object value, Field<?, ?, ?> field) {
        if (value == null) {
            return "";
        }
        var ui = com.vaadin.flow.component.UI.getCurrent();
        Locale loc = ui != null && ui.getLocale() != null ? ui.getLocale() : Locale.getDefault();
        if (value instanceof LocalDate date) {
            return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(loc).format(date);
        }
        if (value instanceof LocalDateTime dt) {
            return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(loc).format(dt);
        }
        if (value instanceof LocalTime time) {
            return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(loc).format(time);
        }
        if (field instanceof DurationField<?, ?, ?> df) {
            String unit = df.unit() != null && !df.unit().isBlank() ? df.unit() : "min";
            return value + " " + unit;
        }
        if (field instanceof CurrencyField<?, ?, ?> cf) {
            String sym = cf.symbol() != null && !cf.symbol().isBlank() ? cf.symbol() : "€";
            return value + " " + sym;
        }
        return value;
    }

    private static com.vaadin.flow.component.html.Span booleanChip(Object raw) {
        boolean truthy = raw instanceof Boolean b ? b : (raw instanceof Number n && n.intValue() != 0);
        com.vaadin.flow.component.html.Span chip = new com.vaadin.flow.component.html.Span(truthy ? "\u2713" : "\u2014");
        chip.addClassName("vortex-chip");
        if (truthy) {
            chip.getElement().setAttribute("data-tone", "success");
        }
        return chip;
    }

    private boolean isQuantityField(Field<ModelClass, FieldType, RepositoryType> field) {
        return field instanceof IntegerField<?, ?, ?>
                || field instanceof DoubleField<?, ?, ?>
                || field instanceof BigDecimalField<?, ?, ?>
                || field instanceof DurationField<?, ?, ?>
                || field instanceof CurrencyField<?, ?, ?>;
    }
}

package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.config.model.fields.DateTimePickerField;
import com.github.appreciated.vortex_forge.core.ui.UserTime;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.fields.BigDecimalField;
import com.github.appreciated.vortex_forge.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_forge.core.config.model.fields.CurrencyField;
import com.github.appreciated.vortex_forge.core.config.model.fields.DoubleField;
import com.github.appreciated.vortex_forge.core.config.model.fields.DurationField;
import com.github.appreciated.vortex_forge.core.config.model.fields.ImageField;
import com.github.appreciated.vortex_forge.core.config.model.fields.IntegerField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SwitchField;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.file_provider.DataStoreResourceProvider;
import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.ui.components.ImageDisplayComponent;
import com.github.appreciated.vortex_forge.core.ui.components.SelectChip;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Unit;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.avatar.AvatarVariant;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.server.streams.DownloadHandler;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Objects;

public class DefaultListColumnImplCallback<ModelClass, FieldType, RepositoryType> implements VortexListColumnCallback<ModelClass, FieldType, RepositoryType> {

    private final ReflectionService<FieldType> reflectionService;
    private final ReferenceFieldValueStrategy references;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;

    public DefaultListColumnImplCallback(ReflectionService<FieldType> reflectionService, ReferenceFieldValueStrategy references,
                                         VortexDataStoreUtilStrategy dataStoreUtil) {
        this(reflectionService, references, dataStoreUtil, null);
    }

    public DefaultListColumnImplCallback(ReflectionService<FieldType> reflectionService, ReferenceFieldValueStrategy references,
                                         VortexDataStoreUtilStrategy dataStoreUtil,
                                         VortexConfigService<ModelClass, FieldType, RepositoryType> configService) {
        this.references = references;
        this.dataStoreUtil = dataStoreUtil;
        this.reflectionService = reflectionService;
        this.configService = configService;
    }

    @Override
    public void addColumn(Grid<Object> grid, InternalFormElement<FieldType> field, Object table, Field<ModelClass, FieldType, RepositoryType> dataStoreField) {
        boolean showAvatar = field.avatar() || field.avatarOnly() || field.avatarImageField() != null;
        if (showAvatar) {
            addAvatarColumn(grid, field, dataStoreField);
            return;
        }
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
        } else if (dataStoreField instanceof CheckboxField<?, ?, ?> || dataStoreField instanceof SwitchField<?, ?, ?>) {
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

    private void addAvatarColumn(Grid<Object> grid, InternalFormElement<FieldType> field,
                                 Field<ModelClass, FieldType, RepositoryType> dataStoreField) {
        if (dataStoreField instanceof ImageField<?, ?, ?> imageField) {
            if (imageField.resourceProvider() == null) {
                throw new IllegalArgumentException("The image field '" + field.field() + "' does not provide a resourceProvider");
            }
            grid.addComponentColumn(entity -> {
                        String src = reflectionService.getString(entity, field.field());
                        DownloadHandler handler = src != null && !src.isBlank()
                                ? imageField.resourceProvider().getResource(src)
                                : null;
                        return createAvatarCell("", null, handler, true);
                    }).setHeader(grid.getTranslation(field.label()))
                    .setResizable(true)
                    .setAutoWidth(true);
            return;
        }

        var labels = new ReferenceLabels<>(reflectionService, references, dataStoreUtil);
        if (grid instanceof GenericEntityGrid<?, ?, ?> pagedGrid) {
            pagedGrid.addPageListener(page -> labels.load(page, field.field(), dataStoreField));
        }
        VortexResourceProvider avatarProvider = resolveAvatarResourceProvider(grid, field);
        grid.addComponentColumn(entity -> {
                    Object resolved = labels.of(entity, field.field(), dataStoreField);
                    String name = resolved != null ? Objects.toString(formatValue(resolved, dataStoreField), "") : "";
                    DownloadHandler handler = null;
                    String directUrl = null;
                    if (field.avatarImageField() != null) {
                        Object rawImg = reflectionService.getValue(entity, field.avatarImageField());
                        if (rawImg instanceof byte[] bytes && bytes.length > 0) {
                            handler = DataStoreResourceProvider.fromBytes(bytes, name.isBlank() ? "avatar" : name, null);
                        } else if (rawImg != null) {
                            String imageSrc = rawImg.toString();
                            if (!imageSrc.isBlank()) {
                                if (avatarProvider != null) {
                                    handler = avatarProvider.getResource(imageSrc);
                                } else {
                                    directUrl = imageSrc;
                                }
                            }
                        }
                    }
                    return createAvatarCell(name, directUrl, handler, field.avatarOnly());
                }).setHeader(grid.getTranslation(field.label()))
                .setResizable(true)
                .setAutoWidth(true);
    }

    private VortexResourceProvider resolveAvatarResourceProvider(Grid<Object> grid, InternalFormElement<FieldType> field) {
        if (field.avatarResourceProvider() != null) {
            return field.avatarResourceProvider();
        }
        if (field.avatarImageField() != null && grid instanceof GenericEntityGrid<?, ?, ?> entityGrid) {
            Field<?, ?, ?> imgField = entityGrid.fieldsConfig().get(field.avatarImageField());
            if (imgField instanceof ImageField<?, ?, ?> imageField) {
                return imageField.resourceProvider();
            }
        }
        return null;
    }

    public static Component createAvatarCell(String name, String imageUrl, DownloadHandler imageHandler, boolean avatarOnly) {
        boolean hasName = name != null && !name.isBlank();
        boolean hasImage = (imageUrl != null && !imageUrl.isBlank()) || imageHandler != null;
        if (!hasName && !hasImage) {
            Span empty = new Span("\u2014");
            empty.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            return empty;
        }
        Avatar avatar = new Avatar(hasName ? name : "");
        avatar.addThemeVariants(avatarOnly ? AvatarVariant.LUMO_SMALL : AvatarVariant.LUMO_XSMALL);
        if (hasName) {
            avatar.setColorIndex(Math.abs(name.hashCode()) % 7);
        }
        if (imageHandler != null) {
            avatar.setImageHandler(imageHandler);
        } else if (imageUrl != null && !imageUrl.isBlank()) {
            avatar.setImage(imageUrl);
        }
        if (avatarOnly) {
            avatar.setTooltipEnabled(true);
            return avatar;
        }
        HorizontalLayout cell = new HorizontalLayout(avatar, new Span(name));
        cell.setAlignItems(FlexComponent.Alignment.CENTER);
        cell.setPadding(false);
        cell.setSpacing(false);
        cell.getStyle().set("gap", "var(--vaadin-gap-s, var(--lumo-space-s, 0.5rem))");
        return cell;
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
            return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(loc)
                    .format(field instanceof DateTimePickerField<?, ?, ?> picker && picker.moment() ? UserTime.shown(dt) : dt);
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

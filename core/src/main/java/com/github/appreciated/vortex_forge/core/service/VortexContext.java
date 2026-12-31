package com.github.appreciated.vortex_forge.core.service;

import com.github.appreciated.vortex_forge.core.config.model.AccessControlled;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.config.model.CustomViewFactoryRoute;
import com.github.appreciated.vortex_forge.core.config.model.FormRouteProvider;
import com.github.appreciated.vortex_forge.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_forge.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexForeignKeyResolutionStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.ui.factories.form.FormCreator;
import com.github.appreciated.vortex_forge.core.ui.factories.route.view.CustomViewSupport;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIconSet;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.VortexListColumnCallbackRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class VortexContext<ModelClass, FieldType, RepositoryType> {
    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexDataStoreFieldNameResolver<FieldType> fieldNameResolver;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final TranslationService translationService;
    private final FormCreator<ModelClass, FieldType, RepositoryType> formCreator;
    private final VortexListColumnCallbackRegistry<ModelClass, FieldType, RepositoryType> columnCallbackRegistry;
    private final VortexForeignKeyResolutionStrategy<FieldType> foreignKeyResolutionStrategy;
    private final ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> manyToManyPersistenceStrategy;
    private final VortexPermissionResolutionService<ModelClass, FieldType, RepositoryType> permissionResolutionService;
    private final VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> rbacPermissionChecker;
    private final GlobalSearchService<ModelClass, FieldType, RepositoryType> globalSearchService;
    private final ReferenceFieldValueStrategy referenceFieldValueStrategy;
    private final FieldTypeValidator<FieldType> fieldTypeValidator;
    private final VortexTransactions transactions;

    public VortexContext(
            VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService,
            VortexDataStoreFieldNameResolver<FieldType> fieldNameResolver,
            VortexDataStoreUtilStrategy dataStoreUtil,
            TranslationService translationService,
            FormCreator<ModelClass, FieldType, RepositoryType> formCreator,
            VortexListColumnCallbackRegistry<ModelClass, FieldType, RepositoryType> columnCallbackRegistry,
            VortexForeignKeyResolutionStrategy<FieldType> foreignKeyResolutionStrategy,
            ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> manyToManyPersistenceStrategy,
            @Autowired(required = false) VortexPermissionResolutionService<ModelClass, FieldType, RepositoryType> permissionResolutionService,
            @Autowired(required = false) VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> rbacPermissionChecker,
            GlobalSearchService<ModelClass, FieldType, RepositoryType> globalSearchService,
            ReferenceFieldValueStrategy referenceFieldValueStrategy,
            @Autowired(required = false) FieldTypeValidator<FieldType> fieldTypeValidator,
            VortexTransactions transactions
    ) {
        this.configService = configService;
        this.reflectionService = reflectionService;
        this.fieldNameResolver = fieldNameResolver;
        this.dataStoreUtil = dataStoreUtil;
        this.permissionResolutionService = permissionResolutionService;
        this.translationService = translationService;
        this.formCreator = formCreator;
        this.columnCallbackRegistry = columnCallbackRegistry;
        this.rbacPermissionChecker = rbacPermissionChecker;
        this.foreignKeyResolutionStrategy = foreignKeyResolutionStrategy;
        this.manyToManyPersistenceStrategy = manyToManyPersistenceStrategy;
        this.globalSearchService = globalSearchService;
        this.referenceFieldValueStrategy = referenceFieldValueStrategy;
        this.fieldTypeValidator = fieldTypeValidator;
        this.transactions = transactions;
    }

    public VortexConfigService<ModelClass, FieldType, RepositoryType> configService() {
        return configService;
    }

    public ReflectionService<FieldType> reflectionService() {
        return reflectionService;
    }

    public VortexDataStoreFieldNameResolver<FieldType> fieldNameResolver() {
        return fieldNameResolver;
    }

    public VortexDataStoreUtilStrategy dataStoreUtil() {
        return dataStoreUtil;
    }

    public VortexPermissionResolutionService<ModelClass, FieldType, RepositoryType> permissionResolutionService() {
        return permissionResolutionService;
    }

    public TranslationService translationService() {
        return translationService;
    }

    public FormCreator<ModelClass, FieldType, RepositoryType> formCreator() {
        return formCreator;
    }

    public VortexListColumnCallbackRegistry<ModelClass, FieldType, RepositoryType> columnCallbackRegistry() {
        return columnCallbackRegistry;
    }

    public VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> rbacPermissionChecker() {
        return rbacPermissionChecker;
    }

    /**
     * Whether views may offer to create or change records of this route. Without a permission checker everyone may.
     */
    public boolean canWrite(AccessControlled route) {
        return canWrite(route, null);
    }

    /**
     * Also counts roles the user only has for this entity.
     */
    public boolean canWrite(AccessControlled route, Object entity) {
        return (route == null || !route.readOnly())
                && (rbacPermissionChecker == null || rbacPermissionChecker.hasUserWriteAccessToRoute(route, entity));
    }

    /**
     * Whether this element of a form can't be changed, although the user may see it.
     */
    public boolean isReadOnly(AccessControlled form, InternalFormElement<FieldType> element) {
        return form.readOnly() || element.readOnly()
                || element.readOnlyForRoles() != null && rbacPermissionChecker != null && rbacPermissionChecker.hasUserAnyRole(element.readOnlyForRoles());
    }

    /**
     * Whether to offer the user a way to this route, such as a menu entry.
     */
    public boolean canOpen(RouteRenderer<?, ?, ?> route) {
        return rbacPermissionChecker == null || configService.configuration().identityAndAccessManagement() == null
                || route.publicAccess() || rbacPermissionChecker.hasUserReadAccessToRoute(route);
    }

    /**
     * Whether the current user has read access to an {@link AccessControlled} item (such as a settings row).
     */
    public boolean canRead(AccessControlled resource) {
        return rbacPermissionChecker == null || configService.configuration().identityAndAccessManagement() == null
                || rbacPermissionChecker.hasUserReadAccessToRoute(resource);
    }

    /**
     * The form for new records of a list, or null if there is none or the user may not create records.
     * A custom detail page has to name one, because it can't be shown in a dialog itself.
     */
    public FormRouteProvider<ModelClass, FieldType, RepositoryType> creationForm(RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> list) {
        var form = list.form() instanceof CustomViewFactoryRoute<ModelClass, FieldType, RepositoryType> page ? page.form() : list.form();
        return form != null && form.dialogFactory() != null && canWrite(form) ? form : null;
    }

    public VortexForeignKeyResolutionStrategy<FieldType> foreignKeyResolutionStrategy() {
        return foreignKeyResolutionStrategy;
    }

    public ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> manyToManyPersistenceStrategy() {
        return manyToManyPersistenceStrategy;
    }

    public GlobalSearchService<ModelClass, FieldType, RepositoryType> globalSearchService() {
        return globalSearchService;
    }

    public VortexIconSet iconSet() {
        if (configService != null && configService.configuration() != null
                && configService.configuration().iconSet() != null) {
            return configService.configuration().iconSet();
        }
        return VortexIconSet.vaadinDefaults();
    }

    public ReferenceFieldValueStrategy referenceFieldValueStrategy() {
        return referenceFieldValueStrategy;
    }

    public FieldTypeValidator<FieldType> fieldTypeValidator() {
        return fieldTypeValidator;
    }

    public VortexTransactions transactions() {
        return transactions;
    }

    public CustomViewSupport<ModelClass, FieldType, RepositoryType> viewSupport(RouteRenderer<ModelClass, FieldType, RepositoryType> route) {
        return CustomViewSupport.of(this, route);
    }
}

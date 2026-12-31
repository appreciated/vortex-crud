package com.github.appreciated.vortex_forge.core.service;

import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class DefaultVortexPermissionResolutionService<ModelClass, FieldType, RepositoryType> implements VortexPermissionResolutionService<ModelClass, FieldType, RepositoryType> {

    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final VortexDataStoreUtilStrategy dataStoreUtil;

    public DefaultVortexPermissionResolutionService(VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
                                                        VortexDataStoreUtilStrategy dataStoreUtil) {
        this.configService = configService;
        this.dataStoreUtil = dataStoreUtil;
    }

    @Override
    public RouteRenderer<?, ?, ?> resolveRouteForPath(String path) {
        if (configService.configuration() == null) {
            return null;
        }
        Map<String, RouteRenderer<?, ?, ?>> routes = configService.configuration().routes();
        if (!routes.containsKey(path.split("/", 2)[0])) {
            return null;
        }
        var resolver = new VortexPathToRouteResolver(path, routes, dataStoreUtil);
        return resolver.getCurrentRoute();
    }
}

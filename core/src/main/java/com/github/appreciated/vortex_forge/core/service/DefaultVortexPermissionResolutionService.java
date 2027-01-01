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
        String base = configService.configuration().normalizedBasePath();
        String relativePath = !base.isEmpty() && path.startsWith(base + "/") ? path.substring(base.length() + 1) : path;
        if (!routes.containsKey(relativePath.split("/", 2)[0])) {
            return null;
        }
        var resolver = new VortexPathToRouteResolver(relativePath, routes, dataStoreUtil);
        return resolver.getCurrentRoute();
    }
}

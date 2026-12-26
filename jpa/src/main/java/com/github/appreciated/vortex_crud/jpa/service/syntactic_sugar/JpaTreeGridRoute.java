package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.TreeGridRoute;

import java.lang.reflect.Field;

public class JpaTreeGridRoute extends TreeGridRoute<Object, Field, Class<?>> {

    public static TreeGridRouteBuilder<Object, Field, Class<?>> builder() {
        return TreeGridRoute.builder();
    }
}

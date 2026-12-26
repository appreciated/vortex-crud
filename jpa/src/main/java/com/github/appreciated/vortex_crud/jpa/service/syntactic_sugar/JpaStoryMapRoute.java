package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.StoryMapRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaStoryMapRoute {

    public static StoryMapRoute.StoryMapRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return StoryMapRoute.builder();
    }
}

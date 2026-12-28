package com.github.appreciated.vortex_crud.api.graphql;

import com.github.appreciated.vortex_crud.security.core.config.ApiEndpoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(GraphQlController.class)
public class GraphQlApiAutoConfiguration {

    @Bean
    ApiEndpoint graphqlApiEndpoint() {
        return new ApiEndpoint(GraphQlController.PATH);
    }
}

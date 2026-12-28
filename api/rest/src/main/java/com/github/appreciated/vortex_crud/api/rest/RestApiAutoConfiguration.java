package com.github.appreciated.vortex_crud.api.rest;

import com.github.appreciated.vortex_crud.security.core.config.ApiEndpoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(RestApiController.class)
public class RestApiAutoConfiguration {

    @Bean
    ApiEndpoint restApiEndpoint() {
        return new ApiEndpoint(RestApiController.PATH + "/**");
    }
}

package com.github.appreciated.vortex_crud.api.rest;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(RestApiController.class)
public class RestApiAutoConfiguration {
}

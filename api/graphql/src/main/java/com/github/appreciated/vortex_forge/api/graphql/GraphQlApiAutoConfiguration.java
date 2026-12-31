package com.github.appreciated.vortex_forge.api.graphql;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(GraphQlController.class)
public class GraphQlApiAutoConfiguration {
}

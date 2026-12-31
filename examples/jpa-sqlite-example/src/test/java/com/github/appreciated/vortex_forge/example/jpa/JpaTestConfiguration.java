package com.github.appreciated.vortex_forge.example.jpa;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EnableJpaRepositories
@EntityScan("com.github.appreciated.vortex_forge.example.jpa.entity")
public class JpaTestConfiguration {
}

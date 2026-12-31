package com.github.appreciated.vortex_forge.test.jpa.unit;

import com.github.appreciated.vortex_forge.core.config.VortexAutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableAutoConfiguration(exclude = {VortexAutoConfiguration.class})
public class MyConfiguration {
}
package com.gfh.kpi.common.config;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API JSON uses snake_case (e.g. {@code full_name}, {@code message_ru}) per spec.
 * Fields that must stay camelCase (e.g. {@code PageResponse.totalElements}) opt out via
 * {@code @JsonProperty}.
 */
@Configuration
public class JacksonConfig {

    @Bean
    Jackson2ObjectMapperBuilderCustomizer snakeCaseCustomizer() {
        return builder -> builder.propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    }
}

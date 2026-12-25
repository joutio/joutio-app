package com.joutio.shared.configuration;

import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.task.SimpleAsyncTaskSchedulerBuilder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableResilientMethods
class SharedConfiguration implements WebMvcConfigurer {

    /** Une énumération s'écrit en minuscules dans une adresse : {@code /names/fr}, {@code /auth/web}. */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        ApplicationConversionService.configure(registry);
    }

    /** Postgres garde la microseconde : un instant relu reste égal à l'instant écrit. */
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofMillis(1));
    }

    /** Déclaré ici, car WebSocket apporte le sien, réservé à ses battements : sans ce bean, l'horloge du duel l'occuperait. */
    @Bean
    TaskScheduler taskScheduler(SimpleAsyncTaskSchedulerBuilder builder) {
        return builder.build();
    }
}

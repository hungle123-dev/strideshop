package com.strideshop.shared.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The single source of "now". Domain methods take an {@code Instant now} instead of reading the
 * system clock (docs/14 §5.2); application services get it from this bean, and tests replace it
 * with a fixed clock.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}

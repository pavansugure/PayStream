package com.paystream.gateway.config;

import java.security.Principal;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import reactor.core.publisher.Mono;

@Configuration
public class UserKeyResolverConfig {

	@Bean
	public KeyResolver userKeyResolver() {

		return exchange -> exchange.getPrincipal().map(Principal::getName)
				.filter(name -> name != null && !name.isBlank()).map(name -> "user:" + name);
	}
}
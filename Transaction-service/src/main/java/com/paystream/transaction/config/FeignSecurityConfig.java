package com.paystream.transaction.config;

import feign.RequestInterceptor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

@Configuration
public class FeignSecurityConfig {

	@Bean
	public RequestInterceptor jwtRequestInterceptor() {
		return requestTemplate -> {

			Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

			if (authentication instanceof AbstractOAuth2TokenAuthenticationToken<?> tokenAuthentication) {

				String token = tokenAuthentication.getToken().getTokenValue();

				requestTemplate.header("Authorization", "Bearer " + token);

				requestTemplate.header("X-User-Id", authentication.getName());
			}
		};
	}
}
package com.paystream.transaction.client;

import com.paystream.transaction.client.dto.MerchantProfileResponse;
import com.paystream.transaction.config.FeignSecurityConfig;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "auth-service", contextId = "authProfileClient", configuration = FeignSecurityConfig.class)
public interface AuthClient {

	@GetMapping("/api/merchants/me")
	MerchantProfileResponse getMyMerchantProfile();
}

package com.paystream.transaction.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paystream.transaction.client.MerchantValidationClient;
import com.paystream.transaction.client.dto.MerchantStatusResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class MerchantStatusCacheService {

	private static final Logger log = LoggerFactory.getLogger(MerchantStatusCacheService.class);

	private static final String CACHE_PREFIX = "merchant:status:";

	private static final Duration CACHE_TTL = Duration.ofSeconds(15);

	private final StringRedisTemplate redisTemplate;
	private final ObjectMapper objectMapper;
	private final MerchantValidationClient merchantValidationClient;

	public MerchantStatusCacheService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper,
			MerchantValidationClient merchantValidationClient) {

		this.redisTemplate = redisTemplate;
		this.objectMapper = objectMapper;
		this.merchantValidationClient = merchantValidationClient;
	}

	public MerchantStatusResponse getMerchantStatus(Long merchantId) {

		String cacheKey = CACHE_PREFIX + merchantId;

		// Step 1: Try retrieving the merchant from Redis.
		try {
			String cachedValue = redisTemplate.opsForValue().get(cacheKey);

			if (cachedValue != null) {

				try {
					MerchantStatusResponse cachedResponse = objectMapper.readValue(cachedValue,
							MerchantStatusResponse.class);

					log.info("Merchant verification cache HIT. Merchant ID: {}", merchantId);

					return cachedResponse;

				} catch (JsonProcessingException exception) {

					log.warn("Invalid cached merchant data. Removing cache entry for merchant {}", merchantId);

					redisTemplate.delete(cacheKey);
				}
			}

		} catch (DataAccessException exception) {

			log.warn("Redis unavailable while reading merchant cache. Falling back to Auth Service. Merchant ID: {}",
					merchantId);
		}

		// Step 2: Cache miss. Fetch the actual status from Auth Service.
		MerchantStatusResponse response = merchantValidationClient.getMerchantStatus(merchantId);

		log.info("Merchant verification cache MISS. Fetched from Auth Service. Merchant ID: {}", merchantId);

		// Step 3: Store the response in Redis.
		try {
			String json = objectMapper.writeValueAsString(response);

			redisTemplate.opsForValue().set(cacheKey, json, CACHE_TTL);

		} catch (JsonProcessingException | DataAccessException exception) {

			log.warn("Unable to cache merchant verification. Merchant ID: {}", merchantId, exception);
		}

		return response;
	}
}

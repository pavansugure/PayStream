package com.paystream.ai.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.redis.RedisChatMemoryRepository;

import redis.clients.jedis.RedisClient;

@Configuration
public class ChatMemoryConfiguration {

	@Bean
	public RedisChatMemoryRepository redisChatMemoryRepository(
			@Value("${spring.ai.chat.memory.repository.redis.host:localhost}") String host,
			@Value("${spring.ai.chat.memory.repository.redis.port:6379}") int port,
			@Value("${spring.ai.chat.memory.repository.redis.time-to-live:24h}") Duration timeToLive) {

		RedisClient jedisClient = RedisClient.builder().hostAndPort(host, port).build();

		return RedisChatMemoryRepository.builder().jedisClient(jedisClient).timeToLive(timeToLive).build();
	}

	@Bean
	public ChatMemory chatMemory(RedisChatMemoryRepository redisChatMemoryRepository) {

		return MessageWindowChatMemory.builder().chatMemoryRepository(redisChatMemoryRepository).maxMessages(20)
				.build();
	}
}

package com.paystream.ledger.config;

import com.paystream.ledger.service.OpeningBalanceService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Profile("dev")
@ConditionalOnProperty(prefix = "paystream.opening-balance", name = "enabled", havingValue = "true")
public class OpeningBalanceInitializer implements ApplicationRunner {

	private final OpeningBalanceService openingBalanceService;

	@Value("${paystream.opening-balance.customer-id}")
	private Long customerId;

	@Value("${paystream.opening-balance.amount}")
	private BigDecimal amount;

	@Value("${paystream.opening-balance.currency}")
	private String currency;

	@Value("${paystream.opening-balance.reference}")
	private String reference;

	public OpeningBalanceInitializer(OpeningBalanceService openingBalanceService) {
		this.openingBalanceService = openingBalanceService;
	}

	@Override
	public void run(ApplicationArguments args) {
		openingBalanceService.initializeCustomerBalance(customerId, amount, currency, reference);
	}
}

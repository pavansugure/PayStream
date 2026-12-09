
package com.paystream.ledger.service;

import com.paystream.ledger.event.FraudCheckCompletedEvent;
import com.paystream.ledger.event.LedgerUpdatedEvent;
import com.paystream.ledger.model.AccountType;
import com.paystream.ledger.model.LedgerAccount;
import com.paystream.ledger.model.LedgerEntry;
import com.paystream.ledger.model.LedgerEntryType;
import com.paystream.ledger.repository.LedgerAccountRepository;
import com.paystream.ledger.repository.LedgerEntryRepository;
import com.paystream.ledger.repository.ProcessedEventRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;

@Service
public class LedgerServiceImpl implements LedgerService {

	private static final Logger log = LoggerFactory.getLogger(LedgerServiceImpl.class);

	private final LedgerAccountRepository ledgerAccountRepository;
	private final LedgerEntryRepository ledgerEntryRepository;
	private final ProcessedEventRepository processedEventRepository;
	private final LedgerOutboxService ledgerOutboxService;

	public LedgerServiceImpl(LedgerAccountRepository ledgerAccountRepository,
			LedgerEntryRepository ledgerEntryRepository, ProcessedEventRepository processedEventRepository,
			LedgerOutboxService ledgerOutboxService) {

		this.ledgerAccountRepository = ledgerAccountRepository;
		this.ledgerEntryRepository = ledgerEntryRepository;
		this.processedEventRepository = processedEventRepository;
		this.ledgerOutboxService = ledgerOutboxService;
	}

	@Override
	@Transactional
	public void processFraudCheckCompleted(FraudCheckCompletedEvent event) {

		if (!"APPROVED".equals(event.fraudDecision())) {
			log.info("Skipping ledger processing for transaction {} because fraud decision is {}",
					event.transactionReference(), event.fraudDecision());
			return;
		}

		if (event.amount() == null || event.amount().compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Transaction amount must be greater than zero");
		}

		Instant now = Instant.now();

		int claimed = processedEventRepository.claimEvent(event.eventId(), Timestamp.from(now));

		if (claimed == 0) {
			log.info("Ignoring duplicate ledger event {} for transaction {}", event.eventId(),
					event.transactionReference());
			return;
		}

		if (claimed != 1) {
			throw new IllegalStateException(
					"Unexpected event-claim result for event " + event.eventId() + ": " + claimed);
		}

		LedgerAccount customerAccount = getOrCreateAccount(event.customerId(), AccountType.CUSTOMER, event.currency(),
				now);

		BigDecimal amount = event.amount();

		if (!customerAccount.getCurrency().equalsIgnoreCase(event.currency())) {
			throw new IllegalStateException("Customer account currency does not match transaction currency");
		}

		// Insufficient balance: save the rejection result in the outbox.
		if (customerAccount.getBalance().compareTo(amount) < 0) {

			LedgerUpdatedEvent rejectedEvent = new LedgerUpdatedEvent(event.eventId(), event.transactionReference(),
					event.customerId(), event.merchantId(), amount, event.currency(), "REJECTED_INSUFFICIENT_FUNDS",
					now);

			ledgerOutboxService.saveEvent(rejectedEvent);

			log.warn("Insufficient balance for transaction {}. Available: {} {}, Required: {} {}",
					event.transactionReference(), customerAccount.getBalance(), customerAccount.getCurrency(), amount,
					event.currency());

			return;
		}

		LedgerAccount merchantAccount = getOrCreateAccount(event.merchantId(), AccountType.MERCHANT, event.currency(),
				now);

		if (!merchantAccount.getCurrency().equalsIgnoreCase(event.currency())) {
			throw new IllegalStateException("Merchant account currency does not match transaction currency");
		}

		// Update account balances.
		customerAccount.setBalance(customerAccount.getBalance().subtract(amount));
		customerAccount.setUpdatedAt(now);

		merchantAccount.setBalance(merchantAccount.getBalance().add(amount));
		merchantAccount.setUpdatedAt(now);

		ledgerAccountRepository.save(customerAccount);
		ledgerAccountRepository.save(merchantAccount);

		// Create double-entry ledger records.
		LedgerEntry customerDebit = new LedgerEntry(event.transactionReference(), event.customerId(),
				LedgerEntryType.DEBIT, amount, event.currency(), now);

		LedgerEntry merchantCredit = new LedgerEntry(event.transactionReference(), event.merchantId(),
				LedgerEntryType.CREDIT, amount, event.currency(), now);

		ledgerEntryRepository.save(customerDebit);
		ledgerEntryRepository.save(merchantCredit);

		// Save the event in the same database transaction.
		LedgerUpdatedEvent ledgerUpdatedEvent = new LedgerUpdatedEvent(event.eventId(), event.transactionReference(),
				event.customerId(), event.merchantId(), amount, event.currency(), "COMPLETED", now);

		ledgerOutboxService.saveEvent(ledgerUpdatedEvent);

		log.info("Ledger changes and outbox event saved for transaction {}. Amount: {} {}",
				event.transactionReference(), amount, event.currency());
	}

	private LedgerAccount getOrCreateAccount(Long ownerId, AccountType accountType, String currency, Instant now) {

		return ledgerAccountRepository.findByOwnerIdAndAccountTypeForUpdate(ownerId, accountType)
				.orElseGet(() -> ledgerAccountRepository
						.save(new LedgerAccount(ownerId, accountType, BigDecimal.ZERO, currency, now, now)));
	}
}

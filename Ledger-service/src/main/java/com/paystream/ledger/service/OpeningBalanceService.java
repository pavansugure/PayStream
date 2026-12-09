
package com.paystream.ledger.service;

import com.paystream.ledger.model.AccountType;
import com.paystream.ledger.model.LedgerAccount;
import com.paystream.ledger.model.LedgerEntry;
import com.paystream.ledger.model.LedgerEntryType;
import com.paystream.ledger.repository.LedgerAccountRepository;
import com.paystream.ledger.repository.LedgerEntryRepository;
import com.paystream.ledger.repository.ProcessedEventRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;

@Service
public class OpeningBalanceService {

	private static final Long SYSTEM_OWNER_ID = 0L;

	private final LedgerAccountRepository accountRepository;
	private final LedgerEntryRepository entryRepository;
	private final ProcessedEventRepository processedEventRepository;

	public OpeningBalanceService(LedgerAccountRepository accountRepository, LedgerEntryRepository entryRepository,
			ProcessedEventRepository processedEventRepository) {

		this.accountRepository = accountRepository;
		this.entryRepository = entryRepository;
		this.processedEventRepository = processedEventRepository;
	}

	@Transactional
	public void initializeCustomerBalance(Long customerId, BigDecimal amount, String currency) {

		if (customerId == null || customerId <= 0) {
			throw new IllegalArgumentException("Invalid customer ID");
		}

		if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Opening balance must be positive");
		}

		if (currency == null || !currency.matches("[A-Za-z]{3}")) {
			throw new IllegalArgumentException("Invalid currency");
		}

		String reference = "OPENING-BALANCE-CUSTOMER-" + customerId;
		Instant now = Instant.now();

		int claimed = processedEventRepository.claimEvent(reference, Timestamp.from(now));

		if (claimed == 0) {
			return;
		}

		if (claimed != 1) {
			throw new IllegalStateException("Unexpected opening-balance claim result: " + claimed);
		}

		String normalizedCurrency = currency.toUpperCase();

		LedgerAccount systemAccount = getOrCreateAccount(SYSTEM_OWNER_ID, AccountType.SYSTEM, normalizedCurrency, now);

		LedgerAccount customerAccount = getOrCreateAccount(customerId, AccountType.CUSTOMER, normalizedCurrency, now);

		if (!systemAccount.getCurrency().equalsIgnoreCase(normalizedCurrency)
				|| !customerAccount.getCurrency().equalsIgnoreCase(normalizedCurrency)) {
			throw new IllegalStateException("Account currency does not match opening-balance currency");
		}

		systemAccount.setBalance(systemAccount.getBalance().subtract(amount));
		systemAccount.setUpdatedAt(now);

		customerAccount.setBalance(customerAccount.getBalance().add(amount));
		customerAccount.setUpdatedAt(now);

		accountRepository.save(systemAccount);
		accountRepository.save(customerAccount);

		entryRepository.save(
				new LedgerEntry(reference, SYSTEM_OWNER_ID, LedgerEntryType.DEBIT, amount, normalizedCurrency, now));

		entryRepository
				.save(new LedgerEntry(reference, customerId, LedgerEntryType.CREDIT, amount, normalizedCurrency, now));
	}

	private LedgerAccount getOrCreateAccount(Long ownerId, AccountType accountType, String currency, Instant now) {

		return accountRepository.findByOwnerIdAndAccountTypeForUpdate(ownerId, accountType)
				.orElseGet(() -> accountRepository
						.save(new LedgerAccount(ownerId, accountType, BigDecimal.ZERO, currency, now, now)));
	}
}

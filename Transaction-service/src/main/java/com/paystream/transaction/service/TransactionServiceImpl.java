package com.paystream.transaction.service;

import com.paystream.transaction.client.FraudClient;
import com.paystream.transaction.client.dto.FraudCheckRequest;
import com.paystream.transaction.client.dto.FraudCheckResponse;
import com.paystream.transaction.client.dto.MerchantStatusResponse;
import com.paystream.transaction.dto.CreateTransactionRequest;
import com.paystream.transaction.dto.TransactionResponse;
import com.paystream.transaction.entity.Transaction;
import com.paystream.transaction.entity.TransactionStatus;
import com.paystream.transaction.event.TransactionInitiatedEvent;
import com.paystream.transaction.exception.MerchantNotVerifiedException;
import com.paystream.transaction.messaging.TransactionEventPublisher;
import com.paystream.transaction.repository.TransactionRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import com.paystream.transaction.messaging.FraudCheckCompletedEventPublisher;
import com.paystream.transaction.event.FraudCheckCompletedEvent;
import com.paystream.transaction.event.LedgerUpdatedEvent;
import org.springframework.transaction.annotation.Transactional;
import java.util.Objects;
import com.paystream.transaction.cache.MerchantStatusCacheService;
import com.paystream.transaction.client.AuthClient;
import com.paystream.transaction.client.dto.MerchantProfileResponse;

import java.time.Instant;
import java.util.UUID;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class TransactionServiceImpl implements TransactionService {

	private final TransactionRepository transactionRepository;
	private final MerchantStatusCacheService merchantStatusCacheService;
	private final FraudClient fraudClient;
	private final TransactionEventPublisher transactionEventPublisher;
	private final FraudCheckCompletedEventPublisher fraudCheckCompletedEventPublisher;
	private final AuthClient authClient;

	public TransactionServiceImpl(TransactionRepository transactionRepository,
			MerchantStatusCacheService merchantStatusCacheService, FraudClient fraudClient,
			TransactionEventPublisher transactionEventPublisher,
			FraudCheckCompletedEventPublisher fraudCheckCompletedEventPublisher, AuthClient authClient) {

		this.transactionRepository = transactionRepository;
		this.merchantStatusCacheService = merchantStatusCacheService;
		this.fraudClient = fraudClient;
		this.transactionEventPublisher = transactionEventPublisher;
		this.fraudCheckCompletedEventPublisher = fraudCheckCompletedEventPublisher;
		this.authClient = authClient;
	}

	/**
	 * Creates a new payment transaction.
	 *
	 * The customer ID is NOT accepted from the request body. It will come from the
	 * authenticated JWT.
	 */
	@Override
	public TransactionResponse createTransaction(CreateTransactionRequest request, Authentication authentication) {

		Long customerId = Long.valueOf(authentication.getName());

		MerchantStatusResponse merchant = merchantStatusCacheService.getMerchantStatus(request.merchantId());

		if (!merchant.verified()) {
			throw new MerchantNotVerifiedException("Merchant is not verified");
		}

		String transactionReference = "TXN-" + UUID.randomUUID();

		Instant now = Instant.now();

		Transaction transaction = new Transaction(transactionReference, customerId, request.merchantId(),
				request.amount(), request.currency(), TransactionStatus.FRAUD_CHECK_PENDING, now, now);

		Transaction savedTransaction = transactionRepository.save(transaction);

		TransactionInitiatedEvent event = new TransactionInitiatedEvent(UUID.randomUUID().toString(),
				savedTransaction.getTransactionReference(), savedTransaction.getCustomerId(),
				savedTransaction.getMerchantId(), savedTransaction.getAmount(), savedTransaction.getCurrency(),
				savedTransaction.getCreatedAt());

		transactionEventPublisher.publish(event);

		FraudCheckRequest fraudRequest = new FraudCheckRequest(savedTransaction.getId(),
				savedTransaction.getCustomerId(), savedTransaction.getMerchantId(), savedTransaction.getAmount(),
				savedTransaction.getCurrency());

		FraudCheckResponse fraudResponse = fraudClient.checkTransaction(fraudRequest);

		TransactionStatus finalStatus = mapFraudDecision(fraudResponse.decision());

		savedTransaction.setStatus(finalStatus);

		savedTransaction.setUpdatedAt(Instant.now());

		Transaction updatedTransaction = transactionRepository.save(savedTransaction);

		FraudCheckCompletedEvent fraudCheckCompletedEvent = new FraudCheckCompletedEvent(UUID.randomUUID().toString(),
				updatedTransaction.getTransactionReference(), updatedTransaction.getCustomerId(),
				updatedTransaction.getMerchantId(), updatedTransaction.getAmount(), updatedTransaction.getCurrency(),
				updatedTransaction.getStatus(), fraudResponse.decision(), fraudResponse.reason(),
				updatedTransaction.getUpdatedAt());

		fraudCheckCompletedEventPublisher.publish(fraudCheckCompletedEvent);

		return toResponse(updatedTransaction);
	}

	private TransactionStatus mapFraudDecision(String decision) {
		return switch (decision) {
		case "APPROVED" -> TransactionStatus.LEDGER_PENDING;
		case "DECLINED" -> TransactionStatus.DECLINED;
		case "MANUAL_REVIEW" -> TransactionStatus.MANUAL_REVIEW;
		default -> throw new IllegalStateException("Unknown fraud decision: " + decision);
		};
	}

	@Override
	public TransactionResponse getTransaction(String transactionReference, Authentication authentication) {

		Transaction transaction = transactionRepository.findByTransactionReference(transactionReference)
				.orElseThrow(() -> new IllegalArgumentException("Transaction not found"));

		boolean isCustomer = authentication.getAuthorities().stream()
				.anyMatch(authority -> authority.getAuthority().equals("ROLE_CUSTOMER"));

		boolean isMerchant = authentication.getAuthorities().stream()
				.anyMatch(authority -> authority.getAuthority().equals("ROLE_MERCHANT"));

		// Customer ownership validation
		if (isCustomer) {

			Long customerId = Long.valueOf(authentication.getName());

			if (!transaction.getCustomerId().equals(customerId)) {
				throw new org.springframework.security.access.AccessDeniedException(
						"You are not allowed to access this transaction");
			}

		}
		// Merchant ownership validation
		else if (isMerchant) {

			MerchantProfileResponse merchantProfile = authClient.getMyMerchantProfile();

			if (!transaction.getMerchantId().equals(merchantProfile.merchantId())) {
				throw new org.springframework.security.access.AccessDeniedException(
						"You are not allowed to access this transaction");
			}

		} else {

			throw new org.springframework.security.access.AccessDeniedException(
					"You are not allowed to access this transaction");
		}

		return toResponse(transaction);
	}

	private TransactionResponse toResponse(Transaction transaction) {

		return new TransactionResponse(transaction.getTransactionReference(), transaction.getCustomerId(),
				transaction.getMerchantId(), transaction.getAmount(), transaction.getCurrency(),
				transaction.getStatus(), transaction.getCreatedAt());
	}

	@Override
	@Transactional
	public void processLedgerResult(LedgerUpdatedEvent event) {

		Transaction transaction = transactionRepository.findByTransactionReference(event.transactionReference())
				.orElseThrow(
						() -> new IllegalArgumentException("Transaction not found: " + event.transactionReference()));

		// Validate that the event belongs to this transaction.
		boolean eventMatches = Objects.equals(transaction.getCustomerId(), event.customerId())
				&& Objects.equals(transaction.getMerchantId(), event.merchantId()) && event.amount() != null
				&& transaction.getAmount().compareTo(event.amount()) == 0 && transaction.getCurrency() != null
				&& event.currency() != null && transaction.getCurrency().equalsIgnoreCase(event.currency());

		if (!eventMatches) {
			throw new IllegalArgumentException(
					"Ledger event details do not match transaction: " + event.transactionReference());
		}

		// Only LEDGER_PENDING transactions can receive a ledger result.
		// This prevents duplicate or out-of-order events from overwriting
		// an existing transaction status.
		if (transaction.getStatus() != TransactionStatus.LEDGER_PENDING) {
			return;
		}
		if (event.status() == null) {
			throw new IllegalArgumentException("Ledger event status cannot be null");
		}

		TransactionStatus newStatus = switch (event.status()) {
		case "COMPLETED" -> TransactionStatus.COMPLETED;
		case "REJECTED_INSUFFICIENT_FUNDS" -> TransactionStatus.INSUFFICIENT_FUNDS;
		default -> throw new IllegalStateException("Unknown ledger status: " + event.status());
		};

		transaction.setStatus(newStatus);
		transaction.setUpdatedAt(java.time.Instant.now());

		transactionRepository.save(transaction);
	}

	@Override
	@Transactional(readOnly = true)
	public List<TransactionResponse> getRecentTransactions(Authentication authentication) {

		Long customerId = Long.valueOf(authentication.getName());

		return transactionRepository.findTop10ByCustomerIdOrderByCreatedAtDesc(customerId).stream()
				.map(this::toResponse).collect(Collectors.toList());
	}
}
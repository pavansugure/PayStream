package com.paystream.transaction.service;

import com.paystream.transaction.dto.CreateTransactionRequest;
import com.paystream.transaction.dto.TransactionResponse;
import org.springframework.security.core.Authentication;
import com.paystream.transaction.event.LedgerUpdatedEvent;

import java.util.List;

public interface TransactionService {

	TransactionResponse createTransaction(CreateTransactionRequest request, Authentication authentication);

	TransactionResponse getTransaction(String transactionReference, Authentication authentication);

	void processLedgerResult(LedgerUpdatedEvent event);

	List<TransactionResponse> getRecentTransactions(Authentication authentication);
}
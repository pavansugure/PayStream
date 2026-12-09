
package com.paystream.transaction.messaging;

import com.paystream.transaction.config.RabbitMQConfig;
import com.paystream.transaction.event.LedgerUpdatedEvent;
import com.paystream.transaction.service.TransactionService;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class LedgerUpdatedListener {

	private final TransactionService transactionService;

	public LedgerUpdatedListener(TransactionService transactionService) {
		this.transactionService = transactionService;
	}

	@RabbitListener(queues = RabbitMQConfig.LEDGER_UPDATED_QUEUE)
	public void handleLedgerUpdated(LedgerUpdatedEvent event) {
		transactionService.processLedgerResult(event);
	}
}

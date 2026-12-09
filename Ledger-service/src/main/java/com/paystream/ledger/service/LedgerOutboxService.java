
package com.paystream.ledger.service;

import com.paystream.ledger.config.RabbitMQConfig;
import com.paystream.ledger.event.LedgerUpdatedEvent;
import com.paystream.ledger.model.LedgerOutboxEvent;
import com.paystream.ledger.repository.LedgerOutboxRepository;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
public class LedgerOutboxService {

	private final LedgerOutboxRepository ledgerOutboxRepository;
	private final MessageConverter messageConverter;

	public LedgerOutboxService(LedgerOutboxRepository ledgerOutboxRepository, MessageConverter messageConverter) {

		this.ledgerOutboxRepository = ledgerOutboxRepository;
		this.messageConverter = messageConverter;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void saveEvent(LedgerUpdatedEvent event) {

		Message message = messageConverter.toMessage(event, new MessageProperties());

		String payload = new String(message.getBody(), StandardCharsets.UTF_8);

		LedgerOutboxEvent outboxEvent = new LedgerOutboxEvent(event.eventId(), LedgerUpdatedEvent.class.getSimpleName(),
				RabbitMQConfig.LEDGER_UPDATED_ROUTING_KEY, payload);

		ledgerOutboxRepository.save(outboxEvent);
	}
}

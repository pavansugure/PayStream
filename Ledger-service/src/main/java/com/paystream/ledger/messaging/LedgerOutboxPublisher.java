
package com.paystream.ledger.messaging;

import com.paystream.ledger.config.RabbitMQConfig;
import com.paystream.ledger.model.LedgerOutboxEvent;
import com.paystream.ledger.model.LedgerOutboxStatus;
import com.paystream.ledger.repository.LedgerOutboxRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class LedgerOutboxPublisher {

	private static final Logger log = LoggerFactory.getLogger(LedgerOutboxPublisher.class);

	private static final int MAX_ATTEMPTS = 10;
	private static final long CONFIRM_TIMEOUT_SECONDS = 10;

	private final LedgerOutboxRepository ledgerOutboxRepository;
	private final RabbitTemplate rabbitTemplate;

	public LedgerOutboxPublisher(LedgerOutboxRepository ledgerOutboxRepository, RabbitTemplate rabbitTemplate) {

		this.ledgerOutboxRepository = ledgerOutboxRepository;
		this.rabbitTemplate = rabbitTemplate;
	}

	@Scheduled(fixedDelayString = "${paystream.outbox.fixed-delay:5000}")
	public void publishPendingEvents() {

		List<LedgerOutboxEvent> pendingEvents = ledgerOutboxRepository
				.findTop50ByStatusOrderByCreatedAtAsc(LedgerOutboxStatus.PENDING);

		for (LedgerOutboxEvent event : pendingEvents) {
			publishEvent(event);
		}
	}

	private void publishEvent(LedgerOutboxEvent event) {

		event.incrementAttempts();
		ledgerOutboxRepository.save(event);

		try {

			MessageProperties properties = new MessageProperties();

			properties.setContentType("application/json");
			properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
			properties.setMessageId(event.getEventId());

			Message message = new Message(event.getPayload().getBytes(StandardCharsets.UTF_8), properties);

			CorrelationData correlationData = new CorrelationData(event.getEventId() + "-" + event.getAttempts());

			rabbitTemplate.send(RabbitMQConfig.LEDGER_EXCHANGE, event.getRoutingKey(), message, correlationData);

			CorrelationData.Confirm confirm = correlationData.getFuture().get(CONFIRM_TIMEOUT_SECONDS,
					TimeUnit.SECONDS);

			if (!confirm.isAck()) {
				throw new IllegalStateException("RabbitMQ NACK: " + confirm.getReason());
			}

			if (correlationData.getReturned() != null) {
				throw new IllegalStateException("RabbitMQ returned the message because it was unroutable");
			}

			event.markAsPublished();
			ledgerOutboxRepository.save(event);

			log.info("Outbox event published successfully. Event ID: {}, Type: {}, Attempts: {}", event.getEventId(),
					event.getEventType(), event.getAttempts());

		} catch (InterruptedException ex) {

			Thread.currentThread().interrupt();
			handlePublishFailure(event, ex);

		} catch (Exception ex) {

			handlePublishFailure(event, ex);
		}
	}

	private void handlePublishFailure(LedgerOutboxEvent event, Exception exception) {

		if (event.getAttempts() >= MAX_ATTEMPTS) {

			event.markAsFailed();

			log.error("Outbox event permanently marked FAILED after {} attempts. Event ID: {}", event.getAttempts(),
					event.getEventId(), exception);

		} else {

			log.error("Outbox event publishing failed. Event ID: {}, Attempt: {}", event.getEventId(),
					event.getAttempts(), exception);
		}

		ledgerOutboxRepository.save(event);
	}
}

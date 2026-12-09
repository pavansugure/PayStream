
package com.paystream.ledger.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ledger_outbox_events")
public class LedgerOutboxEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "event_id", nullable = false, unique = true, length = 100)
	private String eventId;

	@Column(name = "event_type", nullable = false, length = 150)
	private String eventType;

	@Column(name = "routing_key", nullable = false, length = 150)
	private String routingKey;

	@Column(name = "payload", nullable = false, columnDefinition = "LONGTEXT")
	private String payload;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private LedgerOutboxStatus status;

	@Column(nullable = false)
	private int attempts;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "published_at")
	private LocalDateTime publishedAt;

	protected LedgerOutboxEvent() {
	}

	public LedgerOutboxEvent(String eventId, String eventType, String routingKey, String payload) {

		this.eventId = eventId;
		this.eventType = eventType;
		this.routingKey = routingKey;
		this.payload = payload;
		this.status = LedgerOutboxStatus.PENDING;
		this.attempts = 0;
		this.createdAt = LocalDateTime.now();
	}

	public Long getId() {
		return id;
	}

	public String getEventId() {
		return eventId;
	}

	public String getEventType() {
		return eventType;
	}

	public String getRoutingKey() {
		return routingKey;
	}

	public String getPayload() {
		return payload;
	}

	public LedgerOutboxStatus getStatus() {
		return status;
	}

	public int getAttempts() {
		return attempts;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getPublishedAt() {
		return publishedAt;
	}

	public void incrementAttempts() {
		this.attempts++;
	}

	public void markAsPublished() {
		this.status = LedgerOutboxStatus.PUBLISHED;
		this.publishedAt = LocalDateTime.now();
	}

	public void markAsFailed() {
		this.status = LedgerOutboxStatus.FAILED;
	}
}

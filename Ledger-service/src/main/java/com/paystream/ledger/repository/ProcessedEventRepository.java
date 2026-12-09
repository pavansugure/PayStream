package com.paystream.ledger.repository;

import com.paystream.ledger.model.ProcessedEvent;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.sql.Timestamp;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, Long> {

	boolean existsByEventId(String eventId);

	@Modifying
	@Query(value = """
			INSERT IGNORE INTO processed_events (event_id, processed_at)
			VALUES (:eventId, :processedAt)
			""", nativeQuery = true)
	int claimEvent(@Param("eventId") String eventId, @Param("processedAt") Timestamp processedAt);
}

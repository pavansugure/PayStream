package com.paystream.ledger.repository;

import com.paystream.ledger.model.LedgerOutboxEvent;
import com.paystream.ledger.model.LedgerOutboxStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerOutboxRepository extends JpaRepository<LedgerOutboxEvent, Long> {

	List<LedgerOutboxEvent> findTop50ByStatusOrderByCreatedAtAsc(LedgerOutboxStatus status);
}

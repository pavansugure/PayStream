package com.paystream.transaction.entity;

/**
 * Represents the lifecycle state of a payment transaction.
 */
public enum TransactionStatus {

    INITIATED,

    FRAUD_CHECK_PENDING,

    // Fraud approved; waiting for ledger processing.
    LEDGER_PENDING,

    // Final payment outcomes.
    COMPLETED,
    DECLINED,
    MANUAL_REVIEW,
    INSUFFICIENT_FUNDS,
    FAILED
}

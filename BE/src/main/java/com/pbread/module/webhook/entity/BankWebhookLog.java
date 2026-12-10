package com.pbread.module.webhook.entity;

import com.pbread.common.constant.WebhookProcessStatus;
import com.pbread.common.util.UuidV7Generator;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "bank_webhook_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankWebhookLog {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider", nullable = false, length = 30)
    private String provider;

    @Column(name = "provider_tx_id", nullable = false, length = 120)
    private String providerTxId;

    @Column(name = "transfer_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal transferAmount;

    @Column(name = "transfer_content", nullable = false)
    private String transferContent;

    @Column(name = "matched_payment_attempt_id")
    private UUID matchedPaymentAttemptId;

    @Column(name = "matched_order_id")
    private UUID matchedOrderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "process_status", nullable = false, length = 40)
    private WebhookProcessStatus processStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload", nullable = false)
    private Map<String, Object> rawPayload;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @PrePersist
    protected void onCreate() {
        if (this.id == null) {
            this.id = UuidV7Generator.nextId();
        }
        if (this.receivedAt == null) {
            this.receivedAt = Instant.now();
        }
    }
}

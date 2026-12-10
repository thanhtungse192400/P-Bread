package com.pbread.module.order.entity;

import com.pbread.common.constant.PaymentAttemptStatus;
import com.pbread.common.constant.PaymentType;
import com.pbread.common.constant.ReconcileStatus;
import com.pbread.common.constant.UserRole;
import com.pbread.common.util.UuidV7Generator;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_attempts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentAttempt {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "idempotency_key", nullable = false)
    private UUID idempotencyKey;

    @Column(name = "payment_reference", nullable = false, length = 40)
    private String paymentReference;

    @Column(name = "payos_order_code")
    private Long payosOrderCode;

    @Column(name = "payos_payment_link_id", length = 120)
    private String payosPaymentLinkId;

    @Column(name = "checkout_url", length = 1000)
    private String checkoutUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type", nullable = false, length = 30)
    private PaymentType paymentType;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "payer_role", nullable = false, length = 30)
    private UserRole payerRole = UserRole.USER;

    @Column(name = "payer_name", length = 150)
    private String payerName;

    @Column(name = "expected_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal expectedAmount;

    @Builder.Default
    @Column(name = "received_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal receivedAmount = BigDecimal.ZERO;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PaymentAttemptStatus status = PaymentAttemptStatus.INITIATED;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "reconcile_status", nullable = false, length = 30)
    private ReconcileStatus reconcileStatus = ReconcileStatus.NONE;

    @Column(name = "qr_payload", length = 1000)
    private String qrPayload;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Builder.Default
    @Column(name = "check_count", nullable = false)
    private int checkCount = 0;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.id == null) {
            this.id = UuidV7Generator.nextId();
        }
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

package com.pbread.module.webhook.repository;

import com.pbread.common.constant.WebhookProcessStatus;
import com.pbread.module.webhook.entity.BankWebhookLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface BankWebhookLogRepository extends JpaRepository<BankWebhookLog, UUID> {

    Optional<BankWebhookLog> findByProviderAndProviderTxId(String provider, String providerTxId);

    Page<BankWebhookLog> findByProcessStatus(WebhookProcessStatus processStatus, Pageable pageable);

    long countByProcessStatusIn(Collection<WebhookProcessStatus> statuses);
}

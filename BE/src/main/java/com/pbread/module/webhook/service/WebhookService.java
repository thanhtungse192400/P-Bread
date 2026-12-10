package com.pbread.module.webhook.service;

import com.pbread.common.constant.WebhookProcessStatus;
import com.pbread.common.response.PageResponse;
import com.pbread.module.webhook.dto.response.WebhookLogResponse;
import vn.payos.model.webhooks.Webhook;

public interface WebhookService {

    WebhookLogResponse handlePayosWebhook(Webhook webhookPayload);

    PageResponse<WebhookLogResponse> listWebhookLogs(WebhookProcessStatus processStatus, int page, int size);
}

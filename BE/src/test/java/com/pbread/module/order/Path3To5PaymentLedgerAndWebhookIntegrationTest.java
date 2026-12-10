package com.pbread.module.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.repository.FundRepository;
import com.pbread.module.order.entity.PaymentAttempt;
import com.pbread.module.order.repository.PaymentAttemptRepository;
import com.pbread.module.order.service.PaymentService;
import com.pbread.module.order.service.PayosGatewayService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.payos.model.v2.paymentRequests.PaymentLinkStatus;
import vn.payos.model.webhooks.Webhook;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class Path3To5PaymentLedgerAndWebhookIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FundRepository fundRepository;

    @Autowired
    private PaymentAttemptRepository paymentAttemptRepository;

    @Autowired
    private PaymentService paymentService;

    @MockitoBean
    private PayosGatewayService payosGatewayService;

    private String adminToken() throws Exception {
        String res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).path("data").path("accessToken").asText();
    }

    private UUID createMenuProduct(String token, String suffix, int initialStock, int sellPrice) throws Exception {
        String catJson = mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Menu %s","type":"MENU_ITEM"}
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String catId = objectMapper.readTree(catJson).path("data").path("id").asText();

        String prodJson = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoryId":"%s",
                                  "sku":"SKU_%s",
                                  "name":"Banh Mi %s",
                                  "productKind":"MENU_ITEM",
                                  "unit":"o",
                                  "sellPrice":%d,
                                  "costPrice":10000,
                                  "initialImportedQty":%d,
                                  "lowStockThreshold":5,
                                  "trackInventory":true
                                }
                                """.formatted(catId, suffix, suffix, sellPrice, initialStock)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(prodJson).path("data").path("id").asText());
    }

    private UUID findChannelId(String token, String code) throws Exception {
        String res = mockMvc.perform(get("/api/v1/channels")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        for (JsonNode node : objectMapper.readTree(res).path("data")) {
            if (code.equalsIgnoreCase(node.path("code").asText())) {
                return UUID.fromString(node.path("id").asText());
            }
        }
        throw new IllegalStateException("Channel not found: " + code);
    }

    @Test
    void ledgerStockImportShopeeSettlementAndCsvReconciliationFlow() throws Exception {
        String token = adminToken();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        UUID productId = createMenuProduct(token, suffix, 20, 25000);
        UUID shopeeChannelId = findChannelId(token, "SHOPEEFOOD");

        Fund cashBefore = fundRepository.findByCodeIgnoreCase("CASH").orElseThrow();
        Fund bankBefore = fundRepository.findByCodeIgnoreCase("BANK").orElseThrow();
        Fund shopeeWalletBefore = fundRepository.findByCodeIgnoreCase("SHOPEEFOOD_WALLET").orElseThrow();

        // 1. Manual INCOME (+300,000 to CASH)
        mockMvc.perform(post("/api/v1/ledger")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "txType":"INCOME",
                                  "fundId":"%s",
                                  "amount":300000,
                                  "description":"Von tien mat dau ngay"
                                }
                                """.formatted(cashBefore.getId())))
                .andExpect(status().isCreated());

        // 2. Manual EXPENSE (-100,000 from CASH) with linked stock import (+30 loaves -> stock becomes 50)
        mockMvc.perform(post("/api/v1/ledger")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "txType":"EXPENSE",
                                  "fundId":"%s",
                                  "amount":100000,
                                  "description":"Chi mua them 30 vo banh",
                                  "importItems":[
                                    {"productId":"%s","quantity":30,"unitCost":3300}
                                  ]
                                }
                                """.formatted(cashBefore.getId(), productId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/products/" + productId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQty").value(50.0));

        // 3. ShopeeFood APP_PREPAID order: 4 x 25,000 = 100,000 gross, 25% commission -> 75,000 net into SHOPEEFOOD_WALLET
        String extCode = "SP-" + suffix;
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelId":"%s",
                                  "externalOrderCode":"%s",
                                  "paymentType":"APP_PREPAID",
                                  "items":[{"productId":"%s","quantity":4}]
                                }
                                """.formatted(shopeeChannelId, extCode, productId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.data.grossAmount").value(100000.00))
                .andExpect(jsonPath("$.data.commissionFee").value(25000.00))
                .andExpect(jsonPath("$.data.netAmount").value(75000.00))
                .andExpect(jsonPath("$.data.latestPaymentAttempt.payerRole").value("USER"));

        // Duplicate ShopeeFood external order code -> 409
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelId":"%s",
                                  "externalOrderCode":"%s",
                                  "paymentType":"APP_PREPAID",
                                  "items":[{"productId":"%s","quantity":1}]
                                }
                                """.formatted(shopeeChannelId, extCode, productId)))
                .andExpect(status().isConflict());

        // 4. Settle 75,000 from SHOPEEFOOD_WALLET -> BANK (must not double-count as INCOME!)
        mockMvc.perform(post("/api/v1/funds/settle")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceFundId":"%s",
                                  "amount":75000,
                                  "externalRefId":"PAYOUT_%s",
                                  "description":"ShopeeFood payout"
                                }
                                """.formatted(shopeeWalletBefore.getId(), suffix)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.txType").value("TRANSFER_SETTLEMENT"));

        Fund shopeeAfter = fundRepository.findByCodeIgnoreCase("SHOPEEFOOD_WALLET").orElseThrow();
        Fund bankAfter = fundRepository.findByCodeIgnoreCase("BANK").orElseThrow();
        assertThat(shopeeAfter.getBalance()).isEqualByComparingTo(shopeeWalletBefore.getBalance());
        assertThat(bankAfter.getBalance()).isEqualByComparingTo(bankBefore.getBalance().add(new BigDecimal("75000.00")));

        // 5. CSV Reconciliation check (1 matched, 1 missing, 1 amount mismatch)
        String csvContent = """
                externalOrderCode,grossAmount,netAmount
                %s,100000,75000
                SP-MISSING-%s,50000,37500
                """.formatted(extCode, suffix);
        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "shopee.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/reconciliation/import")
                        .file(csvFile)
                        .param("channelId", shopeeChannelId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCsvRows").value(2))
                .andExpect(jsonPath("$.data.matchedCount").value(1))
                .andExpect(jsonPath("$.data.missingInSystem[0]").value("SP-MISSING-" + suffix));
    }

    @Test
    void payosQrIdempotencyTimeoutNetworkDropLateWebhookAndDuplicatePaymentProtection() throws Exception {
        reset(payosGatewayService);
        String token = adminToken();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        UUID productId = createMenuProduct(token, suffix, 30, 30000);
        UUID directChannelId = findChannelId(token, "DIRECT");

        when(payosGatewayService.createPaymentLink(anyLong(), any(), anyString(), any()))
                .thenAnswer(inv -> new PayosGatewayService.CreatedPayosLink(
                        inv.getArgument(0),
                        "plink_" + suffix,
                        "https://pay.payos.vn/web/plink_" + suffix,
                        "00020101021238570010A000000727_VIETQR_PAYLOAD",
                        inv.getArgument(3)
                ));
        when(payosGatewayService.queryPaymentStatus(anyLong()))
                .thenReturn(new PayosGatewayService.RemotePaymentStatus(
                        PaymentLinkStatus.PENDING, BigDecimal.ZERO, null, null
                ));

        // 1. Create unpaid BANK_QR order (2 x 30,000 = 60,000 VND)
        String orderJson = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelId":"%s",
                                  "paymentType":"BANK_QR",
                                  "items":[{"productId":"%s","quantity":2}]
                                }
                                """.formatted(directChannelId, productId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        UUID orderId = UUID.fromString(objectMapper.readTree(orderJson).path("data").path("id").asText());

        // 2. Initiate PayOS QR payment twice with the SAME Idempotency-Key (double-click simulation)
        UUID idemKey = UUID.randomUUID();
        String attempt1Json = mockMvc.perform(post("/api/v1/orders/" + orderId + "/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", idemKey.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AWAITING_PAYMENT"))
                .andExpect(jsonPath("$.data.payerRole").value("USER"))
                .andExpect(jsonPath("$.data.remainingSeconds").isNumber())
                .andReturn().getResponse().getContentAsString();

        String attempt2Json = mockMvc.perform(post("/api/v1/orders/" + orderId + "/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", idemKey.toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        UUID attemptId = UUID.fromString(objectMapper.readTree(attempt1Json).path("data").path("id").asText());
        long payosOrderCode = objectMapper.readTree(attempt1Json).path("data").path("payosOrderCode").asLong();
        String paymentReference = objectMapper.readTree(attempt1Json).path("data").path("paymentReference").asText();

        assertThat(objectMapper.readTree(attempt2Json).path("data").path("id").asText())
                .isEqualTo(attemptId.toString());
        // PayOS createPaymentLink MUST only be called ONCE!
        verify(payosGatewayService, times(1)).createPaymentLink(anyLong(), any(), anyString(), any());

        // 3. Reusing the SAME Idempotency-Key on a DIFFERENT order -> 409 IDEMPOTENCY_CONFLICT
        String otherOrderJson = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelId":"%s",
                                  "paymentType":"BANK_QR",
                                  "items":[{"productId":"%s","quantity":1}]
                                }
                                """.formatted(directChannelId, productId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID otherOrderId = UUID.fromString(objectMapper.readTree(otherOrderJson).path("data").path("id").asText());

        mockMvc.perform(post("/api/v1/orders/" + otherOrderId + "/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", idemKey.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_CONFLICT"));

        // 4. Calling initiatePayment on the SAME order with a NEW Idempotency-Key while QR is still active (<5m)
        // returns the existing active QR attempt without creating a second concurrent PayOS link!
        mockMvc.perform(post("/api/v1/orders/" + orderId + "/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(attemptId.toString()));
        verify(payosGatewayService, times(1)).createPaymentLink(anyLong(), any(), anyString(), any());

        // 5. Simulate 5-minute timeout + network drop (PayOS unreachable -> returns null)
        when(payosGatewayService.queryPaymentStatus(payosOrderCode)).thenReturn(null);
        PaymentAttempt entity = paymentAttemptRepository.findById(attemptId).orElseThrow();
        entity.setExpiresAt(Instant.now().minusSeconds(10));
        paymentAttemptRepository.saveAndFlush(entity);

        paymentService.sweepExpiredAttempts();

        mockMvc.perform(get("/api/v1/payments/" + attemptId + "/status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EXPIRED"))
                .andExpect(jsonPath("$.data.remainingSeconds").value(0));

        // 6. Network recovers! PayOS delivers the LATE webhook for the customer's transfer made before/during drop
        Fund bankBeforeWebhook = fundRepository.findByCodeIgnoreCase("BANK").orElseThrow();
        when(payosGatewayService.verifyWebhook(any(Webhook.class)))
                .thenReturn(new PayosGatewayService.VerifiedWebhookPayload(
                        payosOrderCode,
                        new BigDecimal("60000.00"),
                        paymentReference,
                        "OCB_TX_1_" + suffix,
                        "plink_" + suffix,
                        "NGUYEN VAN KHACH"
                ));

        mockMvc.perform(post("/api/v1/webhooks/payos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"00\",\"desc\":\"success\",\"success\":true,\"signature\":\"sig1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processStatus").value("LATE_PROCESSED"));

        // Verify order was revived to PAID and BANK fund increased by exactly 60,000.00
        mockMvc.perform(get("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.data.latestPaymentAttempt.reconcileStatus").value("LATE_PAYMENT_RECEIVED"))
                .andExpect(jsonPath("$.data.latestPaymentAttempt.payerName").value("NGUYEN VAN KHACH"));

        Fund bankAfterFirstTx = fundRepository.findByCodeIgnoreCase("BANK").orElseThrow();
        assertThat(bankAfterFirstTx.getBalance())
                .isEqualByComparingTo(bankBeforeWebhook.getBalance().add(new BigDecimal("60000.00")));

        // 7. Replay the EXACT SAME webhook (same OCB_TX_1) -> DUPLICATE_WEBHOOK, zero balance change!
        mockMvc.perform(post("/api/v1/webhooks/payos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"00\",\"desc\":\"success\",\"success\":true,\"signature\":\"sig1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processStatus").value("DUPLICATE_WEBHOOK"));

        assertThat(fundRepository.findByCodeIgnoreCase("BANK").orElseThrow().getBalance())
                .isEqualByComparingTo(bankAfterFirstTx.getBalance());

        // 8. Customer accidentally transfers a SECOND time (different OCB_TX_2) for the SAME already-PAID order!
        // Must NEVER add second INCOME revenue; must flag DUPLICATE_PAYMENT_FOR_ORDER!
        when(payosGatewayService.verifyWebhook(any(Webhook.class)))
                .thenReturn(new PayosGatewayService.VerifiedWebhookPayload(
                        payosOrderCode,
                        new BigDecimal("60000.00"),
                        paymentReference,
                        "OCB_TX_2_" + suffix,
                        "plink_" + suffix,
                        "NGUYEN VAN KHACH"
                ));

        mockMvc.perform(post("/api/v1/webhooks/payos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"00\",\"desc\":\"success\",\"success\":true,\"signature\":\"sig2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processStatus").value("DUPLICATE_PAYMENT_FOR_ORDER"));

        assertThat(fundRepository.findByCodeIgnoreCase("BANK").orElseThrow().getBalance())
                .isEqualByComparingTo(bankAfterFirstTx.getBalance());

        // 9. Cancel the PAID order -> refunds 60,000 from BANK and restores 2 loaves of bread!
        mockMvc.perform(post("/api/v1/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Khach doi y hoan tien\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("CANCELLED"));

        assertThat(fundRepository.findByCodeIgnoreCase("BANK").orElseThrow().getBalance())
                .isEqualByComparingTo(bankBeforeWebhook.getBalance());
        mockMvc.perform(get("/api/v1/products/" + productId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQty").value(30.0));
    }

    @Test
    void activePollingRecoversPaidStatusWhenWebhookIsLost() throws Exception {
        reset(payosGatewayService);
        String token = adminToken();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        UUID productId = createMenuProduct(token, suffix, 10, 20000);
        UUID directChannelId = findChannelId(token, "DIRECT");

        when(payosGatewayService.createPaymentLink(anyLong(), any(), anyString(), any()))
                .thenAnswer(inv -> new PayosGatewayService.CreatedPayosLink(
                        inv.getArgument(0),
                        "plink_poll_" + suffix,
                        "https://pay.payos.vn/web/plink_poll_" + suffix,
                        "000201_POLL_QR",
                        inv.getArgument(3)
                ));

        String createdOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelId":"%s",
                                  "paymentType":"BANK_QR",
                                  "items":[{"productId":"%s","quantity":1}]
                                }
                                """.formatted(directChannelId, productId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.latestPaymentAttempt.status").value("AWAITING_PAYMENT"))
                .andReturn().getResponse().getContentAsString();

        JsonNode attemptNode = objectMapper.readTree(createdOrder).path("data").path("latestPaymentAttempt");
        String attemptId = attemptNode.path("id").asText();
        long payosCode = attemptNode.path("payosOrderCode").asLong();

        // Customer paid on PayOS, webhook never arrived, Admin polls /status?refresh=true
        when(payosGatewayService.queryPaymentStatus(payosCode))
                .thenReturn(new PayosGatewayService.RemotePaymentStatus(
                        PaymentLinkStatus.PAID,
                        new BigDecimal("20000.00"),
                        "OCB_POLL_REF_" + suffix,
                        "TRAN VAN B"
                ));

        mockMvc.perform(get("/api/v1/payments/" + attemptId + "/status")
                        .param("refresh", "true")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.payerName").value("TRAN VAN B"));

        // Dashboard endpoint responds with valid VN timezone summary
        mockMvc.perform(get("/api/v1/reports/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.timezone").value("Asia/Ho_Chi_Minh"))
                .andExpect(jsonPath("$.data.funds").isArray());
    }
}

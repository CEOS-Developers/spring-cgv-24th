package com.cgvclone.cgv.domain.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.cgvclone.cgv.common.exception.GlobalException;
import com.cgvclone.cgv.common.exception.GlobalExceptionHandler;
import com.cgvclone.cgv.common.logging.RequestLoggingFilter;
import com.cgvclone.cgv.domain.auth.CustomUserDetails;
import com.cgvclone.cgv.domain.purchase.PurchaseStatus;
import com.cgvclone.cgv.domain.purchase.dto.PurchaseResponse;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class ObservabilityTests {
    @Autowired MockMvc mvc;
    private final PaymentConfirmRequest request = new PaymentConfirmRequest("order-123", "secret-payment-key", 1000);

    @Test
    void authenticationFailureHasRequestIdAndErrorCode(CapturedOutput output) throws Exception {
        String id = mvc.perform(get("/api/admin/check").header("Authorization", "Bearer secret-jwt"))
                .andExpect(status().isUnauthorized()).andExpect(header().exists("X-Request-ID"))
                .andReturn().getResponse().getHeader("X-Request-ID");
        assertThat(output.getOut()).contains("http.request.completed", id, "TOKEN_INVALID")
                .doesNotContain("secret-jwt");
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void unexpectedErrorIsSafeAndRequestContextIsCleared(CapturedOutput output) throws Exception {
        standalone().perform(get("/failure").queryParam("token", "secret-query"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
        assertThat(output.getOut()).contains("application.error", "IllegalStateException", "stackTrace",
                        "http.request.completed", "\"status\":500")
                .doesNotContain("secret-exception", "secret-query");
        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
    }

    @Test
    void malformedInputRemainsBadRequest(CapturedOutput output) throws Exception {
        standalone().perform(post("/input").contentType(MediaType.APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest());
        assertThat(output.getOut()).doesNotContain("application.error");
    }

    @Test
    void requestIdsAreUniqueAndClientValueIsNotTrusted() throws Exception {
        String first = mvc.perform(get("/actuator/health").header("X-Request-ID", "client-value"))
                .andExpect(status().isOk()).andReturn().getResponse().getHeader("X-Request-ID");
        String second = mvc.perform(get("/actuator/health"))
                .andReturn().getResponse().getHeader("X-Request-ID");
        assertThat(first).isNotEqualTo("client-value").isNotEqualTo(second);
    }

    @Test
    void timeoutMeansUnknownPaymentResult(CapturedOutput output) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("/v1/payments/confirm"))
                .andRespond(withException(new SocketTimeoutException("secret-timeout")));
        assertThatThrownBy(() -> client(builder).confirm(request)).isInstanceOf(GlobalException.class);
        assertThat(output.getOut()).contains("NETWORK_TIMEOUT", "\"outcome\":\"unknown\"")
                .doesNotContain("secret-payment-key", "secret-timeout");
        server.verify();
    }

    @Test
    void providerErrorBodyIsNeverLogged(CapturedOutput output) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("/v1/payments/confirm"))
                .andRespond(withServerError().body("secret-provider-body"));
        assertThatThrownBy(() -> client(builder).confirm(request)).isInstanceOf(GlobalException.class);
        assertThat(output.getOut()).contains("PROVIDER_HTTP_ERROR", "\"providerHttpStatus\":500")
                .doesNotContain("secret-provider-body", "secret-payment-key");
        server.verify();
    }

    @Test
    void waitingForDepositIsNotLoggedAsApproved(CapturedOutput output) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("/v1/payments/confirm")).andRespond(withSuccess("""
                {"orderId":"order-123","paymentKey":"secret-payment-key","totalAmount":1000,
                 "currency":"KRW","status":"WAITING_FOR_DEPOSIT"}
                """, MediaType.APPLICATION_JSON));
        client(builder).confirm(request);
        assertThat(output.getOut()).contains("waiting_for_deposit").doesNotContain("\"outcome\":\"approved\"",
                "secret-payment-key");
        server.verify();
    }

    @Test
    void responseMismatchIsDistinguishable(CapturedOutput output) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("/v1/payments/confirm")).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client(builder).confirm(request)).isInstanceOf(GlobalException.class);
        assertThat(output.getOut()).contains("RESPONSE_MISMATCH");
        server.verify();
    }

    @Test
    void failedInternalCommitDoesNotLogPaymentUpdated(CapturedOutput output) {
        PaymentOrderService service = mock(PaymentOrderService.class);
        TossPaymentClient provider = mock(TossPaymentClient.class);
        CustomUserDetails user = mock(CustomUserDetails.class);
        when(user.getUserId()).thenReturn(1L);
        when(service.prepare(1L, request)).thenReturn(Optional.empty());
        TossPayment payment = new TossPayment("order-123", "secret-payment-key", 1000, "KRW", "DONE", null, null);
        when(provider.confirm(request)).thenReturn(payment);
        when(service.complete(1L, request, payment)).thenThrow(new IllegalStateException("secret-db"));
        try {
            assertThatThrownBy(() -> new PaymentController(service, provider, mock(CancellationLog.class)).confirm(user, request))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(output.getOut()).contains("payment.order.update_failed", "\"stage\":\"complete\"")
                    .doesNotContain("payment.order.updated", "secret-db", "secret-payment-key");
        } finally {
            MDC.clear();
        }
    }

    @Test
    void completedPaymentIsReusedWithoutProviderCall(CapturedOutput output) {
        PaymentOrderService service = mock(PaymentOrderService.class);
        TossPaymentClient provider = mock(TossPaymentClient.class);
        CustomUserDetails user = mock(CustomUserDetails.class);
        when(user.getUserId()).thenReturn(1L);
        PurchaseResponse result = new PurchaseResponse(1L, 1L, null, 1000, List.of(),
                "order-123", PurchaseStatus.PAID, null);
        when(service.prepare(1L, request)).thenReturn(Optional.of(result));
        try {
            assertThat(new PaymentController(service, provider, mock(CancellationLog.class)).confirm(user, request)).isEqualTo(result);
            verify(provider, never()).confirm(any());
            assertThat(output.getOut()).contains("payment.confirmation.reused").doesNotContain("payment.order.updated");
        } finally {
            MDC.clear();
        }
    }

    private TossPaymentClient client(RestClient.Builder builder) {
        return new TossPaymentClient("test_gck_example", "test_gsk_example", builder.build());
    }

    private MockMvc standalone() {
        return MockMvcBuilders.standaloneSetup(new FailureController())
                .setControllerAdvice(new GlobalExceptionHandler()).addFilters(new RequestLoggingFilter()).build();
    }

    @RestController
    static class FailureController {
        @GetMapping("/failure")
        String fail() { throw new IllegalStateException("secret-exception"); }
        @PostMapping("/input")
        void input(@RequestBody PaymentConfirmRequest request) { }
    }
}

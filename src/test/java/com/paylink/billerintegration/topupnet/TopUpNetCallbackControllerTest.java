package com.paylink.billerintegration.topupnet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.paylink.billerintegration.BillerIntegrationProperties;
import com.paylink.billerintegration.TestProperties;
import com.paylink.payment.port.in.HandleBillerCallbackUseCase;
import com.paylink.payment.port.in.dto.BillerCallbackCommand;
import com.paylink.payment.port.in.dto.CallbackOutcome;
import com.paylink.payment.port.in.dto.CallbackResult;

/** Web-layer test of the TopUpNet callback endpoint, with Payment's callback use case mocked. */
@WebMvcTest(TopUpNetCallbackController.class)
class TopUpNetCallbackControllerTest {

    private static final String SUCCESS = """
            {"requestId":"PL-4001","transactionId":"TUN-000001","status":"SUCCESS","msisdn":"01012345678",
             "amount":50.00,"failureCode":null,"completedAt":"2026-12-17T10:02:00Z"}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private HandleBillerCallbackUseCase callbacks;

    @TestConfiguration
    static class Settings {

        @Bean
        BillerIntegrationProperties billerIntegrationProperties() {
            return TestProperties.topupnet("http://unused", "");
        }
    }

    private ResultActions send(String token, String body) throws Exception {
        var request = post("/api/v1/callbacks/topupnet").contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            request.header("X-TopUpNet-Token", token);
        }
        return mvc.perform(request);
    }

    @Test
    void successIsTranslatedAndHandedToPayment() throws Exception {
        when(callbacks.handle(any())).thenReturn(CallbackResult.PROCESSED);

        send("test-token", SUCCESS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("PROCESSED"));

        ArgumentCaptor<BillerCallbackCommand> command = ArgumentCaptor.forClass(BillerCallbackCommand.class);
        verify(callbacks).handle(command.capture());
        assertThat(command.getValue()).isEqualTo(new BillerCallbackCommand("TOPUPNET", "TUN-000001:SUCCESS",
                "PL-4001", CallbackOutcome.SUCCESS, "TUN-000001", null, null));
    }

    @Test
    void failureCarriesTopUpNetsCodeAndAPayLinkMessage() throws Exception {
        when(callbacks.handle(any())).thenReturn(CallbackResult.PROCESSED);

        send("test-token", SUCCESS.replace("\"SUCCESS\"", "\"FAILED\"")
                .replace("\"failureCode\":null", "\"failureCode\":\"NUMBER_NOT_ELIGIBLE\""))
                .andExpect(status().isOk());

        ArgumentCaptor<BillerCallbackCommand> command = ArgumentCaptor.forClass(BillerCallbackCommand.class);
        verify(callbacks).handle(command.capture());
        assertThat(command.getValue().outcome()).isEqualTo(CallbackOutcome.FAILED);
        assertThat(command.getValue().callbackId()).isEqualTo("TUN-000001:FAILED");
        assertThat(command.getValue().errorCode()).isEqualTo("NUMBER_NOT_ELIGIBLE");
        assertThat(command.getValue().message()).isEqualTo("TopUpNet could not top up this number");
    }

    @Test
    void duplicateIsStill200SoTopUpNetStopsResending() throws Exception {
        when(callbacks.handle(any())).thenReturn(CallbackResult.DUPLICATE_IGNORED);

        send("test-token", SUCCESS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("DUPLICATE_IGNORED"));
    }

    @Test
    void missingOrWrongTokenIs401AndNothingIsApplied() throws Exception {
        send(null, SUCCESS).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CALLBACK_TOKEN"));
        send("wrong", SUCCESS).andExpect(status().isUnauthorized());

        verify(callbacks, never()).handle(any());
    }

    @Test
    void unknownStatusIs400() throws Exception {
        send("test-token", SUCCESS.replace("\"SUCCESS\"", "\"MAYBE\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CALLBACK"));

        verify(callbacks, never()).handle(any());
    }
}

package com.paylink.wallet.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.wallet.port.in.GetTransactionHistoryUseCase;
import com.paylink.wallet.port.in.GetWalletBalanceUseCase;
import com.paylink.wallet.port.in.TopUpWalletUseCase;
import com.paylink.wallet.port.in.dto.BalanceView;

/** Web-layer test: JSON shape, header and validation, without a database. */
@WebMvcTest(WalletController.class)
class WalletControllerTest {

    private static final UUID WALLET = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetWalletBalanceUseCase getBalance;

    @MockitoBean
    private GetTransactionHistoryUseCase getHistory;

    @MockitoBean
    private TopUpWalletUseCase topUp;

    @Test
    void balanceIsWrittenAsAmountAndCurrencyOnly() throws Exception {
        when(getBalance.getBalance(WALLET)).thenReturn(new BalanceView(WALLET, Money.egp("147.50"),
                Money.egp("352.50"), Money.egp("500.00")));

        mockMvc.perform(get("/api/v1/wallets/{id}/balance", WALLET))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available.amount").value(147.50))
                .andExpect(jsonPath("$.available.currency").value("EGP"))
                .andExpect(jsonPath("$.available.zero").doesNotExist())
                .andExpect(jsonPath("$.held.negative").doesNotExist());
    }

    @Test
    void declinedCardIs422WithItsCode() throws Exception {
        when(topUp.topUp(any())).thenThrow(new DomainException("CARD_DECLINED", "card declined"));

        mockMvc.perform(post("/api/v1/wallets/{id}/top-ups", WALLET)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50,\"source\":\"CARD\",\"cardNumber\":\"4000000000000002\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CARD_DECLINED"));
    }

    @Test
    void topUpNeedsTheActorHeaderAndAPositiveAmount() throws Exception {
        mockMvc.perform(post("/api/v1/wallets/{id}/top-ups", WALLET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50,\"source\":\"CARD\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/wallets/{id}/top-ups", WALLET)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":-5,\"source\":\"CARD\"}"))
                .andExpect(status().isBadRequest());
    }
}

package com.asfia.walletSystem.controller;

import com.asfia.walletSystem.dto.BalanceResponse;
import com.asfia.walletSystem.dto.TransactionResponse;
import com.asfia.walletSystem.enums.TransactionStatus;
import com.asfia.walletSystem.enums.TransactionType;
import com.asfia.walletSystem.service.WalletService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WalletController.class)
@AutoConfigureMockMvc(addFilters = false)
// Security filters are switched off (addFilters = false),
// so these tests focus on the controller: routing, validation, JSON
// and that the logged-in email are passed to the service.
// The logged-in user is supplied with .principal(...).

public class WalletControllerTest {

    private static final String Email = "alice@test.com";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WalletService walletService;

    private final Principal alice =
            new UsernamePasswordAuthenticationToken
                    (Email, null, List.of());

    private TransactionResponse txResponse
            (TransactionType type, String amount, String BalanceAfter) {

        return new TransactionResponse(1L, type,
                new BigDecimal(amount), TransactionStatus.SUCCESS,
                LocalDateTime.now(), new BigDecimal(BalanceAfter));
    }

    private static boolean sameAmount(BigDecimal actual, String expected) {
        return actual != null &&
                actual.compareTo(new BigDecimal(expected)) == 0;
    }

    //                                  BALANCE

    @Test
    @DisplayName("GET /balance returns the logged-in user's balance ")
    void balance_ok() throws Exception {
        when(walletService.getBalance(Email))
                .thenReturn(new BalanceResponse(
                        new BigDecimal("250.00"), "ACTIVE"));

        mockMvc.perform(get("/api/wallet/balance").principal(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(250.00))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    //                                  DEPOSIT

    @Test
    @DisplayName("POST /deposit with a valid amount returns 200 and passes the user's email")
    void deposit_ok() throws Exception {
        when(walletService.deposit(eq(Email), any(BigDecimal.class)))
                .thenReturn(txResponse(TransactionType.DEPOSIT,
                        "50.00", "150.00"));

        mockMvc.perform(post("/api/wallet/deposit")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 50.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type")
                        .value("DEPOSIT"))
                .andExpect(jsonPath("$.status")
                        .value("SUCCESS"))
                .andExpect(jsonPath("$.balanceAfter")
                        .value(150.00));

        verify(walletService).deposit(eq(Email),
                argThat(a -> sameAmount(a, "50.00")));
    }

    @Test
    @DisplayName("POST /deposit with amount 0 is rejected with 400")
    void deposit_zeroAmount() throws Exception {
        mockMvc.perform(post("/api/wallet/deposit")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 0}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }

    @Test
    @DisplayName("POST /deposit with a missing amount is rejected with 400")
    void deposit_negativeAmount() throws Exception {
        mockMvc.perform(post("/api/wallet/deposit")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": -10}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }

    @Test
    @DisplayName("POST /deposit with missing amount is rejected with 400")
    void deposit_missingAmount() throws Exception {
        mockMvc.perform(post("/api/wallet/deposit")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }

    @Test
    @DisplayName("POST /deposit with malformed json returns 400")
    void deposit_malformedJson() throws Exception {
        mockMvc.perform(post("/api/wallet/deposit")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("not json"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }

    //                                      WITHDRAW

    @Test
    @DisplayName("POST /withdraw with a valid amount returns 200")
    void withdraw_ok() throws Exception {

        when(walletService.withdraw(eq(Email), any(BigDecimal.class)))
                .thenReturn(txResponse(TransactionType.WITHDRAW,
                        "30.00", "70.00");
                mockMvc.perform(post("/api/wallet/withdraw")
                        .principal(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 30.00}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.type")
                                .value("WITHDRAW"))
                        .andExpect(jsonPath("$.balanceAfter")
                                .value(70.00));
    }

    @Test
    @DisplayName("POST /withdraw with amount 0 is rejected with 400")
    void withdraw_zeroAmount() throws Exception {
        mockMvc.perform(post("/api/wallet/withdraw")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 0}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }
}

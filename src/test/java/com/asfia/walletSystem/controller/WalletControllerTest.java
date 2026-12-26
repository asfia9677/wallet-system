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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}

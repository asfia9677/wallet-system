package com.asfia.walletSystem.controller;

import com.asfia.walletSystem.dto.BalanceResponse;
import com.asfia.walletSystem.dto.TransactionResponse;
import com.asfia.walletSystem.dto.TransferRequest;
import com.asfia.walletSystem.enums.TransactionStatus;
import com.asfia.walletSystem.enums.TransactionType;
import com.asfia.walletSystem.security.CustomUserDetailsService;
import com.asfia.walletSystem.security.JwtService;
import com.asfia.walletSystem.service.WalletService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Security filters are switched off (addFilters = false),
// so these tests focus on the controller: routing, validation, JSON
// and that the logged-in email are passed to the service.
// The logged-in user is supplied with .principal(...).


@WebMvcTest(WalletController.class)
@AutoConfigureMockMvc(addFilters = false)
public class WalletControllerTest {

    private static final String Email = "alice@test.com";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WalletService walletService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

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
                        "30.00", "70.00"));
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

    //                                      TRANSFER

    @Test
    @DisplayName("POST /transfer with a valid body returns 200")
    void transfer_ok() throws Exception {
        when(walletService.transfer(eq(Email), any(TransferRequest.class)))
                .thenReturn(txResponse(TransactionType.TRANSFER,
                        "20.00", "80.00"));

        mockMvc.perform(post("/api/wallet/transfer")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toEmail\": \"bob@test.com\", \"amount\": 20.00 }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type")
                        .value("TRANSFER"))
                .andExpect(jsonPath("$.balanceAfter")
                        .value(80.00));

        ArgumentCaptor<TransferRequest> captor =
                ArgumentCaptor.forClass(TransferRequest.class);

        verify(walletService).transfer(eq(Email), captor.capture());


        assertThat(captor.getValue().toEmail())
                .isEqualTo("bob@test.com");
        assertThat(captor.getValue().amount())
                .isEqualByComparingTo("20.00");
    }

    @Test
    @DisplayName("POST /transfer with amount 0 is rejected with 400")
    void transfer_zeroAmount() throws Exception {
        mockMvc.perform(post("/api/wallet/transfer")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toEmail\": \"bob@test.com\" ,\"amount\": 0}"))
                .andExpect(status().isBadRequest());

        verify(walletService, never()).transfer(any(), any());
    }

    @Test
    @DisplayName("POST /transfer with a blank recipient email is rejected with 400")
    void transfer_blankRecipient() throws Exception {
        mockMvc.perform(post("/api/wallet/transfer")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toEmail\": \"\", \"amount\": 10.00}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }

    @Test
    @DisplayName("POST /transfer with a missing recipient returns 400")
    void transfer_missingRecipient() throws Exception {
        mockMvc.perform(post("/api/wallet/transfer")
                .principal(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 10.00}"))
                .andExpect(status().isBadRequest());

        verify(walletService, never()).transfer(any(), any());
    }

    //                                  TRANSACTIONS
    @Test
    @DisplayName("GET /transactions uses default paging: size 10, sorted by createdAt DESC")
    void history_defaultPaging() throws Exception {

        Page<TransactionResponse> page = new PageImpl<>(List.of(
                txResponse(TransactionType.DEPOSIT, "25.00", "125.00")),
                PageRequest.of(0, 10), 1);

        when(walletService.getTransactionHistory(eq(Email), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/wallet/transactions")
                .principal(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type")
                        .value("DEPOSIT"))
                .andExpect(jsonPath("$.content[0].amount")
                        .value(25.00))
                .andExpect(jsonPath("$.totalElements")
                        .value(1));

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(walletService).getTransactionHistory(eq(Email), captor.capture());

        Pageable used = captor.getValue();

        assertThat(used.getPageNumber()).isEqualTo(0);
        assertThat(used.getPageSize()).isEqualTo(10);
    }

    @Test
    @DisplayName("GET /transactions?page=1&size=5 passes the requested page and size")
    void history_customPaging() throws Exception {
        when(walletService.getTransactionHistory(eq(Email),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(),
                        PageRequest.of(1, 5), 0));

        mockMvc.perform(get("/api/wallet/transactions")
                .param("page", "1")
                .param("size", "5")
                .principal(alice))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(walletService).getTransactionHistory(eq(Email), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
    }
}

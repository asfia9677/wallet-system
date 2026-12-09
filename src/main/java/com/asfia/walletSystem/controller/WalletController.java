package com.asfia.walletSystem.controller;

import com.asfia.walletSystem.dto.AmountRequest;
import com.asfia.walletSystem.dto.BalanceResponse;
import com.asfia.walletSystem.dto.TransactionResponse;
import com.asfia.walletSystem.dto.TransferRequest;
import com.asfia.walletSystem.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    // authentication.getName() is the logged-in user's email
    // taken from the JWT, so a user can only ever reach their own wallet.

    @GetMapping("/balance")
    public ResponseEntity<BalanceResponse>
    balance(Authentication authentication) {
        return ResponseEntity.ok
                (walletService.getBalance(authentication.getName()));
    }

    @GetMapping("/transactions")
    public ResponseEntity<Page<TransactionResponse>> getTransactionHistory(
            Authentication authentication,
            @PageableDefault(size = 10,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return
                ResponseEntity
                        .ok(walletService.getTransactionHistory
                                (authentication.getName(),
                                pageable));
    }

    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse>
    deposit(Authentication authentication,
            @Valid @RequestBody AmountRequest request) {

        return ResponseEntity.ok
                (walletService.deposit(authentication.getName(),
                        request.amount()));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse>
    withdraw(Authentication authentication, @Valid @RequestBody AmountRequest request) {

        return ResponseEntity.ok
                (walletService.withdraw(authentication.getName(),
                        request.amount()));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse>
    transfer(Authentication authentication, @Valid @RequestBody TransferRequest request) {

        return ResponseEntity.ok(walletService.transfer(authentication.getName(), request));
    }
}

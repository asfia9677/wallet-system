package com.asfia.walletSystem.service;

import com.asfia.walletSystem.dto.TransactionResponse;
import com.asfia.walletSystem.dto.WalletResponse;
import com.asfia.walletSystem.entity.Transaction;
import com.asfia.walletSystem.repository.TransactionRepository;
import com.asfia.walletSystem.repository.UserRepository;
import com.asfia.walletSystem.repository.WalletRepository;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@AllArgsConstructor
@Service
public class AdminService {


    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<WalletResponse> getAllWallets() {
        return walletRepository.findAll().stream()
                .map(wallet -> new WalletResponse(
                        wallet.getId(),
                        wallet.getUser().getId(),
                        wallet.getUser().getEmail(),
                        wallet.getBalance(),
                        wallet.getStatus()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse>
    getAllTransactions(Pageable pageable) {
        return transactionRepository.findAll(pageable)
                .map(this::toResponse);
    }

    private TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getCreatedAt(),
                null
        );
    }
}

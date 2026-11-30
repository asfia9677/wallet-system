package com.asfia.walletSystem.service;

import com.asfia.walletSystem.dto.BalanceResponse;
import com.asfia.walletSystem.dto.TransactionResponse;
import com.asfia.walletSystem.dto.TransferRequest;
import com.asfia.walletSystem.entity.Transaction;
import com.asfia.walletSystem.entity.Wallet;
import com.asfia.walletSystem.enums.TransactionStatus;
import com.asfia.walletSystem.enums.TransactionType;
import com.asfia.walletSystem.enums.WalletStatus;
import com.asfia.walletSystem.exception.InsuffecientBalanceException;
import com.asfia.walletSystem.exception.WalletInactiveException;
import com.asfia.walletSystem.exception.WalletNotFoundException;
import com.asfia.walletSystem.repository.TransactionRepository;
import com.asfia.walletSystem.repository.WalletRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;

    public WalletService(WalletRepository walletRepository, TransactionRepository transactionRepository) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public BalanceResponse getBalance(String email) {
        Wallet wallet = walletRepository.findByUserEmail(email)
                .orElseThrow(WalletNotFoundException::new);

        return new BalanceResponse(wallet.getBalance(), wallet.getStatus().name());
    }

    @Transactional(noRollbackFor = WalletInactiveException.class)
    public TransactionResponse deposit
            (String email, BigDecimal amount) {

        Wallet wallet = walletRepository.findByUserEmailForUpdate(email)
                .orElseThrow(WalletNotFoundException::new);

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            saveTransaction(TransactionType.DEPOSIT,
                            amount,
                            TransactionStatus.FAILED,
                            null,
                            wallet);
            throw new WalletInactiveException();
        }

        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);

        Transaction saved = saveTransaction(TransactionType.DEPOSIT,
                amount,
                TransactionStatus.SUCCESS,
                null,
                wallet);

        return toResponse(saved, wallet.getBalance());
    }

    @Transactional(noRollbackFor = {WalletInactiveException.class,
    InsuffecientBalanceException.class})
    public TransactionResponse withdraw(String email, BigDecimal amount) {

        Wallet wallet = walletRepository.findByUserEmailForUpdate(email)
                .orElseThrow(WalletNotFoundException::new);

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            saveTransaction(TransactionType.WITHDRAW,
                    amount,
                    TransactionStatus.FAILED,
                    wallet,
                    null);

            throw new WalletInactiveException();
        }

        if (wallet.getBalance().compareTo(amount) < 0) {
            saveTransaction(TransactionType.WITHDRAW,
                    amount,
                    TransactionStatus.FAILED,
                    wallet,
                    null);

            throw new InsuffecientBalanceException();
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepository.save(wallet);

        Transaction saved = saveTransaction(TransactionType.WITHDRAW,
                amount,
                TransactionStatus.SUCCESS,
                wallet,
                null);

        return toResponse(saved, wallet.getBalance());
    }

    // The whole method is one database transaction : the debit, the credit
    // and the transaction record are all saved together or none of them are.

//    @Transactional(noRollbackFor = {WalletInactiveException.class,
//            InsuffecientBalanceException.class})
//    public TransactionResponse
//    transfer(String senderEmail, TransferRequest request) {
//
//        String recipientEmail = request.toEmail().trim().toLowerCase();
//        BigDecimal amount = request.amount();
//
//        Long senderId = walletRepository;
//    }

    private TransactionResponse toResponse(Transaction
            transaction, BigDecimal balanceAfter) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getCreatedAt(),
                balanceAfter
        );
    }

    private Transaction saveTransaction(TransactionType type,
                                        BigDecimal amount,
                                        TransactionStatus status,
                                        Wallet source,
                                        Wallet destination) {

        Transaction transaction = new Transaction();
        transaction.setType(type);
        transaction.setAmount(amount);
        transaction.setStatus(status);
        transaction.setSourceWallet(source);
        transaction.setDestinationWallet(destination);

        return transactionRepository.save(transaction);
    }
}

package com.asfia.walletSystem.service;

import com.asfia.walletSystem.dto.BalanceResponse;
import com.asfia.walletSystem.dto.TransactionResponse;
import com.asfia.walletSystem.dto.TransferRequest;
import com.asfia.walletSystem.dto.WalletResponse;
import com.asfia.walletSystem.entity.Transaction;
import com.asfia.walletSystem.entity.User;
import com.asfia.walletSystem.entity.Wallet;
import com.asfia.walletSystem.enums.TransactionStatus;
import com.asfia.walletSystem.enums.TransactionType;
import com.asfia.walletSystem.enums.WalletStatus;
import com.asfia.walletSystem.exception.*;
import com.asfia.walletSystem.repository.TransactionRepository;
import com.asfia.walletSystem.repository.UserRepository;
import com.asfia.walletSystem.repository.WalletRepository;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public WalletService(WalletRepository walletRepository, TransactionRepository transactionRepository, UserRepository userRepository) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public BalanceResponse getBalance(String email) {
        Wallet wallet = walletRepository.findByUserEmail(email)
                .orElseThrow(WalletNotFoundException::new);

        return new BalanceResponse(wallet.getBalance(),
                wallet.getStatus().name());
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

    @Transactional(noRollbackFor = {WalletInactiveException.class,
            InsuffecientBalanceException.class})
    public TransactionResponse
    transfer(String senderEmail, TransferRequest request) {

        String recipientEmail = request
                .toEmail()
                .trim()
                .toLowerCase();

        BigDecimal amount = request.amount();

        Long senderId =
                walletRepository.findWalletIdByUserEmail(senderEmail)
                .orElseThrow(WalletNotFoundException::new);

        Long recipientId =
                walletRepository.findWalletIdByUserEmail(recipientEmail)
                .orElseThrow(RecipientNotFoundException::new);

        if (senderId.equals(recipientId)) {
            throw new SelfTransferException();
        }

        //Always lock the wallet with the smaller id first.
        //If A->B and B->A happen at the same time, both requests lock in the same order,
        //So they can't deadlock.

        Long firstId = Math.min(senderId, recipientId);
        Long secondId = Math.max(senderId, recipientId);

        Wallet first = walletRepository.findByIdForUpdate(firstId)
                .orElseThrow(WalletNotFoundException::new);
        Wallet second = walletRepository.findByIdForUpdate(secondId)
                .orElseThrow(WalletNotFoundException::new);

        Wallet sender = senderId.equals(firstId) ? first : second;
        Wallet recipient = senderId.equals(firstId) ? second : first;

        if (sender.getStatus() != WalletStatus.ACTIVE ||
                recipient.getStatus() != WalletStatus.ACTIVE) {

            saveTransaction(TransactionType.TRANSFER,
                    amount,
                    TransactionStatus.FAILED,
                    sender,
                    recipient);
            throw new InsuffecientBalanceException();
        }

        if (sender.getBalance().compareTo(amount) < 0) {
            saveTransaction(TransactionType.TRANSFER,
                    amount,
                    TransactionStatus.FAILED,
                    sender,
                    recipient);
            throw new InsuffecientBalanceException();
        }

        sender.setBalance(sender.getBalance().subtract(amount));
        recipient.setBalance(recipient.getBalance().add(amount));

        walletRepository.save(sender);
        walletRepository.save(recipient);

        Transaction saved = saveTransaction(
                TransactionType.TRANSFER,
                amount,
                TransactionStatus.SUCCESS,
                sender,
                recipient);
        return toResponse(saved, sender.getBalance());
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse>
    getTransactionHistory(String email, Pageable pageable) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(RecipientNotFoundException::new);

        Wallet wallet = walletRepository.findByUserId(user.getId())
                .orElseThrow(WalletNotFoundException::new);

        Page<Transaction> transactions = transactionRepository
                .findBySourceWalletIdOrDestinationWalletIdOrderByCreatedAtDesc(
                        wallet.getId(), wallet.getId(), pageable
                );

        return transactions.map(this::toResponse);

    }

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

    private TransactionResponse toResponse(Transaction transaction) {
        return toResponse(transaction, null);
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

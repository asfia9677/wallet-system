package com.asfia.walletSystem.service;

import com.asfia.walletSystem.dto.BalanceResponse;
import com.asfia.walletSystem.dto.TransactionResponse;
import com.asfia.walletSystem.dto.TransferRequest;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private WalletService walletService;

    private static final String Alice = "alice@example.com";
    private static final String Bob = "bob@example.com";

    //                          HELPERS

    private Wallet wallet
            (Long id, String balance, WalletStatus status) {

        Wallet w = new Wallet();
        w.setId(id);
        w.setBalance(new BigDecimal(balance));
        w.setStatus(status);

        return w;
    }

//     saveTransaction returns transactionRepo.save() and a mock
//     returns null by default, so tests that save a transaction call this
//     to return the saved object.
    private void stubTransactionSave() {

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Transaction capturedTransaction() {
        ArgumentCaptor<Transaction> captor =
                ArgumentCaptor.forClass(Transaction.class);

        verify(transactionRepository).save(captor.capture());
        return captor.getValue();
    }

    //                      getBalance

    @Test
    @DisplayName("getBalance returns balance and status of the user's wallet")
    void getBalance_success() {

        Wallet w = wallet(1L, "250.00", WalletStatus.ACTIVE);
        when(walletRepository.findByUserEmail(Alice))
                .thenReturn(Optional.of(w));

        BalanceResponse response = walletService.getBalance(Alice);

        assertThat(response.balance())
                .isEqualByComparingTo("250.00");
        assertThat(response.status())
                .isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("getBalance throws when the user has no wallet")
    void getBalance_walletNotFound(){
        // Alice does not have a wallet(Optional.empty()).
        // So if the method calls, it should throw an exception.
        when(walletRepository.findByUserEmail(Alice))
                .thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class,
                () -> walletService.getBalance(Alice));
    }

    //                          deposit

    @Test
    @DisplayName("deposit adds to balance and records a success transaction")
    void deposit_success() {

        Wallet w = wallet(1L, "100.00", WalletStatus.ACTIVE);
        when(walletRepository.findByUserEmailForUpdate(Alice))
                .thenReturn(Optional.of(w));
        stubTransactionSave();

        TransactionResponse response = walletService.deposit
                (Alice, new BigDecimal("50.00"));

        assertThat(w.getBalance()).isEqualByComparingTo("150.00");
        verify(walletRepository).save(w);

        Transaction saved = capturedTransaction();
        assertThat(saved.getType())
                .isEqualTo(TransactionType.DEPOSIT);
        assertThat(saved.getStatus())
                .isEqualTo(TransactionStatus.SUCCESS);
        assertThat(saved.getAmount())
                .isEqualByComparingTo("50.00");
        assertThat(saved.getDestinationWallet())
                .isSameAs(w);
        assertThat(saved.getSourceWallet())
                .isNull();
        assertThat(response.balanceAfter())
                .isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("deposit into an inactive Wallet saves a FAILED transaction")
    void deposit_inactiveWallet() {

        Wallet w = wallet(1L, "100.00", WalletStatus.INACTIVE);
        when(walletRepository.findByUserEmailForUpdate(Alice))
                .thenReturn(Optional.of(w));
        stubTransactionSave();

        assertThrows(WalletInactiveException.class,
                () -> walletService.deposit(Alice, new BigDecimal("50.00")));
        assertThat(w.getBalance())
                .isEqualByComparingTo("100.00");

        verify(walletRepository, never()).save(any());

        assertThat(capturedTransaction().getStatus())
                .isEqualTo(TransactionStatus.FAILED);
    }
    @Test
    @DisplayName("deposit throws when wallet is not found")
    void deposit_walletNotFound() {

        when(walletRepository.findByUserEmailForUpdate(Alice))
                .thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class,
                () -> walletService.deposit(Alice, new BigDecimal("50.00")));

        verify(transactionRepository, never()).save(any());
    }

    //                               withdraw

    @Test
    @DisplayName("withdraw subtracts from balance and records a SUCCESS transaction")
    void withdraw_success() {
        Wallet w = wallet(1L, "100.00", WalletStatus.ACTIVE);
        when(walletRepository.findByUserEmailForUpdate(Alice))
                .thenReturn(Optional.of(w));
        stubTransactionSave();

        TransactionResponse response =
                walletService.withdraw(Alice, new BigDecimal("40.00"));

        assertThat(w.getBalance())
                .isEqualByComparingTo("60.00");
        verify(walletRepository).save(w);

        Transaction saved = capturedTransaction();
        assertThat(saved.getType())
                .isEqualTo(TransactionType.WITHDRAW);
        assertThat(saved.getStatus())
                .isEqualTo(TransactionStatus.SUCCESS);
        assertThat(saved.getSourceWallet())
                .isSameAs(w);
        assertThat(response.balanceAfter()).isEqualByComparingTo("60.00");
    }
    @Test
    @DisplayName("withdraw of the exact balance is allowed and leaves 0")
    void withdraw_exactbalance() {

        Wallet w = wallet(1L, "100.00", WalletStatus.ACTIVE);
        when(walletRepository.findByUserEmailForUpdate(Alice))
                .thenReturn(Optional.of(w));
        stubTransactionSave();

        walletService.withdraw(Alice, new BigDecimal("100.00"));

        assertThat(w.getBalance())
                .isEqualByComparingTo("0.00");
    }
    @Test
    @DisplayName
            ("withdraw more than the balance saves FAILED, throws, balance unchanged")
    void withdraaw_insufficientBalance() {

        Wallet w = wallet(1L, "100.00", WalletStatus.ACTIVE);
        when(walletRepository.findByUserEmailForUpdate(Alice))
                .thenReturn(Optional.of(w));
        stubTransactionSave();

        assertThrows(InsufficientBalanceException.class,
                () -> walletService.withdraw(Alice, new BigDecimal("100.10")));

        assertThat(w.getBalance())
                .isEqualByComparingTo("100.00");

        verify(walletRepository, never()).save(any());

        assertThat(capturedTransaction().getStatus())
                .isEqualTo(TransactionStatus.FAILED);
    }

    @Test
    @DisplayName("withdraw from an inactive wallet saves FAILED and throws")
    void withdraw_inactiveWallet() {

        Wallet w = wallet(1L, "100.00", WalletStatus.INACTIVE);
        when(walletRepository.findByUserEmailForUpdate(Alice))
                .thenReturn(Optional.of(w));
        stubTransactionSave();

        assertThrows(WalletInactiveException.class,
                () -> walletService.withdraw(Alice, new BigDecimal("10.00")));

        assertThat(w.getBalance()).isEqualByComparingTo("100.00");
        assertThat(capturedTransaction().getStatus())
                .isEqualTo(TransactionStatus.FAILED);
    }

    //                                 transfer

    @Test
    @DisplayName("transfer moves money and records one SUCCESS transaction")
    void transfer_success() {

        Wallet sender = wallet(1L, "500.00", WalletStatus.ACTIVE);
        Wallet recipient = wallet(2L, "100.00", WalletStatus.ACTIVE);

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.of(1L));
        when(walletRepository.findWalletIdByUserEmail(Bob))
                .thenReturn(Optional.of(2L));
        when(walletRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(sender));
        when(walletRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(recipient));
        stubTransactionSave();

        TransactionResponse response = walletService.transfer
                (Alice, new TransferRequest(Bob, new BigDecimal("200.00")));

        assertThat(sender.getBalance())
                .isEqualByComparingTo("300.00");
        assertThat(recipient.getBalance()).isEqualByComparingTo("300.00");

        verify(walletRepository).save(sender);
        verify(walletRepository).save(recipient);

        Transaction saved = capturedTransaction();

        assertThat(saved.getType())
                .isEqualTo(TransactionType.TRANSFER);
        assertThat(saved.getStatus())
                .isEqualTo(TransactionStatus.SUCCESS);
        assertThat(saved.getSourceWallet())
                .isSameAs(sender);
        assertThat(saved.getDestinationWallet())
                .isSameAs(recipient);

        // response shows the sender's balance after the transfer.
        assertThat(response.balanceAfter())
                .isEqualByComparingTo("300.00");
    }

    @Test
    @DisplayName("transfer trims and lowercases the recipient email")
    void transfer_normalisesRecipientEmail() {
        Wallet sender = wallet(1L, "500.00", WalletStatus.ACTIVE);
        Wallet recipient = wallet(2L, "100.00", WalletStatus.ACTIVE);

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.of(1L));
        when(walletRepository.findWalletIdByUserEmail(Bob))
                .thenReturn(Optional.of(2L));
        when(walletRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(sender));
        when(walletRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(recipient));
        stubTransactionSave();

        walletService.transfer(Alice,
                new TransferRequest
                        ("bob@example.com", new BigDecimal("10.00")));

        verify(walletRepository).findWalletIdByUserEmail(Bob);
    }

    @Test
    @DisplayName("transfer to your own wallet throws SelfTransferException")
    void transfer_toSelf() {

        when(walletRepository.findWalletIdByUserEmail(Alice)).thenReturn(Optional.of(1L));

        assertThrows(SelfTransferException.class,
                () -> walletService.transfer
                        (Alice, new TransferRequest(Alice, new BigDecimal("10.00"))));

        verify(walletRepository, never()).findByIdForUpdate(any());
        verify(walletRepository, never()).save(any());
    }

    @Test
    @DisplayName("transfer to an unknown recipient throws RecipientNotFoundException")
    void transfer_recipientNotFound() {

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.of(1L));
        when(walletRepository.findWalletIdByUserEmail(Bob))
                .thenReturn(Optional.empty());

        assertThrows(RecipientNotFoundException.class,
                () -> walletService.transfer(Alice, new
                        TransferRequest(Bob, new BigDecimal("10.00"))));

        verify(walletRepository, never()).save(any());
    }

    @Test
    @DisplayName("transfer throws when the sender has no wallet")
    void transfer_senderNotFound() {

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class,
                () -> walletService.transfer(Alice, new
                        TransferRequest(Bob, new BigDecimal("10.00"))));
    }

    @Test
    @DisplayName("transfer locks the wallet with the smaller id first(deadlock prevention)")
    void transfer_locksInIdOrder() {
        // sender has the bigger id, so the recipient (id 1) must be locked first

        Wallet sender = wallet(2L, "500.00", WalletStatus.ACTIVE);
        Wallet recipient = wallet(1L, "100.00", WalletStatus.ACTIVE);

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.of(2L));
        when(walletRepository.findWalletIdByUserEmail(Bob))
                .thenReturn(Optional.of(1L));
        when(walletRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(recipient));
        when(walletRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(sender));
        stubTransactionSave();

        walletService.transfer(Alice, new
                TransferRequest(Bob, new BigDecimal("50.00")));

        InOrder order = inOrder(walletRepository);
        order.verify(walletRepository).findByIdForUpdate(1L);
        order.verify(walletRepository).findByIdForUpdate(2L);
        assertThat(sender.getBalance())
                .isEqualByComparingTo("450.00");
        assertThat(recipient.getBalance())
                .isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("transfer with insufficient balance saves FAILED, throws, no balance changes")
    void transfer_insufficientBalance() {
        Wallet sender = wallet(1L, "50.00", WalletStatus.ACTIVE);
        Wallet recipient = wallet(2L, "100.00", WalletStatus.ACTIVE);

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.of(1L));
        when(walletRepository.findWalletIdByUserEmail(Bob))
                .thenReturn(Optional.of(2L));
        when(walletRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(sender));
        when(walletRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(recipient));
        stubTransactionSave();

        assertThrows(InsufficientBalanceException.class,
                () -> walletService.transfer(Alice, new
                        TransferRequest(Bob, new BigDecimal("200.00"))));

        assertThat(sender.getBalance())
                .isEqualByComparingTo("50.00");
        assertThat(recipient.getBalance())
                .isEqualByComparingTo("100.00");
        verify(walletRepository, never()).save(any());

        assertThat(capturedTransaction().getStatus())
                .isEqualTo(TransactionStatus.FAILED);
    }

    @Test
    @DisplayName("transfer from an inactive sender saves FAILED and throws WalletInactiveException")
    void transfer_inactiveSender() {
        Wallet sender = wallet(1L, "100.00", WalletStatus.INACTIVE);
        Wallet recipient = wallet(2L, "100.00", WalletStatus.ACTIVE);

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.of(1L));
        when(walletRepository.findWalletIdByUserEmail(Bob))
                .thenReturn(Optional.of(2L));
        when(walletRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(sender));
        when(walletRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(recipient));
        stubTransactionSave();

        assertThrows(WalletInactiveException.class,
                () -> walletService.transfer(Alice, new
                        TransferRequest(Bob, new BigDecimal("50.00"))));

        assertThat(capturedTransaction().getStatus())
                .isEqualTo(TransactionStatus.FAILED);

        verify(walletRepository, never()).save(any());
    }

    @Test
    @DisplayName("transfer to an inactive recepient saves FAILED and throws WalletInactiveException")
    void transfer_InactiveRecipient() {
        Wallet sender = wallet(1L, "100.00", WalletStatus.ACTIVE);
        Wallet recipient = wallet(2L, "100.00", WalletStatus.INACTIVE);

        when(walletRepository.findWalletIdByUserEmail(Alice))
                .thenReturn(Optional.of(1L));
        when(walletRepository.findWalletIdByUserEmail(Bob))
                .thenReturn(Optional.of(2L));
        when(walletRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(sender));
        when(walletRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(recipient));
        stubTransactionSave();

        assertThrows(WalletInactiveException.class,
                () -> walletService.transfer(Alice, new
                        TransferRequest(Bob, new BigDecimal("50.00"))));

        assertThat(sender.getBalance())
                .isEqualByComparingTo("100.00");

        verify(walletRepository, never()).save(any());
    }

    //                             getTransactionHistory

    @Test
    @DisplayName("getTransactionHistory returns the wallet's transactions as responses")
    void history_success() {

        User user = mock(User.class);

        Wallet w = wallet(1L, "100.00", WalletStatus.ACTIVE);
        when(walletRepository.findByUserEmail(Alice)).thenReturn(Optional.of(w));

        Pageable pageable = PageRequest.of(0, 10);

        Transaction t = new Transaction();
        t.setType(TransactionType.DEPOSIT);
        t.setStatus(TransactionStatus.SUCCESS);
        t.setAmount(new BigDecimal("25.00"));

        Page<Transaction> page = new PageImpl<>(List.of(t), pageable, 1);

        when(transactionRepository
                .findBySourceWalletIdOrDestinationWalletIdOrderByCreatedAtDesc
                        (1L, 1L, pageable))
                .thenReturn(page);

        Page<TransactionResponse> result =
                walletService.getTransactionHistory(Alice, pageable);

        assertThat(result.getTotalElements())
                .isEqualTo(1);
        assertThat(result.getContent().get(0).amount())
                .isEqualByComparingTo("25.00");
    }

    @Test
    @DisplayName("getTransactionHistory throws when the user does not exist")
    void history_userNotFound() {

        assertThrows(WalletNotFoundException.class,
                () -> walletService
                        .getTransactionHistory(Alice,
                                PageRequest.of(0, 10)));

        verify(walletRepository, never()).findByUserId(any());
    }
}

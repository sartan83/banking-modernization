package com.banking.service;

import com.banking.dto.transaction.BankerTransactionDTO;
import com.banking.dto.transaction.CustomerTransactionDTO;
import com.banking.dto.transaction.NewTransactionDTO;
import com.banking.exception.AccountNotFoundException;
import com.banking.exception.InsufficientFundsException;
import com.banking.exception.InvalidTransferException;
import com.banking.model.Customer;
import com.banking.model.Transaction;
import com.banking.model.enums.AmountAction;
import com.banking.model.enums.TransactionStatus;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private TransactionService transactionService;

    @Captor
    private ArgumentCaptor<Transaction> transactionCaptor;

    @Captor
    private ArgumentCaptor<Customer> customerCaptor;

    private Customer sender;
    private Customer receiver;

    @BeforeEach
    void setUp() {
        sender = new Customer("1001", "John", "Doe", "1990-01-01",
                "johndoe", "pass123", "MALE", new BigDecimal("5000.00"),
                "123 Main St", "Apt 1", "Chicago", "IL", 60601);

        receiver = new Customer("2002", "Jane", "Smith", "1992-05-15",
                "janesmith", "pass456", "FEMALE", new BigDecimal("3000.00"),
                "456 Oak Ave", "Suite 2", "Chicago", "IL", 60602);
    }

    @Nested
    @DisplayName("Transfer Within Bank")
    class TransferWithinTests {

        @Test
        @DisplayName("Successful transfer debits sender and credits receiver correctly")
        void successfulTransfer_updatesBalancesCorrectly() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(customerRepository.findByAccountNumber("2002")).thenReturn(Optional.of(receiver));
            when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));

            NewTransactionDTO dto = new NewTransactionDTO("2002", "1000", "debit");
            Transaction result = transactionService.transferWithin(dto, "johndoe");

            verify(customerRepository, times(2)).save(customerCaptor.capture());
            List<Customer> savedCustomers = customerCaptor.getAllValues();

            assertEquals(new BigDecimal("4000.00"), savedCustomers.get(0).getBalance());
            assertEquals(new BigDecimal("4000.00"), savedCustomers.get(1).getBalance());

            verify(transactionRepository, times(2)).save(transactionCaptor.capture());
            List<Transaction> savedTransactions = transactionCaptor.getAllValues();

            Transaction debitTx = savedTransactions.get(0);
            assertEquals("1001", debitTx.getFromAccountNumber());
            assertEquals("2002", debitTx.getToAccountNumber());
            assertEquals(new BigDecimal("1000"), debitTx.getAmount());
            assertEquals(AmountAction.DEBIT, debitTx.getAmountAction());
            assertEquals(TransactionStatus.PASS, debitTx.getTransactionStatus());

            Transaction creditTx = savedTransactions.get(1);
            assertEquals("2002", creditTx.getFromAccountNumber());
            assertEquals("1001", creditTx.getToAccountNumber());
            assertEquals(new BigDecimal("1000"), creditTx.getAmount());
            assertEquals(AmountAction.CREDIT, creditTx.getAmountAction());
            assertEquals(TransactionStatus.PASS, creditTx.getTransactionStatus());
        }

        @Test
        @DisplayName("Transfer of exact balance succeeds (zero balance after)")
        void transferExactBalance_succeeds() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(customerRepository.findByAccountNumber("2002")).thenReturn(Optional.of(receiver));
            when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));

            NewTransactionDTO dto = new NewTransactionDTO("2002", "5000", "debit");
            transactionService.transferWithin(dto, "johndoe");

            verify(customerRepository, times(2)).save(customerCaptor.capture());
            Customer savedSender = customerCaptor.getAllValues().get(0);
            assertEquals(0, BigDecimal.ZERO.compareTo(savedSender.getBalance()));
        }

        @Test
        @DisplayName("Insufficient funds throws InsufficientFundsException")
        void insufficientFunds_throwsException() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));

            NewTransactionDTO dto = new NewTransactionDTO("2002", "10000", "debit");
            InsufficientFundsException ex = assertThrows(
                    InsufficientFundsException.class,
                    () -> transactionService.transferWithin(dto, "johndoe"));

            assertEquals("Transfer amount cannot exceed current balance.", ex.getMessage());
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Self-transfer throws InvalidTransferException")
        void selfTransfer_throwsException() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));

            NewTransactionDTO dto = new NewTransactionDTO("1001", "100", "debit");
            InvalidTransferException ex = assertThrows(
                    InvalidTransferException.class,
                    () -> transactionService.transferWithin(dto, "johndoe"));

            assertEquals("Cannot transfer to your own account.", ex.getMessage());
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Non-existent receiver throws AccountNotFoundException")
        void nonExistentReceiver_throwsException() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(customerRepository.findByAccountNumber("9999")).thenReturn(Optional.empty());

            NewTransactionDTO dto = new NewTransactionDTO("9999", "100", "debit");
            AccountNotFoundException ex = assertThrows(
                    AccountNotFoundException.class,
                    () -> transactionService.transferWithin(dto, "johndoe"));

            assertEquals("Receiving account not found.", ex.getMessage());
        }

        @Test
        @DisplayName("Non-existent sender throws AccountNotFoundException")
        void nonExistentSender_throwsException() {
            when(customerRepository.findByUserId("unknown")).thenReturn(Optional.empty());

            NewTransactionDTO dto = new NewTransactionDTO("2002", "100", "debit");
            assertThrows(AccountNotFoundException.class,
                    () -> transactionService.transferWithin(dto, "unknown"));
        }

        @Test
        @DisplayName("Zero amount throws InvalidTransferException")
        void zeroAmount_throwsException() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));

            NewTransactionDTO dto = new NewTransactionDTO("2002", "0", "debit");
            InvalidTransferException ex = assertThrows(
                    InvalidTransferException.class,
                    () -> transactionService.transferWithin(dto, "johndoe"));

            assertEquals("Transfer amount must be greater than zero.", ex.getMessage());
        }

        @Test
        @DisplayName("Negative amount throws InvalidTransferException")
        void negativeAmount_throwsException() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));

            NewTransactionDTO dto = new NewTransactionDTO("2002", "-500", "debit");
            InvalidTransferException ex = assertThrows(
                    InvalidTransferException.class,
                    () -> transactionService.transferWithin(dto, "johndoe"));

            assertEquals("Transfer amount must be greater than zero.", ex.getMessage());
        }

        @Test
        @DisplayName("Invalid amount format throws InvalidTransferException")
        void invalidAmountFormat_throwsException() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));

            NewTransactionDTO dto = new NewTransactionDTO("2002", "abc", "debit");
            InvalidTransferException ex = assertThrows(
                    InvalidTransferException.class,
                    () -> transactionService.transferWithin(dto, "johndoe"));

            assertEquals("Amount must be a valid number.", ex.getMessage());
        }

        @Test
        @DisplayName("Transaction records have correct timestamps")
        void transactionTimestamps_areConsistent() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(customerRepository.findByAccountNumber("2002")).thenReturn(Optional.of(receiver));
            when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));

            LocalDateTime before = LocalDateTime.now();
            NewTransactionDTO dto = new NewTransactionDTO("2002", "100", "debit");
            transactionService.transferWithin(dto, "johndoe");
            LocalDateTime after = LocalDateTime.now();

            verify(transactionRepository, times(2)).save(transactionCaptor.capture());
            for (Transaction tx : transactionCaptor.getAllValues()) {
                assertNotNull(tx.getTransactionDate());
                assertFalse(tx.getTransactionDate().isBefore(before));
                assertFalse(tx.getTransactionDate().isAfter(after));
            }
        }
    }

    @Nested
    @DisplayName("Transfer External")
    class TransferExternalTests {

        @Test
        @DisplayName("Successful external transfer debits sender only")
        void successfulExternalTransfer_debitsSenderOnly() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));

            NewTransactionDTO dto = new NewTransactionDTO("EXT-9999", "2000", "debit");
            Transaction result = transactionService.transferExternal(dto, "johndoe");

            verify(customerRepository).save(customerCaptor.capture());
            assertEquals(new BigDecimal("3000.00"), customerCaptor.getValue().getBalance());

            assertEquals(TransactionStatus.PROGRESSING, result.getTransactionStatus());
            assertEquals(AmountAction.DEBIT, result.getAmountAction());
            assertEquals(new BigDecimal("2000"), result.getAmount());
            assertEquals("Funds Transfer to Other Bank", result.getTransactionDescription());

            verify(transactionRepository, times(1)).save(any(Transaction.class));
        }

        @Test
        @DisplayName("External transfer with insufficient funds throws exception")
        void insufficientFunds_throwsException() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));

            NewTransactionDTO dto = new NewTransactionDTO("EXT-9999", "99999", "debit");
            assertThrows(InsufficientFundsException.class,
                    () -> transactionService.transferExternal(dto, "johndoe"));

            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("External transfer status is PROGRESSING (not PASS)")
        void externalTransferStatus_isProgressing() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));

            NewTransactionDTO dto = new NewTransactionDTO("EXT-9999", "100", "debit");
            Transaction result = transactionService.transferExternal(dto, "johndoe");

            assertEquals(TransactionStatus.PROGRESSING, result.getTransactionStatus());
        }
    }

    @Nested
    @DisplayName("Balance and Transaction Queries")
    class QueryTests {

        @Test
        @DisplayName("getFormattedBalance returns properly formatted currency")
        void getFormattedBalance_returnsCurrencyFormat() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));

            String balance = transactionService.getFormattedBalance("johndoe");
            assertEquals("$5,000.00", balance);
        }

        @Test
        @DisplayName("getFormattedBalance for unknown user throws exception")
        void getFormattedBalance_unknownUser_throwsException() {
            when(customerRepository.findByUserId("nobody")).thenReturn(Optional.empty());

            assertThrows(AccountNotFoundException.class,
                    () -> transactionService.getFormattedBalance("nobody"));
        }

        @Test
        @DisplayName("getCustomerTransactions maps entity fields to DTO correctly")
        void getCustomerTransactions_mapsCorrectly() {
            Transaction tx = new Transaction(1, "1001", "2002",
                    LocalDateTime.of(2024, 1, 15, 10, 30),
                    "Test transfer", TransactionStatus.PASS, "OK",
                    new BigDecimal("500.00"), AmountAction.DEBIT);

            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(transactionRepository.findTransactionsByFromAccountNumberOrderByTransactionDateDesc("1001"))
                    .thenReturn(List.of(tx));

            List<CustomerTransactionDTO> result = transactionService.getCustomerTransactions("johndoe");

            assertEquals(1, result.size());
            CustomerTransactionDTO dto = result.get(0);
            assertEquals(1, dto.getTransactionId());
            assertEquals("2002", dto.getToAccountNumber());
            assertEquals("pass", dto.getTransactionStatus());
            assertEquals("$500.00", dto.getFormattedAmount());
            assertEquals("debit", dto.getAmountAction());
        }

        @Test
        @DisplayName("getCustomerTransactions returns empty list when no transactions")
        void getCustomerTransactions_noTransactions_returnsEmptyList() {
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(transactionRepository.findTransactionsByFromAccountNumberOrderByTransactionDateDesc("1001"))
                    .thenReturn(Collections.emptyList());

            List<CustomerTransactionDTO> result = transactionService.getCustomerTransactions("johndoe");
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("getBankerTransactions returns all transactions with full details")
        void getBankerTransactions_returnsAllTransactions() {
            Transaction tx = new Transaction(1, "1001", "2002",
                    LocalDateTime.of(2024, 1, 15, 10, 30),
                    "Transfer", TransactionStatus.PASS, "Success",
                    new BigDecimal("250.00"), AmountAction.CREDIT);

            when(transactionRepository.findAllByOrderByTransactionDateDesc()).thenReturn(List.of(tx));

            List<BankerTransactionDTO> result = transactionService.getBankerTransactions();

            assertEquals(1, result.size());
            BankerTransactionDTO dto = result.get(0);
            assertEquals("1001", dto.getFromAccountNumber());
            assertEquals("2002", dto.getToAccountNumber());
            assertEquals("Success", dto.getRemark());
            assertEquals("$250.00", dto.getFormattedAmount());
            assertEquals("credit", dto.getAmountAction());
        }
    }

    @Nested
    @DisplayName("BigDecimal Precision")
    class PrecisionTests {

        @Test
        @DisplayName("Balance arithmetic preserves precision (no floating-point drift)")
        void balanceArithmetic_preservesPrecision() {
            sender.setBalance(new BigDecimal("1000.10"));
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(customerRepository.findByAccountNumber("2002")).thenReturn(Optional.of(receiver));
            when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));

            NewTransactionDTO dto = new NewTransactionDTO("2002", "333", "debit");
            transactionService.transferWithin(dto, "johndoe");

            verify(customerRepository, times(2)).save(customerCaptor.capture());
            Customer updatedSender = customerCaptor.getAllValues().get(0);
            assertEquals(new BigDecimal("667.10"), updatedSender.getBalance());
        }

        @Test
        @DisplayName("Repeated small transfers maintain exact precision")
        void repeatedSmallTransfers_maintainPrecision() {
            sender.setBalance(new BigDecimal("100.00"));
            when(customerRepository.findByUserId("johndoe")).thenReturn(Optional.of(sender));
            when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));

            for (int i = 0; i < 10; i++) {
                when(customerRepository.findByAccountNumber("2002")).thenReturn(Optional.of(receiver));
                NewTransactionDTO dto = new NewTransactionDTO("2002", "10", "debit");
                transactionService.transferWithin(dto, "johndoe");
            }

            assertEquals(0, BigDecimal.ZERO.compareTo(sender.getBalance()));
        }
    }

    @Nested
    @DisplayName("Amount Validation")
    class AmountValidationTests {

        @Test
        @DisplayName("parseAndValidateAmount accepts valid positive integers")
        void validPositiveInteger_accepted() {
            BigDecimal result = transactionService.parseAndValidateAmount("500");
            assertEquals(new BigDecimal("500"), result);
        }

        @Test
        @DisplayName("parseAndValidateAmount rejects empty string")
        void emptyString_rejected() {
            assertThrows(InvalidTransferException.class,
                    () -> transactionService.parseAndValidateAmount(""));
        }

        @Test
        @DisplayName("parseAndValidateAmount rejects special characters")
        void specialCharacters_rejected() {
            assertThrows(InvalidTransferException.class,
                    () -> transactionService.parseAndValidateAmount("$500"));
        }
    }
}

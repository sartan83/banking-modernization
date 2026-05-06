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
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class TransactionService {

    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;

    public TransactionService(CustomerRepository customerRepository,
                              TransactionRepository transactionRepository) {
        this.customerRepository = customerRepository;
        this.transactionRepository = transactionRepository;
    }

    public List<CustomerTransactionDTO> getCustomerTransactions(String username) {
        Customer customer = customerRepository.findByUserId(username)
                .orElseThrow(() -> new AccountNotFoundException("Customer not found"));

        List<Transaction> transactions = transactionRepository
                .findTransactionsByFromAccountNumberOrderByTransactionDateDesc(customer.getAccountNumber());

        List<CustomerTransactionDTO> dtos = new ArrayList<>();
        for (Transaction transaction : transactions) {
            dtos.add(new CustomerTransactionDTO(
                    transaction.getTransactionId(),
                    transaction.getToAccountNumber(),
                    transaction.getTransactionDate(),
                    transaction.getTransactionDescription(),
                    transaction.getTransactionStatus().getValue(),
                    formatCurrency(transaction.getAmount()),
                    transaction.getAmountAction().getValue()));
        }
        return dtos;
    }

    public List<BankerTransactionDTO> getBankerTransactions() {
        List<Transaction> transactions = transactionRepository
                .findAllByOrderByTransactionDateDesc();

        List<BankerTransactionDTO> dtos = new ArrayList<>();
        for (Transaction transaction : transactions) {
            dtos.add(new BankerTransactionDTO(
                    transaction.getTransactionId(),
                    transaction.getFromAccountNumber(),
                    transaction.getToAccountNumber(),
                    transaction.getTransactionDate(),
                    transaction.getTransactionDescription(),
                    transaction.getTransactionStatus().getValue(),
                    transaction.getRemark(),
                    formatCurrency(transaction.getAmount()),
                    transaction.getAmountAction().getValue()));
        }
        return dtos;
    }

    public String getFormattedBalance(String username) {
        Customer customer = customerRepository.findByUserId(username)
                .orElseThrow(() -> new AccountNotFoundException("Customer not found"));
        return formatCurrency(customer.getBalance());
    }

    @Transactional
    public Transaction transferWithin(NewTransactionDTO transactionDTO, String userId) {
        Customer sender = findCustomerByUserId(userId);
        BigDecimal transferAmount = parseAndValidateAmount(transactionDTO.getFormattedAmount());

        validateNotSelfTransfer(sender.getAccountNumber(), transactionDTO.getToAccountNumber());
        validateSufficientFunds(sender, transferAmount);

        Customer receiver = customerRepository.findByAccountNumber(transactionDTO.getToAccountNumber())
                .orElseThrow(() -> new AccountNotFoundException("Receiving account not found."));

        sender.setBalance(sender.getBalance().subtract(transferAmount));
        customerRepository.save(sender);

        receiver.setBalance(receiver.getBalance().add(transferAmount));
        customerRepository.save(receiver);

        LocalDateTime now = LocalDateTime.now();

        Transaction debitTx = buildTransaction(
                sender.getAccountNumber(),
                transactionDTO.getToAccountNumber(),
                now,
                "Funds Transfer Within the Bank",
                TransactionStatus.PASS,
                "Funds transferred successfully",
                transferAmount,
                AmountAction.DEBIT);
        transactionRepository.save(debitTx);

        Transaction creditTx = buildTransaction(
                transactionDTO.getToAccountNumber(),
                sender.getAccountNumber(),
                now,
                "Funds Transfer Within the Bank",
                TransactionStatus.PASS,
                "Funds transferred successfully",
                transferAmount,
                AmountAction.CREDIT);
        transactionRepository.save(creditTx);

        return debitTx;
    }

    @Transactional
    public Transaction transferExternal(NewTransactionDTO transactionDTO, String userId) {
        Customer sender = findCustomerByUserId(userId);
        BigDecimal transferAmount = parseAndValidateAmount(transactionDTO.getFormattedAmount());

        validateSufficientFunds(sender, transferAmount);

        sender.setBalance(sender.getBalance().subtract(transferAmount));
        customerRepository.save(sender);

        Transaction debitTx = buildTransaction(
                sender.getAccountNumber(),
                transactionDTO.getToAccountNumber(),
                LocalDateTime.now(),
                "Funds Transfer to Other Bank",
                TransactionStatus.PROGRESSING,
                "Funds transfer requested successfully",
                transferAmount,
                AmountAction.DEBIT);

        return transactionRepository.save(debitTx);
    }

    private Customer findCustomerByUserId(String userId) {
        return customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AccountNotFoundException("Customer not found"));
    }

    BigDecimal parseAndValidateAmount(String amountStr) {
        BigDecimal amount;
        try {
            amount = new BigDecimal(amountStr);
        } catch (NumberFormatException e) {
            throw new InvalidTransferException("Amount must be a valid number.");
        }

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransferException("Transfer amount must be greater than zero.");
        }

        return amount;
    }

    private void validateSufficientFunds(Customer customer, BigDecimal amount) {
        if (amount.compareTo(customer.getBalance()) > 0) {
            throw new InsufficientFundsException("Transfer amount cannot exceed current balance.");
        }
    }

    private void validateNotSelfTransfer(String senderAccount, String receiverAccount) {
        if (senderAccount.equals(receiverAccount)) {
            throw new InvalidTransferException("Cannot transfer to your own account.");
        }
    }

    private Transaction buildTransaction(String fromAccount, String toAccount,
                                         LocalDateTime date, String description,
                                         TransactionStatus status, String remark,
                                         BigDecimal amount, AmountAction action) {
        Transaction tx = new Transaction();
        tx.setFromAccountNumber(fromAccount);
        tx.setToAccountNumber(toAccount);
        tx.setTransactionDate(date);
        tx.setTransactionDescription(description);
        tx.setTransactionStatus(status);
        tx.setRemark(remark);
        tx.setAmount(amount);
        tx.setAmountAction(action);
        return tx;
    }

    private String formatCurrency(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(amount);
    }
}

package com.banking.service;

import com.banking.dto.dashboard.AdministratorDashboardDTO;
import com.banking.dto.dashboard.CustomerDashboardDTO;
import com.banking.exception.AccountNotFoundException;
import com.banking.model.Administrator;
import com.banking.model.Customer;
import com.banking.model.Transaction;
import com.banking.repository.AdministratorRepository;
import com.banking.repository.ComplaintRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

@Service
public class DashboardService {

    private final CustomerRepository customerRepository;
    private final AdministratorRepository administratorRepository;
    private final TransactionRepository transactionRepository;
    private final ComplaintRepository complaintRepository;

    public DashboardService(CustomerRepository customerRepository,
                            AdministratorRepository administratorRepository,
                            TransactionRepository transactionRepository,
                            ComplaintRepository complaintRepository) {
        this.customerRepository = customerRepository;
        this.administratorRepository = administratorRepository;
        this.transactionRepository = transactionRepository;
        this.complaintRepository = complaintRepository;
    }

    public CustomerDashboardDTO getCustomerDashboard(String username) {
        Customer customer = customerRepository.findByUserId(username)
                .orElseThrow(() -> new AccountNotFoundException("Customer not found"));

        List<Transaction> transactionsFromCustomer = transactionRepository
                .findTop5ByFromAccountNumberOrderByTransactionDateDesc(customer.getAccountNumber());

        return new CustomerDashboardDTO(
                customer.getAccountNumber(),
                customer.getFirstName(),
                formatCurrency(customer.getBalance()),
                transactionsFromCustomer
        );
    }

    public AdministratorDashboardDTO getAdministratorDashboard(String username) {
        Administrator administrator = administratorRepository.findByUserId(username)
                .orElseThrow(() -> new AccountNotFoundException("Administrator not found"));

        return new AdministratorDashboardDTO(
                administrator.getFirstName(),
                complaintRepository.findTop5ByOrderByComplaintDateDesc(),
                complaintRepository.findComplaintsByOrderByComplaintDateDesc()
        );
    }

    private String formatCurrency(BigDecimal balance) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(balance);
    }
}

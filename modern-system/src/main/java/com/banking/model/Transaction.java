package com.banking.model;

import com.banking.model.converter.AmountActionConverter;
import com.banking.model.converter.TransactionStatusConverter;
import com.banking.model.enums.AmountAction;
import com.banking.model.enums.TransactionStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transaction")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tranid", unique = true, nullable = false)
    private int transactionId;

    @Column(name = "fromactno", nullable = false)
    private String fromAccountNumber;

    @Column(name = "toactno", nullable = false)
    private String toAccountNumber;

    @Column(name = "trandate", nullable = false)
    private LocalDateTime transactionDate;

    @Column(name = "trandesc")
    private String transactionDescription;

    @Convert(converter = TransactionStatusConverter.class)
    @Column(name = "transtatus", nullable = false)
    private TransactionStatus transactionStatus;

    @Column
    private String remark;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Convert(converter = AmountActionConverter.class)
    @Column(name = "amountaction", nullable = false)
    private AmountAction amountAction;

    public Transaction() {
    }

    public Transaction(int transactionId, String fromAccountNumber, String toAccountNumber,
                       LocalDateTime transactionDate, String transactionDescription,
                       TransactionStatus transactionStatus, String remark,
                       BigDecimal amount, AmountAction amountAction) {
        this.transactionId = transactionId;
        this.fromAccountNumber = fromAccountNumber;
        this.toAccountNumber = toAccountNumber;
        this.transactionDate = transactionDate;
        this.transactionDescription = transactionDescription;
        this.transactionStatus = transactionStatus;
        this.remark = remark;
        this.amount = amount;
        this.amountAction = amountAction;
    }

    public int getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(int transactionId) {
        this.transactionId = transactionId;
    }

    public String getFromAccountNumber() {
        return fromAccountNumber;
    }

    public void setFromAccountNumber(String fromAccountNumber) {
        this.fromAccountNumber = fromAccountNumber;
    }

    public String getToAccountNumber() {
        return toAccountNumber;
    }

    public void setToAccountNumber(String toAccountNumber) {
        this.toAccountNumber = toAccountNumber;
    }

    public LocalDateTime getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(LocalDateTime transactionDate) {
        this.transactionDate = transactionDate;
    }

    public String getTransactionDescription() {
        return transactionDescription;
    }

    public void setTransactionDescription(String transactionDescription) {
        this.transactionDescription = transactionDescription;
    }

    public TransactionStatus getTransactionStatus() {
        return transactionStatus;
    }

    public void setTransactionStatus(TransactionStatus transactionStatus) {
        this.transactionStatus = transactionStatus;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public AmountAction getAmountAction() {
        return amountAction;
    }

    public void setAmountAction(AmountAction amountAction) {
        this.amountAction = amountAction;
    }
}

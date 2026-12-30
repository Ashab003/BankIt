package com.project.BankIt_backend.internalapi.dto;

import com.project.BankIt_backend.common.enums.TransactionCategory;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

//everything is optional, both dates are included
public record TransactionFilter(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
        BigDecimal minAmount,
        Direction direction,
        Type type,
        TransactionCategory category,
        Sort sort,
        Integer limit
) {

    public enum Type {
        TRANSFER,
        DEPOSIT,
        WITHDRAWAL
    }

    public enum Sort {
        NEWEST,
        LARGEST
    }
}

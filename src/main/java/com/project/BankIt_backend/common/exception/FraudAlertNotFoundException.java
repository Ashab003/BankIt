package com.project.BankIt_backend.common.exception;

public class FraudAlertNotFoundException extends RuntimeException {
    public FraudAlertNotFoundException(String message) {
        super(message);
    }
}

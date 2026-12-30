package com.project.BankIt_backend.common.exception;

import com.project.BankIt_backend.common.exception.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.security.authentication.BadCredentialsException;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // DTO Validation Errors
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationException(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors = new HashMap<>();

        ex.getBindingResult()
                .getFieldErrors()
                .forEach(error ->
                        errors.put(
                                error.getField(),
                                error.getDefaultMessage()
                        ));

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(errors);
    }

    // anything we did not expect: details go to the log only, never to the client
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {

        log.error("Unexpected error", ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(
                        "INTERNAL_SERVER_ERROR",
                        "Something went wrong. Please try again later."
                ));
    }

    // logged in, but without the needed role
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accessDenied(
            AccessDeniedException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(
                        new ErrorResponse(
                                "ACCESS_DENIED",
                                "You are not allowed to do this"
                        )
                );
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> urlNotFound(
            NoResourceFoundException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        new ErrorResponse(
                                "URL_NOT_FOUND",
                                "This URL does not exist"
                        )
                );
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> methodNotAllowed(
            HttpRequestMethodNotSupportedException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(
                        new ErrorResponse(
                                "METHOD_NOT_ALLOWED",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> mediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(
                        new ErrorResponse(
                                "UNSUPPORTED_MEDIA_TYPE",
                                "Request body must be JSON"
                        )
                );
    }

    // broken JSON, or text where a number is expected
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> unreadableBody(
            HttpMessageNotReadableException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "INVALID_REQUEST",
                                "Request body is missing or not valid"
                        )
                );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> wrongParameterType(
            MethodArgumentTypeMismatchException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "INVALID_REQUEST",
                                "Invalid value for " + ex.getName()
                        )
                );
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> missingParameter(
            MissingServletRequestParameterException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "INVALID_REQUEST",
                                ex.getParameterName() + " is required"
                        )
                );
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> invalidRequest(
            InvalidRequestException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "INVALID_REQUEST",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(DuplicateUserException.class)
    public ResponseEntity<ErrorResponse> duplicateUser(
            DuplicateUserException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(
                        new ErrorResponse(
                                "USER_ALREADY_EXISTS",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(FraudAlertNotFoundException.class)
    public ResponseEntity<ErrorResponse> fraudAlertNotFound(
            FraudAlertNotFoundException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        new ErrorResponse(
                                "FRAUD_ALERT_NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<ErrorResponse> notificationNotFound(
            NotificationNotFoundException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        new ErrorResponse(
                                "NOTIFICATION_NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }

    // the database refused the data, we log the SQL details but never return them
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> dataConflict(
            DataIntegrityViolationException ex
    ) {

        log.error("Database rejected the data", ex);

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(
                        new ErrorResponse(
                                "DATA_CONFLICT",
                                "This data could not be saved because it conflicts with existing data"
                        )
                );
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(
            BadCredentialsException ex) {

        System.out.println("\nBAD CREDENTIALS HANDLER\n");

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(
                        new ErrorResponse(
                                "BAD_CREDENTIALS",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(AccountInactiveException.class)
    public ResponseEntity<ErrorResponse> handleAccountInactive(
            AccountInactiveException ex) {

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(
                        new ErrorResponse(
                                "ACCOUNT_INACTIVE",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ErrorResponse> accountNotFound(
            AccountNotFoundException ex
    ){

        System.out.println("\nACCOUNT_NOT_FOUND\n");

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        new ErrorResponse(
                                "ACCOUNT_NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }


    @ExceptionHandler(InvalidRole.class)
    public ResponseEntity<ErrorResponse> invalidRole(
            InvalidRole ex
    ){

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "INVALID_ROLE",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(BeneficiaryAlreadyExists.class)
    public ResponseEntity<ErrorResponse> beneficiaryAlreadyExists(
            BeneficiaryAlreadyExists ex
    ) {

        System.out.println("\nBENEFICIARY_ALREADY_EXISTS\n");
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(
                        new ErrorResponse(
                                "BENEFICIARY_ALREADY_EXISTS",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(OtpCooldownException.class)
    public ResponseEntity<ErrorResponse> otpCooldown(
            OtpCooldownException ex) {

        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS) //429
                .body(
                        new ErrorResponse(
                                "OTP_COOLDOWN",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(BeneficiaryUnauthorizedAccessException.class)
    public ResponseEntity<ErrorResponse> beneficiaryAccessDenied(
            BeneficiaryUnauthorizedAccessException ex
    ){

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(
                        new ErrorResponse(
                                "BENEFICIARY_ACCESS_DENIED",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(InvalidBeneficiaryException.class)
    public ResponseEntity<ErrorResponse> invalidBeneficiary(
            InvalidBeneficiaryException ex
    ){
        System.out.println("\nINVALID_BENEFICAIRY_HIT\n");

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "INVALID_BENEFICIARY",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(BeneficiaryNotFoundException.class)
    public ResponseEntity<ErrorResponse> beneficiaryNotFound(
            BeneficiaryNotFoundException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        new ErrorResponse(
                                "BENEFICIARY_NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }


    @ExceptionHandler(UnauthorizedAccessException.class)
    public ResponseEntity<ErrorResponse> unauthorizedAccess(
            UnauthorizedAccessException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(
                        new ErrorResponse(
                                "UNAUTHORIZED_ACCESS",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(MailNotFound.class)
    public ResponseEntity<ErrorResponse> unauthorizedAccess(
            MailNotFound ex
    ) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        new ErrorResponse(
                                "NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(EmailSendingException.class)
    public ResponseEntity<ErrorResponse> emailSendingException(
            EmailSendingException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(
                        new ErrorResponse(
                                "EMAIL_SENDING_FAILED",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(InvalidOtpException.class)
    public ResponseEntity<ErrorResponse> invalidOtp(
            InvalidOtpException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "INVALID_OTP",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(OtpExpiredException.class)
    public ResponseEntity<ErrorResponse> invalidOtp(
            OtpExpiredException ex
    ) {

        return ResponseEntity
                .status(HttpStatus.GONE)
                .body(
                        new ErrorResponse(
                                "OTP_EXPIRED",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ErrorResponse> userNotfound(
            UsernameNotFoundException ex) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND) //404
                .body(
                        new ErrorResponse(
                                "USER_NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }


    @ExceptionHandler(InvalidTransferAmountException.class)
    public ResponseEntity<ErrorResponse> invalidTransferAmount(
            InvalidTransferAmountException ex) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST) //400
                .body(
                        new ErrorResponse(
                                "INVALID_TRANSFER_AMOUNT",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(InsufficientBalanceException.class)
    public ResponseEntity<ErrorResponse> insufficientBalance(
            InsufficientBalanceException ex) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST) //400
                .body(
                        new ErrorResponse(
                                "INSUFFICIENT_BALANCE",
                                ex.getMessage()
                        )
                );
    }


    @ExceptionHandler(RequestNotFoundException.class)
    public ResponseEntity<ErrorResponse> insufficientBalance(
            RequestNotFoundException ex) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND) //404
                .body(
                        new ErrorResponse(
                                "REQUEST_NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(RequestAlreadyProcessedException.class)
    public ResponseEntity<ErrorResponse> requestAlreadyProcessed(
            RequestAlreadyProcessedException ex
    ){
        return ResponseEntity
                .status(HttpStatus.CONFLICT) //409
                .body(
                        new ErrorResponse(
                                "REQUEST_ALREADY_PROCESSED",
                                ex.getMessage()
                        )
                );
    }


    @ExceptionHandler(RequestingYourselfException.class)
    public ResponseEntity<ErrorResponse> handleRequestingYourselfException(
            RequestingYourselfException ex
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT) // 409
                .body(
                        new ErrorResponse(
                                "CANT_REQUEST_YOURSELF",
                                ex.getMessage()
                        )
                );
    }


    @ExceptionHandler(InvalidAmountException.class)
    public ResponseEntity<ErrorResponse> inappropriateAmount(
            InvalidAmountException ex
    ) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST) // 400
                .body(
                        new ErrorResponse(
                                "INVALID_AMOUNT",
                                ex.getMessage()
                        )
                );
    }

    @ExceptionHandler(TransactionNotFoundException.class)
    public ResponseEntity<ErrorResponse> transactionNotFound(
            TransactionNotFoundException ex
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        new ErrorResponse(
                                "TRANSACTION_NOT_FOUND",
                                ex.getMessage()
                        )
                );
    }

    // the AI assistant. The rest of the bank does not depend on it
    @ExceptionHandler(AssistantUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleAssistantUnavailableException(AssistantUnavailableException ex) {
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE) // 503
                .body(new ErrorResponse("ASSISTANT_UNAVAILABLE", ex.getMessage()));
    }

    @ExceptionHandler(AssistantBusyException.class)
    public ResponseEntity<ErrorResponse> handleAssistantBusyException(AssistantBusyException ex) {
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS) // 429
                .body(new ErrorResponse("ASSISTANT_BUSY", ex.getMessage()));
    }

    @ExceptionHandler(ConversationNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleConversationNotFoundException(ConversationNotFoundException ex) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND) // 404
                .body(new ErrorResponse("CONVERSATION_NOT_FOUND", ex.getMessage()));
    }
}

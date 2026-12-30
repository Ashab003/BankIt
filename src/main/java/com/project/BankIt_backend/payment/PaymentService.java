package com.project.BankIt_backend.payment;
import com.project.BankIt_backend.account.AccountService;
import com.project.BankIt_backend.audit.AuditLogService;
import com.project.BankIt_backend.account.dto.CashRequestDTO;
import com.project.BankIt_backend.common.enums.NotificationType;
import com.project.BankIt_backend.common.enums.RequestStatus;
import com.project.BankIt_backend.common.exception.*;
import com.project.BankIt_backend.kafka_.event.TransactionCompletedEvent;
import com.project.BankIt_backend.kafka_.producer.TransactionEventProducer;
import com.project.BankIt_backend.notification.NotificationService;
import com.project.BankIt_backend.notification.dto.NotificationDTO;
import com.project.BankIt_backend.payment.dto.*;
import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.transaction.Transaction;
import com.project.BankIt_backend.transaction.TransactionService;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.common.enums.AuditAction;
import com.project.BankIt_backend.account.AccountRepository;
import com.project.BankIt_backend.transaction.TransactionRepository;
import com.project.BankIt_backend.user.UserRepository;
import com.project.BankIt_backend.user.UserService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AuditLogService auditLogService;
    private final UserDetailsService userDetailsService;
    private final UserService userService;
    private final PaymentRequestRepository paymentRequestRepository;
    private final TransferKeyRepository transferKeyRepository;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher applicationEventPublisher;

    //amount must be more than zero, with at most 2 decimals, and fit in NUMBER(18,2)
    private boolean isValidAmount(BigDecimal amount) {
        return amount != null
                && amount.compareTo(BigDecimal.ZERO) > 0
                && amount.stripTrailingZeros().scale() <= 2
                && amount.precision() - amount.scale() <= 16;
    }

    private void verifySenderAccount(Account senderAccount, BigDecimal amount) {
        //checking if Sender account ACTIVE
        if (senderAccount == null) {
            throw new AccountNotFoundException("Sender account not found");
        }

        //checking if Receiver account ACTIVE
        if (!"ACTIVE".equalsIgnoreCase(senderAccount.getStatus())) {
            throw new AccountInactiveException("Sender account is not active");
        }

        //checking if amount entered is correct
        if (!isValidAmount(amount)) {
            throw new InvalidTransferAmountException("Amount must be greater than zero with at most 2 decimal places");
        }

        //checking if sender has enough money to send
        if (senderAccount.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient funds to complete this transaction.");
        }
    }

    private void verifyReceiverAccount(Account receiverAccount) {
        //checking if receiverAccount  exists
        if (receiverAccount == null) {
            throw new AccountNotFoundException("Receiver account not found");
        }

        //checking if Receiver account ACTIVE
        if (!"ACTIVE".equalsIgnoreCase(receiverAccount.getStatus())) {
            throw new AccountInactiveException("Receiver account is not active");
        }
    }

    //idempotencyKey is optional, the same key always means the same transfer, so it is paid only once
    @Transactional
    public TransactionResponseDTO transferMoney(
            TransferRequestDTO dto,
            String idempotencyKey
    ) {

        //get the sender
        User senderUser =
                userService.getCurrentUser();

        //get the receiver
        User receiverUser =
                userService
                        .getUserByPhoneNumberOrEmail(
                                dto.getRecipientIdentifier()
                        );

        boolean hasKey = hasKey(idempotencyKey);

        if (hasKey) {

            Transaction earlierTransfer =
                    findEarlierTransfer(
                            senderUser,
                            accountService.getUserAccount(senderUser),
                            accountService.getUserAccount(receiverUser),
                            dto.getAmount(),
                            idempotencyKey
                    );

            //already paid with this key, so return the first result and don't pay again
            if (earlierTransfer != null) {
                return transactionService.convertToTrDTO(earlierTransfer);
            }
        }

        //now here is the main part where transfer of money is happening and the tables are being effect here
        Transaction transaction =
                performTransfer(
                        senderUser,
                        receiverUser,
                        dto.getAmount(),
                        dto.getDescription()
                );

        //saved together with the transfer, if the transfer fails the key is not used up
        if (hasKey) {
            saveKey(senderUser, idempotencyKey, transaction);
        }

        return transactionService.convertToTrDTO(transaction);
    }

    //cash given to the bank by the customer, only an admin can record it
    @Transactional
    public TransactionResponseDTO deposit(CashRequestDTO dto, String idempotencyKey) {

        Account customerAccount = accountService.getAccountByNumber(dto.getAccountNumber());

        return moveCash(
                accountService.getBankAccount(),
                customerAccount,
                customerAccount,
                "DEPOSIT",
                AuditAction.DEPOSIT,
                dto,
                idempotencyKey
        );
    }

    //cash given to the customer by the bank, only an admin can record it
    @Transactional
    public TransactionResponseDTO withdraw(CashRequestDTO dto, String idempotencyKey) {

        Account customerAccount = accountService.getAccountByNumber(dto.getAccountNumber());

        return moveCash(
                customerAccount,
                accountService.getBankAccount(),
                customerAccount,
                "WITHDRAWAL",
                AuditAction.WITHDRAWAL,
                dto,
                idempotencyKey
        );
    }

    //saved as a normal transaction with the bank's own account on the other side,
    //so history, dashboard and statements count it like any other transaction
    private TransactionResponseDTO moveCash(
            Account from,
            Account to,
            Account customerAccount,
            String type,
            AuditAction auditAction,
            CashRequestDTO dto,
            String idempotencyKey
    ) {

        User admin = userService.getCurrentUser();
        BigDecimal amount = dto.getAmount();
        boolean isDeposit = to == customerAccount;

        if (from.getAccountId().equals(to.getAccountId())) {
            throw new InvalidRequestException("This account cannot be used here");
        }

        //the balance can only be checked after locking
        accountService.lockAccounts(from, to);

        if (hasKey(idempotencyKey)) {

            Transaction earlier = findEarlierTransfer(admin, from, to, amount, idempotencyKey);

            if (earlier != null) {
                return transactionService.convertToTrDTO(earlier);
            }
        }

        if (isDeposit) {
            verifyReceiverAccount(to);
            if (!isValidAmount(amount)) {
                throw new InvalidTransferAmountException("Amount must be greater than zero with at most 2 decimal places");
            }
        } else {
            verifySenderAccount(from, amount);
        }

        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));

        String description = dto.getDescription() == null || dto.getDescription().isBlank()
                ? (isDeposit ? "Cash deposit" : "Cash withdrawal")
                : dto.getDescription();

        Transaction transaction = transactionService.saveTransaction(from, to, amount, description, type);

        if (hasKey(idempotencyKey)) {
            saveKey(admin, idempotencyKey, transaction);
        }

        auditLogService.logAction(
                admin,
                auditAction,
                LocalDateTime.now(),
                type + " of ₹" + amount + " for account " + customerAccount.getAccountNo()
        );

        //clears the customer's cached balance and notifies the customer after the money is saved
        applicationEventPublisher.publishEvent(
                TransactionCompletedEvent.builder()
                        .transactionId(transaction.getTransactionId())
                        .senderId(accountService.getBankAccount().getUser().getUserId())
                        .receiverId(customerAccount.getUser().getUserId())
                        .title(isDeposit ? "Money Deposited" : "Money Withdrawn")
                        .notificationMessage("₹" + amount + (isDeposit
                                ? " was deposited into your account"
                                : " was withdrawn from your account"))
                        .notificationType(isDeposit ? NotificationType.MONEY_RECEIVED : NotificationType.SYSTEM)
                        .build()
        );

        return transactionService.convertToTrDTO(transaction);
    }

    private boolean hasKey(String idempotencyKey) {
        return idempotencyKey != null && !idempotencyKey.isBlank();
    }

    private void saveKey(User user, String idempotencyKey, Transaction transaction) {
        transferKeyRepository.save(
                new TransferKey(
                        null,
                        user.getUserId(),
                        idempotencyKey,
                        transaction.getTransactionId(),
                        LocalDateTime.now()
                )
        );
    }

    private Transaction findEarlierTransfer(
            User keyOwner,
            Account senderAccount,
            Account receiverAccount,
            BigDecimal amount,
            String idempotencyKey
    ) {

        if (idempotencyKey.length() > 100) {
            throw new InvalidRequestException("Idempotency-Key can be at most 100 characters");
        }

        //lock first and check after, so if two same requests come together the second one waits here
        //until the first is saved, and then it finds the key
        accountService.lockAccounts(senderAccount, receiverAccount);

        TransferKey usedKey = transferKeyRepository
                .findByUserIdAndIdempotencyKey(keyOwner.getUserId(), idempotencyKey)
                .orElse(null);

        if (usedKey == null) {
            return null;
        }

        Transaction earlierTransfer = transactionRepository
                .findById(usedKey.getTransactionId())
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found"));

        //same key but a different receiver or amount is a mistake in the app, so we refuse it
        boolean sameTransfer =
                earlierTransfer.getSenderAccount().getAccountId().equals(senderAccount.getAccountId())
                        && earlierTransfer.getReceiverAccount().getAccountId().equals(receiverAccount.getAccountId())
                        && amount != null
                        && earlierTransfer.getAmount().compareTo(amount) == 0;

        if (!sameTransfer) {
            throw new InvalidRequestException("This Idempotency-Key was already used for a different transfer");
        }

        return earlierTransfer;
    }

    @Transactional
    public Transaction performTransfer(
            User senderUser,
            User receiverUser,
            BigDecimal amount,
            String description
    ) {

        //get the senders account
        Account senderAccount =
                accountService.getUserAccount(senderUser);

        //get the receivers account
        Account receiverAccount =
                accountService.getUserAccount(receiverUser);

        //checking here if the sender and receiver are not the same
        if(senderUser.getUserId()
                .equals(receiverUser.getUserId())) {

            throw new RequestingYourselfException(
                    "Cannot transfer money to yourself"
            );
        }

        //lock both accounts before checking the balance, other transfers on them have to wait
        accountService.lockAccounts(senderAccount, receiverAccount);

        //verify the sender account
        verifySenderAccount(
                senderAccount,
                amount
        );

        //verify the receiver account
        verifyReceiverAccount(
                receiverAccount
        );

        //main stuff here, money deducted from sender and added to receiver
        senderAccount.setBalance(
                senderAccount.getBalance()
                        .subtract(amount)
        );
        receiverAccount.setBalance(
                receiverAccount.getBalance()
                        .add(amount)
        );

        //saving the effects account
        accountRepository.save(senderAccount);
        accountRepository.save(receiverAccount);

        //saving the transaction
        Transaction transaction =
                transactionService.saveTransaction(
                        senderAccount,
                        receiverAccount,
                        amount,
                        description
                );

        //logging the action of money transfer
        auditLogService.logAction(
                senderUser,
                AuditAction.MONEY_TRANSFERRED,
                LocalDateTime.now(),
                "Transferred ₹" + amount +
                        " to account " +
                        receiverAccount.getAccountNo()
        );

        String notificationMessage = amount + "INR credited into your account from " + senderUser.getFullName();

        //since transaction is done we pass all other things which are supposed to happen after transaction,
        // to Kafka to consume
        applicationEventPublisher.publishEvent(
                TransactionCompletedEvent.builder()
                        .transactionId(transaction.getTransactionId())
                        .senderId(senderUser.getUserId())
                        .receiverId(receiverUser.getUserId())
                        .title("Money Received")
                        .notificationMessage(notificationMessage)
                        .notificationType(NotificationType.MONEY_RECEIVED)
                        .build()
        );

        return transaction;
    }

    public User sendRequest(SendRequestDTO requestDTO){
        //sending request is basically creating record in Payment req db for a request
        //requester id is the user logged in

        String requestedTo = requestDTO.getRecipientIdentifier();
        BigDecimal amount = requestDTO.getAmount();
        String note = requestDTO.getNote();

        User requestedUser = userService.getUserByPhoneNumberOrEmail(requestedTo);
        User requestingUser = userService.getCurrentUser();


        //just checking the users here
        if(requestedUser == null){
            throw new UsernameNotFoundException("User not found");
        }

        if(requestingUser.getUserId().equals(requestedUser.getUserId())){
            throw new RequestingYourselfException("You cannot request money from yourself");
        }

        if(!isValidAmount(amount)){
            throw new InvalidAmountException("Amount must be greater than zero with at most 2 decimal places");
        }


        PaymentRequest paymentRequest = new PaymentRequest();

        //updating the PAYMENT_REQUEST database
        paymentRequest.setRequester(requestingUser);
        paymentRequest.setRequestedFrom(requestedUser);
        paymentRequest.setAmount(amount);
        paymentRequest.setNote(note);
        paymentRequest.setStatus(RequestStatus.PENDING);
        paymentRequest.setCreatedAt(LocalDateTime.now());

        paymentRequestRepository.save(paymentRequest);

        //notifying the requested user
        String notificationMessage = requestingUser.getFullName()
                + " requested ₹"
                + amount
                + " from you.";


        notificationService.createNotification(
                requestingUser.getUserId(),
                requestedUser.getUserId(),
                "Payment Request",
                notificationMessage,
                NotificationType.PAYMENT_REQUEST
        );


        //this method returns user which will give us the money
        return requestedUser;
    }

    public List<IncomingRequest_ResponseDTO> incomingRequest(User currentUser){

        return paymentRequestRepository
                .findAllByRequestedFromAndStatus(
                        currentUser,
                        RequestStatus.PENDING
                )
                .stream()
                .map(this::mapToIncomingRequest_ResponseDTO)
                .toList();
    }

    private IncomingRequest_ResponseDTO mapToIncomingRequest_ResponseDTO(PaymentRequest request){

        return new IncomingRequest_ResponseDTO(
                request.getRequestId(),
                request.getRequester().getFullName(),
                request.getNote(),
                request.getCreatedAt(),
                request.getAmount(),
                request.getStatus().name()
        );
    }

    @Transactional
    public PaymentRequest approveRequest(Long requestId) {

        //getting the request and checking if request is there
        PaymentRequest request =
                paymentRequestRepository
                        .findByIdForUpdate(requestId)
                        .orElseThrow(() ->
                                new RequestNotFoundException(
                                        "Request not found"
                                ));

        //checking if request showed is still in pending status, if it is not then it is already processed
        if(request.getStatus()
                != RequestStatus.PENDING) {

            throw new RequestAlreadyProcessedException(
                    "Request already processed"
            );
        }

        User currentUser = userService.getCurrentUser();


        //checking if request is not from the user itself
        if(!request.getRequestedFrom()
                .getUserId()
                .equals(currentUser.getUserId())) {

            throw new UnauthorizedAccessException(
                    "You are not allowed to approve this request"
            );
        }

        //main stuff here where transfer of money happens
        performTransfer(
                request.getRequestedFrom(),
                request.getRequester(),
                request.getAmount(),
                request.getNote()
        );

        //as the money is transferred now the status should be changed to approved
        request.setStatus(
                RequestStatus.APPROVED
        );

        //saving when the request was approved
        request.setRespondedAt(
                LocalDateTime.now()
        );

        //saving the request
        paymentRequestRepository
                .save(request);

        //notifying the receiver
        String notificationMessage =  currentUser.getFullName()
                + " approved your payment request of ₹"
                + request.getAmount();

        notificationService.createNotification(
                currentUser.getUserId(),
                request.getRequester().getUserId(),
                "Request Approved",
                notificationMessage,
                NotificationType.PAYMENT_REQUEST_APPROVED
        );


        return request;
    }

    @Transactional
    public PaymentRequest rejectRequest(Long requestId) {

        //getting the request and checking if request is there
        PaymentRequest request =
                paymentRequestRepository
                        .findByIdForUpdate(requestId)
                        .orElseThrow(() ->
                                new RequestNotFoundException(
                                        "Request not found"
                                ));

        //checking if request showed is still in pending status, if it is not then it is already processed
        if(request.getStatus()
                != RequestStatus.PENDING) {

            throw new RequestAlreadyProcessedException(
                    "Request already processed"
            );
        }

        User currentUser = userService.getCurrentUser();


        //checking if request is not from the user itself
        if(!request.getRequestedFrom()
                .getUserId()
                .equals(currentUser.getUserId())) {

            throw new UnauthorizedAccessException(
                    "You are not allowed to approve this request"
            );
        }

        //setting status to rejected
        request.setStatus(
                RequestStatus.REJECTED
        );

        request.setRespondedAt(
                LocalDateTime.now()
        );

        //saving the request
        paymentRequestRepository
                .save(request);

        //notifying the receiver
        String notificationMessage =  currentUser.getFullName()
                + " rejected your payment request of ₹"
                + request.getAmount();

        notificationService.createNotification(
                userService.getCurrentUser().getUserId(),
                request.getRequester().getUserId(),
                "Request Rejected",
                notificationMessage,
                NotificationType.PAYMENT_REQUEST_REJECTED
        );

        return request;
    }

    //only the person who asked for the money can cancel, and only while it is still pending
    @Transactional
    public OutgoingRequest_ResponseDTO cancelRequest(Long requestId) {

        PaymentRequest request =
                paymentRequestRepository
                        .findByIdForUpdate(requestId)
                        .orElseThrow(() -> new RequestNotFoundException("Request not found"));

        User currentUser = userService.getCurrentUser();

        if (!request.getRequester().getUserId().equals(currentUser.getUserId())) {
            throw new UnauthorizedAccessException("You are not allowed to cancel this request");
        }

        if (request.getStatus() != RequestStatus.PENDING) {
            throw new RequestAlreadyProcessedException("Request already processed");
        }

        request.setStatus(RequestStatus.CANCELLED);
        request.setRespondedAt(LocalDateTime.now());
        paymentRequestRepository.save(request);

        notificationService.createNotification(
                currentUser.getUserId(),
                request.getRequestedFrom().getUserId(),
                "Request Cancelled",
                currentUser.getFullName() + " cancelled the payment request of ₹" + request.getAmount(),
                NotificationType.SYSTEM
        );

        return maptoOutgoingRequest_ResponseDTO(request);
    }

    public RequestStats_ResponseDTO countOfStatus(){
        User user = userService.getCurrentUser();
        long userid = user.getUserId();

        long  approvedCount = paymentRequestRepository.countByStatusAndRequester_UserId(RequestStatus.APPROVED, userid);
        long  pendingCount = paymentRequestRepository.countByStatusAndRequester_UserId(RequestStatus.PENDING, userid);
        long rejectedCount = paymentRequestRepository.countByStatusAndRequester_UserId(RequestStatus.REJECTED, userid);

        RequestStats_ResponseDTO requestStatsResponseDTO = new RequestStats_ResponseDTO();

        requestStatsResponseDTO.setApproveCount(approvedCount);
        requestStatsResponseDTO.setPendingCount(pendingCount);
        requestStatsResponseDTO.setRejectCount(rejectedCount);
        requestStatsResponseDTO.setCancelCount(
                paymentRequestRepository.countByStatusAndRequester_UserId(RequestStatus.CANCELLED, userid)
        );

        return  requestStatsResponseDTO;
    }

    public List<OutgoingRequest_ResponseDTO> listOfOutgoingRequest(){

        User requester = userService.getCurrentUser();
        return paymentRequestRepository
                .findAllByRequester(requester)
                .stream()
                .map(this::maptoOutgoingRequest_ResponseDTO)
                .toList();
    }

    public OutgoingRequest_ResponseDTO maptoOutgoingRequest_ResponseDTO(PaymentRequest request){
        return new OutgoingRequest_ResponseDTO(
                request.getRequestId(),
                request.getRequestedFrom().getFullName(),
                request.getAmount(),
                request.getStatus(),
                request.getNote(),
                request.getCreatedAt()
        );
    }
}



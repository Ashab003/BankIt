package com.project.BankIt_backend.beneficiary;

import com.project.BankIt_backend.beneficiary.dto.BeneficiaryAddRequestDTO;
import com.project.BankIt_backend.beneficiary.dto.BeneficiaryAddResponseDTO;
import com.project.BankIt_backend.beneficiary.dto.BeneficiarySearchResponseDTO;
import com.project.BankIt_backend.beneficiary.dto.MyBeneficiaryResponseDTO;
import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.audit.AuditLogService;
import com.project.BankIt_backend.common.exception.*;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.common.enums.AuditAction;
import com.project.BankIt_backend.account.AccountRepository;
import com.project.BankIt_backend.user.UserRepository;
import com.project.BankIt_backend.user.UserService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BeneficiaryService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final UserService userService;
    private final AuditLogService auditLogService;
    @Autowired
    private CacheManager cacheManager;

    @Transactional
    public BeneficiaryAddResponseDTO addBeneficiary(BeneficiaryAddRequestDTO dto){

        System.out.println("\nADD BENEFICIARY HIT\n");

        Account recieverAccount = accountRepository
                .findByAccountNo(
                        dto.getAccountNumber()
                )
                .filter(this::isCustomerAccount)
                .orElseThrow(
                        ()->new AccountNotFoundException("ACCOUNT INVALID")
                );
        User user = userService.getCurrentUser();
        String username = user.getUsername();

        User currentUser = userRepository
                .findByUsername(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found"));

        //cant add itself
        if(currentUser.getUserId().equals(
                recieverAccount.getUser().getUserId())) {

            throw new InvalidBeneficiaryException(
                    "The entered account belongs to you. Please enter a different account number.");
        }

        beneficiaryRepository
                .findByUser_UserIdAndBeneficiaryAccount_AccountId(
                        currentUser.getUserId(),
                        recieverAccount.getAccountId()
                )
                .ifPresent(b ->
                {
                    throw new BeneficiaryAlreadyExists(
                            "This beneficiary has already been added to your account.");
                });

        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setUser(currentUser);
        beneficiary.setBeneficiaryAccount(recieverAccount);
        beneficiary.setNickName(cleanNickName(dto.getNickName()));
        beneficiary.setCreatedAt(LocalDateTime.now());
        beneficiaryRepository.save(beneficiary);

        auditLogService.logAction(
                currentUser,
                AuditAction.BENEFICIARY_ADDED,
                LocalDateTime.now(),
                "Added beneficiary account: " + beneficiary.getBeneficiaryAccount().getAccountNo()
        );


        cacheManager
                .getCache("data_analytics")
                .evict(user.getUserId());

        return new BeneficiaryAddResponseDTO(
                beneficiary.getBeneficiaryId(),
                beneficiary.getBeneficiaryAccount()
                        .getUser()
                        .getFullName(),
                beneficiary.getBeneficiaryAccount()
                        .getAccountNo(),
                beneficiary.getCreatedAt()
        );
    }

    public List<MyBeneficiaryResponseDTO> getMyBeneficiaries() {

        User currentUser = userService.getCurrentUser();

        return beneficiaryRepository
                .findByUser_UserId(currentUser.getUserId())
                .stream()
                .map(this::convertToMyDTO)
                .toList();
    }

    public void removeBeneficiary(Long beneficiaryId) {

        User currentUser = userService.getCurrentUser();

        Beneficiary beneficiary = beneficiaryRepository
                .findById(beneficiaryId)
                .orElseThrow(() ->
                        new BeneficiaryNotFoundException("Beneficiary not found"));

        if (!beneficiary.getUser().getUserId()
                .equals(currentUser.getUserId())) {

            throw new BeneficiaryUnauthorizedAccessException(
                    "You are not authorized to delete this beneficiary.");
        }

        String removedAccountNo = beneficiary.getBeneficiaryAccount().getAccountNo();

        beneficiaryRepository.delete(beneficiary);

        //beneficiary count changed, so the cached dashboard is old now
        cacheManager
                .getCache("data_analytics")
                .evict(currentUser.getUserId());

        auditLogService.logAction(
                currentUser,
                AuditAction.BENEFICIARY_REMOVED,
                LocalDateTime.now(),
                "Removed beneficiary account: " + removedAccountNo
        );
    }

    private BeneficiaryAddResponseDTO convertToDTO(Beneficiary beneficiary) {

        return new BeneficiaryAddResponseDTO(
                beneficiary.getBeneficiaryId(),
                beneficiary.getBeneficiaryAccount()
                        .getUser()
                        .getFullName(),
                beneficiary.getBeneficiaryAccount()
                        .getAccountNo(),
                beneficiary.getCreatedAt()
        );
    }

    private MyBeneficiaryResponseDTO convertToMyDTO(Beneficiary beneficiary) {

        return new MyBeneficiaryResponseDTO(
                beneficiary.getBeneficiaryId(), // ✅ CORRECT
                beneficiary.getBeneficiaryAccount().getUser().getFullName(),
                beneficiary.getBeneficiaryAccount().getUser().getEmail(),
                beneficiary.getBeneficiaryAccount().getUser().getPhoneNumber(),
                beneficiary.getBeneficiaryAccount().getAccountNo(),
                beneficiary.getNickName()
        );
    }

    public MyBeneficiaryResponseDTO getBeneficiary(Long beneficiaryId) {
        User currentUser = userService.getCurrentUser();

        Beneficiary beneficiary = beneficiaryRepository
                .findById(beneficiaryId)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));

        // Security check
        if (!beneficiary.getUser().getUserId().equals(currentUser.getUserId())) {
            throw new BeneficiaryUnauthorizedAccessException("You are not authorized to access this beneficiary");
        }

        return convertToMyDTO(beneficiary);
    }

    @Transactional
    public MyBeneficiaryResponseDTO updateNickName(Long beneficiaryId, String nickName) {

        Beneficiary beneficiary = beneficiaryRepository
                .findById(beneficiaryId)
                .orElseThrow(() -> new BeneficiaryNotFoundException("Beneficiary not found"));

        if (!beneficiary.getUser().getUserId().equals(userService.getCurrentUser().getUserId())) {
            throw new BeneficiaryUnauthorizedAccessException("You are not authorized to change this beneficiary");
        }

        beneficiary.setNickName(cleanNickName(nickName));
        beneficiaryRepository.save(beneficiary);

        return convertToMyDTO(beneficiary);
    }

    private String cleanNickName(String nickName) {
        return nickName == null || nickName.isBlank() ? null : nickName.trim();
    }

    //the bank's own account is not a customer, so it cannot be found or added
    private boolean isCustomerAccount(Account account) {
        return !"SYSTEM".equals(account.getStatus());
    }

    public BeneficiarySearchResponseDTO findUserByAccountNumber(String accountNumber) {

        System.out.println("\nSEARCH BENEFICIARY HIT\n");

        //invalid account number
        Account recieverAccount = accountRepository
                .findByAccountNo(accountNumber)
                .filter(this::isCustomerAccount)
                .orElseThrow(() ->
                        new AccountNotFoundException("No account was found with the provided account number. Please check the account number and try again."));

        User user = recieverAccount.getUser();

        User currentUser = userService.getCurrentUser();


        //already added account should not be searched again
        beneficiaryRepository
                .findByUser_UserIdAndBeneficiaryAccount_AccountId(
                        currentUser.getUserId(),
                        recieverAccount.getAccountId()
                )
                .ifPresent(b ->
                {
                    throw new BeneficiaryAlreadyExists(
                            "Beneficiary with this account number already Exists");
                });

        //cant add itself
        if(currentUser.getUserId().equals(
                recieverAccount.getUser().getUserId())) {

            throw new InvalidBeneficiaryException(
                    "The entered account belongs to you. Please enter a different account number.");
        }

        return new BeneficiarySearchResponseDTO(
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                recieverAccount.getAccountNo()
        );
    }
}

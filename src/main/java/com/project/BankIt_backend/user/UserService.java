package com.project.BankIt_backend.user;

import com.project.BankIt_backend.common.exception.DuplicateUserException;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import com.project.BankIt_backend.common.exception.UsernameNotFoundException;
import com.project.BankIt_backend.user.dto.FullNameResponseDTO;
import com.project.BankIt_backend.user.dto.UpdateUserDTO;
import com.project.BankIt_backend.user.dto.UserResponseDTO;
import com.project.BankIt_backend.common.enums.AuditAction;
import com.project.BankIt_backend.audit.AuditLogService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final CacheManager cacheManager;

    public User getUserById(Long id){
        return userRepository.findByUserId(id).orElseThrow(
                () -> new UsernameNotFoundException("User not found by id: " + id)
        );
    }

    public User getUserByUsername(String username){
        return userRepository.findByUsername(username).orElseThrow(
                () -> new UsernameNotFoundException("User not found with the username: " + username)
        );
    }

    public UserResponseDTO getMyProfile() {
        return toUserResponse(getCurrentUser());
    }

    @Transactional
    public UserResponseDTO updateUser(Long id, UpdateUserDTO dto){

        User user = getUserById(id);

        if (hasText(dto.getFullName())) {
            user.setFullName(dto.getFullName().trim());
        }

        if (hasText(dto.getPhoneNumber()) && !dto.getPhoneNumber().equals(user.getPhoneNumber())) {

            if (userRepository.existsByPhoneNumber(dto.getPhoneNumber())) {
                throw new DuplicateUserException("This phone number is already used by another user");
            }
            user.setPhoneNumber(dto.getPhoneNumber());
        }

        if (hasText(dto.getEmail()) && !dto.getEmail().equals(user.getEmail())) {

            //login checks usernames first, so an email which is someone's username would log in to the wrong user
            boolean usedAsUsername = userRepository.findByUsername(dto.getEmail())
                    .filter(other -> !other.getUserId().equals(id))
                    .isPresent();

            if (usedAsUsername || userRepository.existsByEmail(dto.getEmail())) {
                throw new DuplicateUserException("This email is already registered");
            }
            user.setEmail(dto.getEmail());
        }

        userRepository.save(user);

        auditLogService.logAction(
                user,
                AuditAction.PROFILE_UPDATED,
                LocalDateTime.now(),
                "Profile updated"
        );

        return toUserResponse(user);
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    public void changePassword(Long id, String oldPassword, String newPassword){
        User user = getUserById(id);

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("Old password is incorrect");
        }

        String encodedPassword = passwordEncoder.encode(newPassword);

        user.setPassword(encodedPassword);

        userRepository.save(user);

        cacheManager.getCache("user_details")
                .evict(user.getUsername());

        auditLogService.logAction(
                user,
                AuditAction.PASSWORD_CHANGED,
                LocalDateTime.now(),
                "Password changed successfully"
        );
    }

    public void deactivateUser(Long id){
        User user = getUserById(id);

        user.setStatus("NOT_ACTIVE");
        userRepository.save(user);

        cacheManager.getCache("user_details")
                .evict(user.getUsername());
    }

    public List<UserResponseDTO> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .filter(user -> !isBankUser(user))
                .map(this::toUserResponse)
                .toList();
    }

    //the bank's own user is not a customer, so it is never shown, paid or deleted
    private boolean isBankUser(User user) {
        return "SYSTEM".equals(user.getStatus());
    }

    //returning only safe fields, never the User entity itself
    private UserResponseDTO toUserResponse(User user) {
        return new UserResponseDTO(
                user.getUserId(),
                user.getFullName(),
                user.getUsername(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getStatus(),
                user.getCreatedAt(),
                user.getRoles().stream()
                        .map(Role::getRoleName)
                        .toList()
        );
    }


    public User getCurrentUser() {

        String username = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        return userRepository
                .findByUsername(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found"));
    }

    public FullNameResponseDTO getUserFullName() {
        return new FullNameResponseDTO(
               getCurrentUser().getFullName()
        );
    }

    public User getUserByUsernameOrEmail(String usernameOrEmail) {

        return userRepository.findByUsername(usernameOrEmail)
                .or(() -> userRepository.findByEmail(usernameOrEmail))
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "User not found: " + usernameOrEmail
                        ));
    }

    public User getUserByPhoneNumberOrEmail(String PhoneNumberOrEmail) {

        //without this, an empty value would match any user who has no phone number
        if (PhoneNumberOrEmail == null || PhoneNumberOrEmail.isBlank()) {
            throw new UsernameNotFoundException("User not found");
        }

        return userRepository.findByPhoneNumber(PhoneNumberOrEmail)
                .or(() -> userRepository.findByEmail(PhoneNumberOrEmail))
                .filter(user -> !isBankUser(user))
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "User not found"
                        ));
    }

    public void deleteUser(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "User not found with id: " + userId
                        ));

        if (isBankUser(user)) {
            throw new InvalidRequestException("This user cannot be deleted");
        }

        if ("DELETED".equalsIgnoreCase(user.getStatus())) {
            throw new InvalidRequestException(
                    "User is already deleted"
            );
        }

        user.setStatus("DELETED");

        userRepository.save(user);

        auditLogService.logAction(
                user,
                AuditAction.PROFILE_UPDATED,
                LocalDateTime.now(),
                "User account marked as DELETED by admin"
        );
    }
}

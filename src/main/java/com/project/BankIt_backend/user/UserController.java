package com.project.BankIt_backend.user;

import com.project.BankIt_backend.user.dto.UserResponseDTO;
import com.project.BankIt_backend.user.dto.UpdateUserDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<UserResponseDTO> getAllUsers() {
        return userService.getAllUsers();
    }

    @GetMapping("/me")
    public UserResponseDTO getMyProfile() {
        return userService.getMyProfile();
    }

    @PutMapping("/me")
    public UserResponseDTO updateMyProfile(@Valid @RequestBody UpdateUserDTO dto) {
        return userService.updateUser(userService.getCurrentUser().getUserId(), dto);
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<String> deleteUser(@PathVariable Long userId) {

        userService.deleteUser(userId);

        return ResponseEntity.ok(
                "User marked as deleted successfully"
        );
    }
}

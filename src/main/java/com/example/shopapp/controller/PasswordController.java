package com.example.shopapp.controller;

import com.example.shopapp.dtos.ChangePasswordDTO;
import com.example.shopapp.services.User.IUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("${api.prefix}/password")
@RequiredArgsConstructor
@Slf4j
public class PasswordController {

    private final IUserService userService;

    @PostMapping("/change")
    public ResponseEntity<?> changePassword(@RequestBody ChangePasswordDTO dto) {
        try {
            Long userId = getCurrentUserId();

            // Verify old password
            boolean isValid = userService.verifyPassword(userId, dto.getOldPassword());
            if (!isValid) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Old password is incorrect"));
            }

            // Update password
            userService.updatePassword(userId, dto.getNewPassword());

            log.info("✅ Password changed for user: {}", userId);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Password changed successfully"));

        } catch (Exception e) {
            log.error("❌ Failed to change password", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new RuntimeException("User not authenticated");
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof com.example.shopapp.models.User) {
            return ((com.example.shopapp.models.User) principal).getId();
        }

        throw new RuntimeException("Unable to get user ID");
    }
}

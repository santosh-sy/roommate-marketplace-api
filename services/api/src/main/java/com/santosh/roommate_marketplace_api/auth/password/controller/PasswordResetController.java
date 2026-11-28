package com.santosh.roommate_marketplace_api.auth.password.controller;

import com.santosh.roommate_marketplace_api.auth.password.dto.ForgotPasswordRequest;
import com.santosh.roommate_marketplace_api.auth.password.dto.PasswordResetResponse;
import com.santosh.roommate_marketplace_api.auth.password.dto.ResetPasswordRequest;
import com.santosh.roommate_marketplace_api.auth.password.service.PasswordResetService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Password Reset", description = "Request and complete a password reset by email")
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/forgot-password")
    public PasswordResetResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return passwordResetService.requestReset(request.email());
    }

    @PostMapping("/reset-password")
    public PasswordResetResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return passwordResetService.resetPassword(request.token(), request.newPassword());
    }
}

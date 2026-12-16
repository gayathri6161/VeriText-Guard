package com.veritextguard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateUserStatusRequest(
        @NotBlank(message = "Account status is required.")
        String accountStatus,

        @Size(max = 250, message = "Reason must not exceed 250 characters.")
        String reason
) {
}

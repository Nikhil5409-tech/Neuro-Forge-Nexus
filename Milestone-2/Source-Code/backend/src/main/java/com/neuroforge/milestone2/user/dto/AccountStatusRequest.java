package com.neuroforge.milestone2.user.dto;

import com.neuroforge.milestone2.user.AccountStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AccountStatusRequest(
        @NotNull AccountStatus status,
        @Size(max = 1000) String note
) {
}

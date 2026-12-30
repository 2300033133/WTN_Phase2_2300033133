package com.payroll.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AttendanceOwnershipTransitionRequest(
        @NotNull @Positive Long expectedEpoch) {
}

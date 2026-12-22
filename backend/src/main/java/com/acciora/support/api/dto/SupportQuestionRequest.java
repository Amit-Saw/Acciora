package com.acciora.support.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record SupportQuestionRequest(@NotBlank @Size(max = 2000) String question, UUID orderId) {
}

package com.paystream.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(

		@NotBlank(message = "Conversation ID is required") @Size(max = 100, message = "Conversation ID cannot exceed 100 characters") String conversationId,

		@NotBlank(message = "Message cannot be empty") @Size(max = 4000, message = "Message cannot exceed 4000 characters") String message

) {
}

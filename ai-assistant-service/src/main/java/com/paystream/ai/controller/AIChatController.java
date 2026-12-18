
package com.paystream.ai.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import com.paystream.ai.dto.ChatRequest;
import com.paystream.ai.dto.ChatResponse;
import com.paystream.ai.service.AIChatService;

@RestController
@RequestMapping("/api/ai")
public class AIChatController {

	private final AIChatService aiChatService;

	public AIChatController(AIChatService aiChatService) {
		this.aiChatService = aiChatService;
	}

	@PostMapping("/chat")
	public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request,
			@AuthenticationPrincipal Jwt jwt) {

		String userId = jwt.getSubject();
		String accessToken = jwt.getTokenValue();
		String role = jwt.getClaimAsString("role");

		String answer = aiChatService.chat(userId, role, accessToken, request);

		return ResponseEntity.ok(new ChatResponse(request.conversationId(), answer));
	}
}

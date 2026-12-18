
package com.paystream.ai.service;

import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;

import com.paystream.ai.dto.ChatRequest;
import com.paystream.ai.tool.PayStreamTransactionTools;

@Service
public class AIChatService {

	private final ChatClient chatClient;
	private final PayStreamTransactionTools transactionTools;

	public AIChatService(ChatClient chatClient, PayStreamTransactionTools transactionTools) {

		this.chatClient = chatClient;
		this.transactionTools = transactionTools;
	}

	public String chat(String userId, String role, String accessToken, ChatRequest request) {

		String scopedConversationId = userId + ":" + request.conversationId();

		if (!"CUSTOMER".equals(role)) {
			return "Recent transaction history is currently available only to CUSTOMER accounts.";
		}

		var prompt = chatClient.prompt().system("""
				You are the PayStream AI Assistant.

				Answer questions clearly and accurately.
				Use the available transaction tool when the
				customer asks about recent transactions or
				payment history.

				Never invent transaction information.
				Never claim a transaction succeeded unless
				the returned transaction data confirms it.
				Do not request customer IDs or access tokens.
				""").user(request.message())
				.advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, scopedConversationId));

		if ("CUSTOMER".equals(role)) {
			prompt.tools(transactionTools).toolContext(Map.of("accessToken", accessToken));
		}

		return prompt.call().content();
	}
}

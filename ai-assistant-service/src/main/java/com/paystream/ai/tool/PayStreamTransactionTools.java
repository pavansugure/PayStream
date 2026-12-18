
package com.paystream.ai.tool;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class PayStreamTransactionTools {

	private final RestClient restClient;

	public PayStreamTransactionTools(@Value("${paystream.gateway.base-url}") String gatewayUrl) {

		this.restClient = RestClient.builder().baseUrl(gatewayUrl).build();
	}

	@Tool(description = """
			Retrieve the authenticated customer's 10 most recent
			PayStream transactions. Use this tool when the customer
			asks about recent payments, payment history, transaction
			statuses, or recent transaction amounts.
			Do not request or provide a customer ID.
			""")
	public String getRecentTransactions(ToolContext toolContext) {

		String accessToken = (String) toolContext.getContext().get("accessToken");

		if (accessToken == null || accessToken.isBlank()) {
			return "Unable to retrieve transactions: authentication is missing.";
		}

		try {
			String result = restClient.get().uri("/api/transactions/my/recent")
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).retrieve().body(String.class);

			return result != null ? result : "No transactions found.";

		} catch (RestClientResponseException ex) {

			if (ex.getStatusCode().value() == 401) {
				return "Your session is invalid or expired. Please log in again.";
			}

			if (ex.getStatusCode().value() == 403) {
				return "You do not have permission to access customer transactions.";
			}

			return "Transaction service returned an error: " + ex.getStatusCode().value();

		} catch (RestClientException ex) {

			return "Unable to connect to PayStream Transaction Service.";
		}
	}
}

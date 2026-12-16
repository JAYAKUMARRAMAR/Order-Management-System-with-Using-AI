package com.jayakumar.ai_assistant_service.tool;

import com.jayakumar.ai_assistant_service.client.AuthServiceClient;
import com.jayakumar.ai_assistant_service.dto.CustomerProfileResponse;
import com.jayakumar.ai_assistant_service.exception.CustomerIdentityException;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import com.jayakumar.ai_assistant_service.service.CustomerIdentityService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

@Component
public class ProfileMcpTools {

    private final CustomerIdentityService customerIdentityService;
    private final AuthServiceClient authServiceClient;

    public ProfileMcpTools(
            CustomerIdentityService customerIdentityService,
            AuthServiceClient authServiceClient) {
        this.customerIdentityService = customerIdentityService;
        this.authServiceClient = authServiceClient;
    }

    @McpTool(
            name = "get_my_profile",
            description = "Retrieves the authenticated customer's profile.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public CustomerProfileResponse getMyProfile() {
        long customerId = requireAuthenticatedCustomer();
        try {
            return authServiceClient.getCustomerProfile(customerId);
        } catch (AuthServiceClient.CustomerNotFoundException exception) {
            throw new OrderServiceException("Customer profile not found.");
        } catch (AuthServiceClient.EmailNotVerifiedException exception) {
            throw new OrderServiceException("Customer email is not verified.");
        }
    }

    private long requireAuthenticatedCustomer() {
        try {
            return customerIdentityService.getAuthenticatedCustomerId();
        } catch (IllegalStateException | CustomerIdentityException exception) {
            throw new OrderServiceException("Authenticated customer identity is required.");
        }
    }
}

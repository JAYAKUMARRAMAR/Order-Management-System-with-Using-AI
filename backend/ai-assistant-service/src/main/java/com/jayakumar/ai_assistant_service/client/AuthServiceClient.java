package com.jayakumar.ai_assistant_service.client;

import com.jayakumar.ai_assistant_service.dto.CustomerProfileResponse;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class AuthServiceClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthServiceClient.class);
    private static final String REQUEST_FAILED_MESSAGE = "Auth Service request failed.";
    private static final String CUSTOMER_NOT_FOUND_MESSAGE = "Customer profile not found.";
    private static final String EMAIL_NOT_VERIFIED_MESSAGE =
            "Customer email is not verified.";

    private final RestClient restClient;

    public AuthServiceClient(@Qualifier("authServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public CustomerProfileResponse getCustomerProfile(long customerId) {
        try {
            CustomerProfileResponse profile = restClient.get()
                    .uri("/internal/customers/{customerId}", customerId)
                    .retrieve()
                    .body(CustomerProfileResponse.class);
            if (profile == null) {
                throw new OrderServiceException(REQUEST_FAILED_MESSAGE);
            }
            return profile;
        } catch (RestClientResponseException exception) {
            LOGGER.warn(
                    "Auth Service request failed with status {} ({})",
                    exception.getStatusCode().value(),
                    exception.getClass().getSimpleName());
            throw safeDownstreamException(exception);
        } catch (RestClientException exception) {
            LOGGER.warn(
                    "Auth Service request failed ({})",
                    exception.getClass().getSimpleName());
            throw safeDownstreamException(exception);
        }
    }

    private static RuntimeException safeDownstreamException(
            RestClientException exception) {
        if (exception instanceof RestClientResponseException responseException) {
            int status = responseException.getStatusCode().value();
            if (status == 404) {
                return new CustomerNotFoundException(CUSTOMER_NOT_FOUND_MESSAGE);
            }
            if (status == 403) {
                return new EmailNotVerifiedException(EMAIL_NOT_VERIFIED_MESSAGE);
            }
        }
        return new OrderServiceException(REQUEST_FAILED_MESSAGE);
    }

    public static class CustomerNotFoundException extends RuntimeException {

        public CustomerNotFoundException(String message) {
            super(message);
        }
    }

    public static class EmailNotVerifiedException extends RuntimeException {

        public EmailNotVerifiedException(String message) {
            super(message);
        }
    }
}

package com.jayakumar.ai_assistant_service.tool;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.jayakumar.ai_assistant_service.client.ProductServiceClient;
import com.jayakumar.ai_assistant_service.dto.ProductDetailsResponse;
import com.jayakumar.ai_assistant_service.dto.ProductResponse;
import com.jayakumar.ai_assistant_service.dto.ProductSearchResponse;
import com.jayakumar.ai_assistant_service.dto.ProductsResponse;
import com.jayakumar.ai_assistant_service.exception.CustomerIdentityException;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import com.jayakumar.ai_assistant_service.service.CustomerIdentityService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class ProductMcpTools {

    private static final Set<String> SUPPORTED_SORT_FIELDS =
            Set.of("id", "name", "price", "category");
    private static final Set<String> SUPPORTED_DIRECTIONS =
            Set.of("asc", "desc");

    private final CustomerIdentityService customerIdentityService;
    private final ProductServiceClient productServiceClient;

    public ProductMcpTools(
            CustomerIdentityService customerIdentityService,
            ProductServiceClient productServiceClient) {
        this.customerIdentityService = customerIdentityService;
        this.productServiceClient = productServiceClient;
    }

    @McpTool(
            name = "get_all_products",
            description = "Retrieves all available products.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public ProductsResponse getAllProducts() {
        requireAuthenticatedJwt();
        List<ProductResponse> products = productServiceClient.getAllProducts();
        return new ProductsResponse(products);
    }

    @McpTool(
            name = "get_product_details",
            description = "Retrieves details of a product by its ID.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public ProductDetailsResponse getProductDetails(
            @McpToolParam(
                    description = "The positive integer ID of the product to retrieve.",
                    required = true) long productId) {
        requireAuthenticatedJwt();
        if (productId <= 0) {
            throw new IllegalArgumentException("productId must be a positive integer.");
        }

        try {
            ProductResponse product = productServiceClient.getProductDetails(productId);
            return new ProductDetailsResponse(true, "Product details retrieved.", product);
        } catch (ProductServiceClient.ProductNotFoundException exception) {
            return new ProductDetailsResponse(false, "Product not found.", null);
        }
    }

    @McpTool(
            name = "get_product",
            description = "Retrieves a product by its ID.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public ProductDetailsResponse getProduct(
            @McpToolParam(
                    description = "The positive integer ID of the product to retrieve.",
                    required = true) long productId) {
        requireAuthenticatedJwt();
        if (productId <= 0) {
            throw new IllegalArgumentException("productId must be a positive integer.");
        }

        try {
            ProductResponse product = productServiceClient.getProductDetails(productId);
            return new ProductDetailsResponse(true, "Product details retrieved.", product);
        } catch (ProductServiceClient.ProductNotFoundException exception) {
            return new ProductDetailsResponse(false, "Product not found.", null);
        } catch (OrderServiceException exception) {
            return new ProductDetailsResponse(
                    false,
                    "Product Service request failed.",
                    null);
        }
    }

    @McpTool(
            name = "search_products",
            description = "Searches products by name with pagination and sorting.",
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = true))
    public ProductSearchResponse searchProducts(
            @McpToolParam(
                    description = "The required non-blank product name to search.",
                    required = true) String name,
            @McpToolParam(
                    description = "The zero-based page number. Defaults to 0.",
                    required = false) Integer page,
            @McpToolParam(
                    description = "The page size from 1 to 50. Defaults to 10.",
                    required = false) Integer size,
            @McpToolParam(
                    description = "Sort field: id, name, price, or category. Defaults to id.",
                    required = false) String sortBy,
            @McpToolParam(
                    description = "Sort direction: asc or desc. Defaults to asc.",
                    required = false) String direction) {
        requireAuthenticatedJwt();

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must be non-blank.");
        }

        int resolvedPage = page == null ? 0 : page;
        if (resolvedPage < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0.");
        }

        int resolvedSize = size == null ? 10 : size;
        if (resolvedSize < 1 || resolvedSize > 50) {
            throw new IllegalArgumentException("size must be between 1 and 50.");
        }

        String resolvedSortBy = sortBy == null || sortBy.isBlank()
                ? "id"
                : sortBy.toLowerCase(Locale.ROOT);
        if (!SUPPORTED_SORT_FIELDS.contains(resolvedSortBy)) {
            throw new IllegalArgumentException(
                    "sortBy must be one of: id, name, price, category.");
        }

        String resolvedDirection = direction == null || direction.isBlank()
                ? "asc"
                : direction.toLowerCase(Locale.ROOT);
        if (!SUPPORTED_DIRECTIONS.contains(resolvedDirection)) {
            throw new IllegalArgumentException("direction must be asc or desc.");
        }

        return productServiceClient.searchProducts(
                name,
                resolvedPage,
                resolvedSize,
                resolvedSortBy,
                resolvedDirection);
    }

    private void requireAuthenticatedJwt() {
        try {
            customerIdentityService.getAuthenticatedCustomerId();
        } catch (IllegalStateException | CustomerIdentityException exception) {
            throw new OrderServiceException("Authenticated customer identity is required.");
        }
    }
}

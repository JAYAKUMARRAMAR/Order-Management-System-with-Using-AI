package com.jayakumar.ai_assistant_service.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;

import com.jayakumar.ai_assistant_service.client.ProductServiceClient;
import com.jayakumar.ai_assistant_service.dto.ProductDetailsResponse;
import com.jayakumar.ai_assistant_service.dto.ProductResponse;
import com.jayakumar.ai_assistant_service.dto.ProductSearchResponse;
import com.jayakumar.ai_assistant_service.dto.ProductsResponse;
import com.jayakumar.ai_assistant_service.exception.CustomerIdentityException;
import com.jayakumar.ai_assistant_service.exception.OrderServiceException;
import com.jayakumar.ai_assistant_service.service.CustomerIdentityService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ProductMcpToolsTest {

    private final CustomerIdentityService customerIdentityService =
            mock(CustomerIdentityService.class);
    private final ProductServiceClient productServiceClient =
            mock(ProductServiceClient.class);
    private final ProductMcpTools tools =
            new ProductMcpTools(customerIdentityService, productServiceClient);

    @BeforeEach
    void setAuthenticatedJwt() {
        Jwt jwt = Jwt.withTokenValue("unit-test-token")
                .header("alg", "HS256")
                .claim("customerId", 42L)
                .build();
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        when(customerIdentityService.getAuthenticatedCustomerId()).thenReturn(42L);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getAllProductsReturnsProductList() {
        List<ProductResponse> products = List.of(product(10L));
        when(productServiceClient.getAllProducts()).thenReturn(products);

        ProductsResponse response = tools.getAllProducts();

        assertEquals(products, response.products());
        verify(customerIdentityService).getAuthenticatedCustomerId();
        verify(productServiceClient).getAllProducts();
    }

    @Test
    void getProductDetailsReturnsRequestedProduct() {
        ProductResponse product = product(10L);
        when(productServiceClient.getProductDetails(10L)).thenReturn(product);

        ProductDetailsResponse response = tools.getProductDetails(10L);

        assertTrue(response.found());
        assertEquals("Product details retrieved.", response.message());
        assertEquals(product, response.product());
        verify(productServiceClient).getProductDetails(10L);
    }

    @Test
    void getProductReturnsRequestedProduct() {
        ProductResponse product = product(10L);
        when(productServiceClient.getProductDetails(10L)).thenReturn(product);

        ProductDetailsResponse response = tools.getProduct(10L);

        assertTrue(response.found());
        assertEquals("Product details retrieved.", response.message());
        assertEquals(product, response.product());
        verify(productServiceClient).getProductDetails(10L);
    }

    @Test
    void invalidProductIdIsRejectedWithoutCallingProductService() {
        assertThrows(IllegalArgumentException.class, () -> tools.getProductDetails(0));
        assertThrows(IllegalArgumentException.class, () -> tools.getProductDetails(-1));
        assertThrows(IllegalArgumentException.class, () -> tools.getProduct(0));
        assertThrows(IllegalArgumentException.class, () -> tools.getProduct(-1));

        verify(productServiceClient, never())
                .getProductDetails(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void productNotFoundReturnsGenericResponse() {
        when(productServiceClient.getProductDetails(999L))
                .thenThrow(new ProductServiceClient.ProductNotFoundException(
                        "private downstream detail"));

        ProductDetailsResponse response = tools.getProductDetails(999L);

        assertFalse(response.found());
        assertEquals("Product not found.", response.message());
        assertEquals(null, response.product());
        assertFalse(response.message().contains("private downstream detail"));
    }

    @Test
    void getProductReturnsGenericNotFoundResponse() {
        when(productServiceClient.getProductDetails(999L))
                .thenThrow(new ProductServiceClient.ProductNotFoundException(
                        "private downstream detail"));

        ProductDetailsResponse response = tools.getProduct(999L);

        assertFalse(response.found());
        assertEquals("Product not found.", response.message());
        assertEquals(null, response.product());
        assertFalse(response.message().contains("private downstream detail"));
    }

    @Test
    void getProductReturnsSafeServiceErrorResponse() {
        when(productServiceClient.getProductDetails(10L))
                .thenThrow(new OrderServiceException("private downstream detail"));

        ProductDetailsResponse response = tools.getProduct(10L);

        assertFalse(response.found());
        assertEquals("Product Service request failed.", response.message());
        assertEquals(null, response.product());
        assertFalse(response.message().contains("private downstream detail"));
    }

    @Test
    void searchProductsUsesPaginationAndSorting() {
        ProductSearchResponse expected = searchResponse();
        when(productServiceClient.searchProducts("phone", 1, 20, "price", "desc"))
                .thenReturn(expected);

        ProductSearchResponse response =
                tools.searchProducts("phone", 1, 20, "price", "desc");

        assertEquals(expected, response);
        verify(productServiceClient).searchProducts("phone", 1, 20, "price", "desc");
    }

    @Test
    void searchProductsAppliesDefaults() {
        ProductSearchResponse expected = searchResponse();
        when(productServiceClient.searchProducts("phone", 0, 10, "id", "asc"))
                .thenReturn(expected);

        ProductSearchResponse response =
                tools.searchProducts("phone", null, null, null, null);

        assertEquals(expected, response);
        verify(productServiceClient).searchProducts("phone", 0, 10, "id", "asc");
    }

    @Test
    void invalidPageAndSizeAreRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.searchProducts("phone", -1, 10, "id", "asc"));
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.searchProducts("phone", 0, 0, "id", "asc"));
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.searchProducts("phone", 0, 51, "id", "asc"));

        verify(productServiceClient, never()).searchProducts(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void invalidSortFieldAndDirectionAreRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.searchProducts("phone", 0, 10, "description", "asc"));
        assertThrows(
                IllegalArgumentException.class,
                () -> tools.searchProducts("phone", 0, 10, "id", "sideways"));

        verify(productServiceClient, never()).searchProducts(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void missingAuthenticationIsRejected() {
        doThrow(new IllegalStateException("missing authentication"))
                .when(customerIdentityService).getAuthenticatedCustomerId();

        assertThrows(OrderServiceException.class, tools::getAllProducts);

        doThrow(new CustomerIdentityException("invalid customer claim"))
                .when(customerIdentityService).getAuthenticatedCustomerId();
        assertThrows(
                OrderServiceException.class,
                () -> tools.getProductDetails(10L));

        verify(productServiceClient, never()).getAllProducts();
        verify(productServiceClient, never())
                .getProductDetails(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void toolsAreReadOnlyAndExposeNoCustomerIdParameter() throws NoSuchMethodException {
        Method getAllProducts = ProductMcpTools.class.getMethod("getAllProducts");
        Method getProductDetails =
                ProductMcpTools.class.getMethod("getProductDetails", long.class);
        Method getProduct =
                ProductMcpTools.class.getMethod("getProduct", long.class);
        Method searchProducts = ProductMcpTools.class.getMethod(
                "searchProducts",
                String.class,
                Integer.class,
                Integer.class,
                String.class,
                String.class);

        assertReadOnly(getAllProducts);
        assertReadOnly(getProductDetails);
        assertReadOnly(getProduct);
        assertReadOnly(searchProducts);

        assertEquals(0, getAllProducts.getParameterCount());
        assertEquals(1, getProductDetails.getParameterCount());
        assertTrue(getProductDetails.getParameters()[0].isAnnotationPresent(McpToolParam.class));
        assertEquals(1, getProduct.getParameterCount());
        assertTrue(getProduct.getParameters()[0].isAnnotationPresent(McpToolParam.class));
        assertEquals(5, searchProducts.getParameterCount());
        assertFalse(searchProducts.getParameters()[0].getName().equals("customerId"));
    }

    private static void assertReadOnly(Method method) {
        McpTool.McpAnnotations annotations =
                method.getAnnotation(McpTool.class).annotations();
        assertTrue(annotations.readOnlyHint());
        assertFalse(annotations.destructiveHint());
        assertTrue(annotations.idempotentHint());
        assertTrue(annotations.openWorldHint());
    }

    private static ProductResponse product(Long id) {
        return new ProductResponse(id, "Phone", "Smart phone", null, "Electronics");
    }

    private static ProductSearchResponse searchResponse() {
        return new ProductSearchResponse(
                List.of(product(10L)),
                1,
                20,
                21L,
                2,
                1,
                false,
                true,
                false);
    }
}

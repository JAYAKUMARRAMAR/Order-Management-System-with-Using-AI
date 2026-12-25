package com.jayakumar.ai_assistant_service.service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class AssistantToolRouter {

    private static final Pattern ORDER_ID_PATTERN = Pattern.compile(
            "\\border(?:\\s+(?:id|number|#))?\\s*(?:is|=|:)?\\s*#?(\\d+)\\b");
    private static final Pattern PRODUCT_ID_PATTERN = Pattern.compile(
            "\\bproduct(?:\\s+(?:id|number|#))?\\s*(?:is|=|:)?\\s*#?(\\d+)\\b");
    private static final Pattern QUANTITY_NAMED_PATTERN = Pattern.compile(
            "\\b(?:quantity|qty|amount)\\s*(?:is|=|:|of)?\\s*#?(\\d+)\\b");
    private static final Pattern QUANTITY_UNITS_PATTERN = Pattern.compile(
            "(?<!-)\\b(\\d+)\\s+(?:units?|pieces?|items?)\\b");
    private static final Pattern SEARCH_PRODUCTS_PATTERN = Pattern.compile(
            "\\b(?:search|find)\\b\\s+(?:for\\s+)?(?:products?|items?)"
                    + "(?:\\s+(?:for|named|named as|with name))?\\s*(.+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SEARCH_GENERIC_PATTERN = Pattern.compile(
            "\\b(?:search|find)\\b\\s+(?:for\\s+)?(?:products?|items?)?\\s*(.+)",
            Pattern.CASE_INSENSITIVE);

    public RoutingResult route(String message) {
        if (message == null || message.isBlank()) {
            return RoutingResult.noTool();
        }

        String normalized = message.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();

        if (isWriteIntent(normalized)) {
            return RoutingResult.noTool();
        }
        if (normalized.contains("my orders")
           || normalized.matches(
                ".*\\b(?:show|list|get|view|display)\\s+"
                + "(?:(?:my|recent|latest|newest|last|previous|top)\\s+)*"
                + "(?:\\d+\\s+)?orders\\b.*")
           || normalized.matches(".*\\bhow many orders\\b.*")
           || normalized.matches(".*\\borders\\s+(?:do|did)\\s+i\\s+have\\b.*")) {
        return RoutingResult.tool("get_my_orders");
        }
        if (normalized.contains("my profile")
                || normalized.matches(".*\\b(?:show|view|get)\\b.*\\bprofile\\b.*")) {
            return RoutingResult.tool("get_my_profile");
        }

        if (normalized.matches(".*\\b(?:what|which|show|list|get|view|display)\\b.*\\bproducts?\\b.*")
                && (normalized.contains("available")
                || normalized.contains("all products")
                || normalized.matches(".*\\b(?:list|show|get|view|display)\\s+products\\b.*"))) {
            return RoutingResult.tool("get_all_products");
        }
        if (normalized.matches(".*\\b(?:all|every)\\b.*\\bproducts\\b.*")) {
            return RoutingResult.tool("get_all_products");
        }

        Matcher searchMatcher = SEARCH_PRODUCTS_PATTERN.matcher(message);
        if (searchMatcher.find()) {
            String name = cleanSearchName(searchMatcher.group(1));
            if (!name.isBlank()) {
                Map<String, Object> arguments = new LinkedHashMap<>();
                arguments.put("name", name);
                arguments.put("page", 0);
                arguments.put("size", 10);
                arguments.put("sortBy", "id");
                arguments.put("direction", "asc");
                return RoutingResult.tool("search_products", arguments);
            }
            return RoutingResult.clarification(
                    "Please provide a product name to search.");
        }

        Matcher genericSearchMatcher = SEARCH_GENERIC_PATTERN.matcher(message);
        if (genericSearchMatcher.find()
        && (normalized.startsWith("search ")
        || normalized.startsWith("find "))
        && !normalized.contains("order")
        && !normalized.contains("profile")
        && !normalized.contains("stock")
        && !normalized.contains("inventory")) {
            String name = cleanSearchName(genericSearchMatcher.group(1));
            if (!name.isBlank()) {
                Map<String, Object> arguments = new LinkedHashMap<>();
                arguments.put("name", name);
                arguments.put("page", 0);
                arguments.put("size", 10);
                arguments.put("sortBy", "id");
                arguments.put("direction", "asc");
                return RoutingResult.tool("search_products", arguments);
            }
            return RoutingResult.clarification(
                    "Please provide a product name to search.");
        }

        if (isInventoryPolicyQuestion(normalized)) {
            return RoutingResult.noTool();
        }

        if (isStockIntent(normalized)) {
            Long productId = extractPositiveLong(normalized, PRODUCT_ID_PATTERN);
            if (productId == null) {
                return RoutingResult.clarification(
                        "Please provide a positive product ID.");
            }
            Map<String, Object> arguments = new LinkedHashMap<>();
            arguments.put("productId", productId);
            return RoutingResult.tool("get_product_stock", arguments);
        }

        if (isAvailabilityIntent(normalized)) {
            Long productId = extractPositiveLong(normalized, PRODUCT_ID_PATTERN);
            Integer quantity = extractPositiveQuantity(normalized);
            if (productId == null) {
                return RoutingResult.clarification(
                        "Please provide a positive product ID.");
            }
            if (quantity == null) {
                return RoutingResult.clarification(
                        "Please provide a positive quantity.");
            }
            Map<String, Object> arguments = new LinkedHashMap<>();
            arguments.put("productId", productId);
            arguments.put("quantity", quantity);
            return RoutingResult.tool("check_product_availability", arguments);
        }
        if (isOrderDetailIntent(normalized)) {
            Long orderId = extractPositiveLong(normalized, ORDER_ID_PATTERN);
            if (orderId == null) {
                return RoutingResult.clarification(
                        "Please provide a positive order ID.");
            }
            Map<String, Object> arguments = new LinkedHashMap<>();
            arguments.put("orderId", orderId);
            return RoutingResult.tool("get_order_details", arguments);
        }

        if (isProductDetailIntent(normalized)) {
            Long productId = extractPositiveLong(normalized, PRODUCT_ID_PATTERN);
            if (productId == null) {
                return RoutingResult.clarification(
                        "Please provide a positive product ID.");
            }
            Map<String, Object> arguments = new LinkedHashMap<>();
            arguments.put("productId", productId);
            return RoutingResult.tool("get_product_details", arguments);
        }

        return RoutingResult.noTool();
    }

    public RoutingResult routeMessage(String message) {
        return route(message);
    }

    private static boolean isWriteIntent(String normalized) {
        return normalized.matches(
                        ".*\\b(?:create|add|place|pay|payment|purchase|buy|cancel|refund|"
                                + "delete|remove|update|change|reserve|restock|return)\\b.*")
                && (normalized.contains("order")
                || normalized.contains("payment")
                || normalized.contains("product")
                || normalized.contains("inventory")
                || normalized.contains("stock"));
    }

    private static boolean isInventoryPolicyQuestion(String normalized) {
        boolean inventoryConcept = normalized.contains("inventory")
                || normalized.contains("stock");

        boolean orderLifecycle = normalized.contains("order")
                && (normalized.contains("cancel")
                || normalized.contains("release")
                || normalized.contains("reserve"));

        boolean lookupIntent = normalized.matches(
                ".*\\b(?:check|show|get|view|available|availability|quantity)\\b.*")
                || normalized.contains("how much");

        return inventoryConcept && orderLifecycle && !lookupIntent;
    }

    private static boolean isStockIntent(String normalized) {
        return normalized.matches(
                        ".*\\b(?:check|show|get|view|find|retrieve)\\b.*\\b(?:stock|inventory)\\b.*")
                || normalized.matches(
                        ".*\\b(?:stock|inventory)\\b.*\\b(?:for|of)\\s+product\\b.*")
                || normalized.matches(".*\\bon\\s+hand\\b.*");
    }

    private static boolean isAvailabilityIntent(String normalized) {
        return normalized.matches(
                        ".*\\b(?:check|verify|confirm)\\b.*\\b(?:availability|available)\\b.*")
                || normalized.matches(
                        ".*\\b(?:availability|available)\\b.*\\b(?:for|of)\\s+product\\b.*")
                || normalized.matches(
                        ".*\\bis\\s+(?:the\\s+)?product\\b.*\\bavailable\\b.*");
    }

    private static boolean isOrderDetailIntent(String normalized) {
        if (!normalized.contains("order")) {
            return false;
        }
        return normalized.matches(
                        ".*\\b(?:details?|status|track|show|list|get|view|find|retrieve)\\b.*")
                || normalized.matches("^\\s*order(?:\\s+(?:id|number|#))?\\s*[#:=-]?\\s*\\d+.*");
    }

    private static boolean isProductDetailIntent(String normalized) {
        if (!normalized.contains("product")) {
            return false;
        }
        return normalized.matches(
                        ".*\\b(?:show|list|get|view|find|retrieve)\\b.*\\bproducts?\\b.*")
                || normalized.matches(
                        ".*\\bproduct\\b.*\\b(?:details?|information)\\b.*")
                || normalized.matches(
                        "^\\s*product(?:\\s+(?:id|number|#))?\\s*[#:=-]?\\s*\\d+.*");
    }

    private static Long extractPositiveLong(String normalized, Pattern pattern) {
        Matcher matcher = pattern.matcher(normalized);
        if (!matcher.find()) {
            return null;
        }
        try {
            long value = Long.parseLong(matcher.group(1));
            return value > 0 ? value : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static Integer extractPositiveQuantity(String normalized) {
        Matcher namedMatcher = QUANTITY_NAMED_PATTERN.matcher(normalized);
        if (namedMatcher.find()) {
            Integer value = parsePositiveInt(namedMatcher.group(1));
            if (value != null) {
                return value;
            }
        }

        Matcher unitsMatcher = QUANTITY_UNITS_PATTERN.matcher(normalized);
        if (unitsMatcher.find()) {
            return parsePositiveInt(unitsMatcher.group(1));
        }
        return null;
    }

    private static Integer parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String cleanSearchName(String name) {
        if (name == null) {
            return "";
        }
        return name.trim()
                .replaceAll("[.!?]+$", "")
                .trim();
    }

    public record RoutingResult(
            Optional<String> toolName,
            Map<String, Object> arguments,
            Optional<String> clarificationMessage) {

        public RoutingResult {
            if (toolName == null) {
                toolName = Optional.empty();
            }
            if (arguments == null) {
                arguments = Map.of();
            } else {
                arguments = Map.copyOf(arguments);
            }
            if (clarificationMessage == null) {
                clarificationMessage = Optional.empty();
            }
        }

        public static RoutingResult noTool() {
            return new RoutingResult(
                    Optional.empty(),
                    Map.of(),
                    Optional.empty());
        }

        public static RoutingResult tool(String toolName) {
            return tool(toolName, Map.of());
        }

        public static RoutingResult tool(
                String toolName,
                Map<String, Object> arguments) {
            return new RoutingResult(
                    Optional.of(toolName),
                    arguments,
                    Optional.empty());
        }

        public static RoutingResult clarification(String message) {
            return new RoutingResult(
                    Optional.empty(),
                    Map.of(),
                    Optional.of(message));
        }

        public Optional<String> getToolName() {
            return toolName();
        }

        public Map<String, Object> getArguments() {
            return arguments();
        }

        public Optional<String> getClarificationMessage() {
            return clarificationMessage();
        }

        public Optional<String> getClarification() {
            return clarificationMessage();
        }
    }
}

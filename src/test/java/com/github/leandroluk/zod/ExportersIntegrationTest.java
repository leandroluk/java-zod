package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

// @spec REQ-EXP-001
// @spec REQ-EXP-005
// @spec REQ-EXP-006
// @spec REQ-GQL-001
class ExportersIntegrationTest {

    @AfterEach
    void tearDown() {
        SchemaIdRegistry.clearForTest();
    }

    public record OrderItem(String sku, int qty) {}

    public record Order(String id, OrderItem item, List<String> tags) {}

    @Test
    void exportsAndReimportsStructOrderToJsonSchemaAndGraphQL() {
        StructSchemaHolder holder = new StructSchemaHolder();
        holder.itemSchema = Z.struct(OrderItem.class, s -> s
                .field(OrderItem::sku, Z.string().min(3))
                .field(OrderItem::qty, Z.integer().min(1))
        ).meta(m -> m.id("OrderItem"));

        holder.orderSchema = Z.struct(Order.class, s -> s
                .field(Order::id, Z.uuid())
                .field(Order::item, holder.itemSchema)
                .field(Order::tags, Z.array(Z.string()).optional())
        ).meta(m -> m.id("Order"));

        String openApi = Z.toOpenApiSchema(holder.orderSchema);
        assertTrue(openApi.contains("\"sku\""));
        assertTrue(openApi.contains("\"format\":\"uuid\""));

        Schema<?> dynamic = Z.fromJsonSchema(Z.toJsonSchema(holder.orderSchema));
        Map<String, Object> validPayload = Map.of(
                "id", "550e8400-e29b-41d4-a716-446655440000",
                "item", Map.of("sku", "ABC", "qty", 2)
        );
        assertTrue(dynamic.safeParse(validPayload).isSuccess());
        assertFalse(dynamic.safeParse(Map.of("id", "bad", "item", Map.of("sku", "A", "qty", 0))).isSuccess());

        String sdl = Z.toGraphQLSDL(holder.orderSchema);
        assertTrue(sdl.contains("type Order {"));
        assertTrue(sdl.contains("item: OrderItem!"));
        assertTrue(sdl.contains("tags: [String!]"));
        assertEquals(sdl, Z.toGraphQLSDL(holder.orderSchema));
    }

    private static final class StructSchemaHolder {
        Schema<OrderItem> itemSchema;
        Schema<Order> orderSchema;
    }
}

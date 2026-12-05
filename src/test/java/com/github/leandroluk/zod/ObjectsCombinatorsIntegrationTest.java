package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class ObjectsCombinatorsIntegrationTest {

    record EventItem(String kind, String name) {}

    // @spec REQ-OBJ-004
    // @spec REQ-OBJ-010
    // @spec REQ-COMB-002
    @Test
    void sharedStructAndDiscriminatedUnionShouldScaleAcrossVirtualThreads() throws Exception {
        var eventStruct = Z.struct(EventItem.class, s -> {
            s.field(EventItem::kind, Z.literal("created", "updated"));
            s.field(EventItem::name, Z.string().trim().min(2));
        });

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<EventItem>> futures = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                final int idx = i;
                futures.add(executor.submit(() -> eventStruct.parseJson(
                        "{\"kind\":\"created\",\"name\":\"  item-" + idx + "  \"}",
                        ParseOptions.locale(idx % 2 == 0 ? "en" : "pt-BR")
                )));
            }
            for (int i = 0; i < futures.size(); i++) {
                EventItem item = futures.get(i).get();
                assertEquals("created", item.kind());
                assertEquals("item-" + i, item.name());
            }
        }

        var v1 = Z.object(s -> {
            s.field("v", Z.literal("1"));
            s.field("data", Z.string());
        });
        var v2 = Z.object(s -> {
            s.field("v", Z.literal("2"));
            s.field("count", Z.int32());
        });
        var envelope = Z.discriminatedUnion("v", v1, v2);
        assertEquals(Map.of("v", "2", "count", 7), envelope.parseJson("{\"v\":\"2\",\"count\":7}"));
    }
}

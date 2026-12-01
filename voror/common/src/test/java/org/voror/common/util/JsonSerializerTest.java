package org.voror.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JsonSerializerTest {

    @Test
    void testSerializeDeserialize() {
        TestObject obj = new TestObject("Alice", 30);
        String json = JsonSerializer.serialize(obj);
        assertNotNull(json);
        assertTrue(json.contains("Alice"));
        assertTrue(json.contains("30"));

        TestObject deserialized = JsonSerializer.deserialize(json, TestObject.class);
        assertEquals("Alice", deserialized.name());
        assertEquals(30, deserialized.age());
    }

    @Test
    void testSerializeAsBytes() {
        TestObject obj = new TestObject("Bob", 25);
        byte[] bytes = JsonSerializer.serializeAsBytes(obj);
        assertNotNull(bytes);
        assertTrue(bytes.length > 0);
    }

    record TestObject(String name, int age) {}
}

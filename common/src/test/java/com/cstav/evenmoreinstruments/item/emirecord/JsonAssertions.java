package com.cstav.evenmoreinstruments.item.emirecord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Compares JSON more strictly than {@link JsonElement#equals}, which takes {@code 1} and {@code 1.0} as equal
 */
final class JsonAssertions {
    private JsonAssertions() {}

    /**
     * Asserts the same keys and nesting, and primitives of the same kind written the same way
     * ({@code 0} is not {@code false}, {@code 1.0} is not {@code 1}). Key order is ignored.
     */
    static void assertSameJson(final JsonElement expected, final JsonElement actual) {
        assertSameJson(expected, actual, "$");
    }

    private static void assertSameJson(final JsonElement expected, final JsonElement actual, final String path) {
        if (expected instanceof JsonObject expectedObject) {
            assertInstanceOf(JsonObject.class, actual, path);
            final JsonObject actualObject = actual.getAsJsonObject();

            assertEquals(expectedObject.keySet(), actualObject.keySet(), path + " keys");
            for (final String key : expectedObject.keySet()) {
                assertSameJson(expectedObject.get(key), actualObject.get(key), path + "." + key);
            }
        } else if (expected instanceof JsonArray expectedArray) {
            assertInstanceOf(JsonArray.class, actual, path);
            final JsonArray actualArray = actual.getAsJsonArray();

            assertEquals(expectedArray.size(), actualArray.size(), path + " size");
            for (int i = 0; i < expectedArray.size(); i++) {
                assertSameJson(expectedArray.get(i), actualArray.get(i), path + "[" + i + "]");
            }
        } else {
            assertInstanceOf(JsonPrimitive.class, actual, path);
            final JsonPrimitive expectedPrimitive = expected.getAsJsonPrimitive(), actualPrimitive = actual.getAsJsonPrimitive();

            assertEquals(expectedPrimitive.isNumber(), actualPrimitive.isNumber(), path + " is a number");
            assertEquals(expectedPrimitive.isBoolean(), actualPrimitive.isBoolean(), path + " is a boolean");
            assertEquals(expectedPrimitive.isString(), actualPrimitive.isString(), path + " is a string");
            assertEquals(expectedPrimitive.getAsString(), actualPrimitive.getAsString(), path);
        }
    }
}

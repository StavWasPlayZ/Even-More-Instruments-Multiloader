package com.cstav.evenmoreinstruments.client.gui.instrument.partial;

import com.cstav.evenmoreinstruments.client.gui.instrument.pipa.PipaSoundType;
import com.cstav.evenmoreinstruments.client.gui.instrument.violin.ViolinSoundType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CyclableSoundTypeTest {

    @Test
    void pipaCyclesThroughAllTypes() {
        assertCyclesThroughAll(PipaSoundType.values());
    }

    @Test
    void violinCyclesThroughAllTypes() {
        assertCyclesThroughAll(ViolinSoundType.values());
    }

    private static <T extends Enum<T> & CyclableSoundType<T>> void assertCyclesThroughAll(final T[] values) {
        final List<T> visited = new ArrayList<>();

        T current = values[0];
        for (int i = 0; i < values.length; i++) {
            visited.add(current);
            current = current.getNext();
        }

        assertEquals(List.of(values), visited, "Visits every type in order");
        assertSame(values[0], current, "Wraps back to the first type");
    }
}

package com.cstav.evenmoreinstruments.block.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LooperVolumeTest {

    @Test
    void everyVolumeSurvivesItsRoundTrip() {
        for (int volume = 0; volume <= 100; volume++) {
            assertEquals(volume, LooperBlockEntity.fromStoredVolume(LooperBlockEntity.toStoredVolume(volume)));
        }
    }

    @Test
    void storedVolumeKeepsItsFormat() {
        assertEquals(.53f, LooperBlockEntity.toStoredVolume(53));
        assertEquals(53, LooperBlockEntity.fromStoredVolume(.53f));
    }
}

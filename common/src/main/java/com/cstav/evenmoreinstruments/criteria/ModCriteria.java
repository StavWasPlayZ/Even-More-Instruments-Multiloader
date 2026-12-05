package com.cstav.evenmoreinstruments.criteria;

import com.cstav.evenmoreinstruments.EMIMain;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;

public class ModCriteria {

    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
        DeferredRegister.create(EMIMain.MODID, Registries.TRIGGER_TYPE);

    public static void load() {
        TRIGGERS.register();
    }

    /**
     * {@code evenmoreinstruments:record_injected}. Up to 1.20.4 trigger ids took no namespace,
     * and this one was {@code evenmoreinstruments_record_injected}.
     */
    public static final RegistrySupplier<RecordInjectedTrigger> RECORD_INJECTED_TRIGGER =
        TRIGGERS.register("record_injected", RecordInjectedTrigger::new);
}

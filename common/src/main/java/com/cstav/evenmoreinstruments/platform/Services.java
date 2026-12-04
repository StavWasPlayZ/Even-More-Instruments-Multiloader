package com.cstav.evenmoreinstruments.platform;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.platform.services.ICreativeTabHelper;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;

import java.util.ServiceLoader;
import java.util.function.Supplier;

/**
 * The platform-specific behavior Architectury API does not cover.
 * Implementations live in the loader modules and are bound through {@code META-INF/services}.
 * Services resolve lazily, on first use.
 */
public class Services {

    private static final Supplier<IModDataHelper> MOD_DATA = lazy(IModDataHelper.class);
    private static final Supplier<ICreativeTabHelper> CREATIVE_TAB = lazy(ICreativeTabHelper.class);

    public static IModDataHelper modData() {
        return MOD_DATA.get();
    }
    public static ICreativeTabHelper creativeTab() {
        return CREATIVE_TAB.get();
    }


    private static <T> Supplier<T> lazy(final Class<T> clazz) {
        return new Supplier<>() {
            private T instance;

            @Override
            public synchronized T get() {
                if (instance == null) {
                    instance = load(clazz);
                }

                return instance;
            }
        };
    }

    /**
     * @throws IllegalStateException if the running loader ships no implementation,
     *                               which always means a missing {@code META-INF/services} entry
     */
    private static <T> T load(final Class<T> clazz) {
        final T service = ServiceLoader.load(clazz)
            .findFirst()
            .orElseThrow(() -> new IllegalStateException(
                "No implementation of " + clazz.getName() + " was found. " +
                "Every platform service needs a META-INF/services entry in each loader module."
            ));

        EMIMain.LOGGER.debug("Loaded {} for service {}", service.getClass().getName(), clazz.getName());
        return service;
    }

}

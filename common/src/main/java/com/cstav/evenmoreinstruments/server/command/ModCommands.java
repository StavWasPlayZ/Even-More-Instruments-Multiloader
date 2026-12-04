package com.cstav.evenmoreinstruments.server.command;

import dev.architectury.event.events.common.CommandRegistrationEvent;

public class ModCommands {

    public static void register() {
        CommandRegistrationEvent.EVENT.register((dispatcher, registryAccess, environment) ->
            EMIRecordCommand.register(dispatcher)
        );
    }

}

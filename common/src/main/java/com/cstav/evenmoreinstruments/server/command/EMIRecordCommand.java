package com.cstav.evenmoreinstruments.server.command;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.item.emirecord.RecordRepository;
import com.cstav.evenmoreinstruments.item.emirecord.WritableRecordItem;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.util.Optional;

public class EMIRecordCommand {
    // Since 26.4 a command's suggestions must be one of vanilla's suggestion types
    private static final SuggestionProvider<CommandSourceStack> SUGGEST_RECORDS = SuggestionProviders.serverOnly(
        (server, context, builder) -> SuggestionContext.suggestResource(
            RecordRepository.listGeneratedRecords(),
            builder
        )
    );

    // The errors below pass record ids as strings:
    // Chat can only send translation arguments that are components or primitives,
    // and fails to encode an Identifier.
    private static final DynamicCommandExceptionType ERROR_NO_ITEM = new DynamicCommandExceptionType((player) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.no_record", player)
    );
    private static final DynamicCommandExceptionType ERROR_RECORD_ALREADY_BURNED = new DynamicCommandExceptionType((player) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.record_already_burned", player)
    );
    private static final DynamicCommandExceptionType ERROR_RECORD_BURNED = new DynamicCommandExceptionType((player) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.record_burned", player)
    );
    private static final DynamicCommandExceptionType ERROR_RECORD_EMPTY = new DynamicCommandExceptionType((player) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.record_empty", player)
    );
    private static final DynamicCommandExceptionType ERROR_RECORD_INVALID = new DynamicCommandExceptionType((id) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.record_invalid", id.toString())
    );
    private static final DynamicCommandExceptionType ERROR_TOO_MANY = new DynamicCommandExceptionType((player) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.too_many", player)
    );
    private static final DynamicCommandExceptionType ERROR_INVALID_NAMESPACE = new DynamicCommandExceptionType((id) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.invalid_namespace", EMIMain.MODID, id.toString())
    );
    private static final DynamicCommandExceptionType ERROR_ILLEGAL_NAME = new DynamicCommandExceptionType((name) ->
        Component.translatable("commands.evenmoreinstruments.emirecord.failed.illegal_name", name.toString())
    );


    public static void register(CommandDispatcher<CommandSourceStack> pDispatcher) {
        pDispatcher.register(Commands.literal("emirecord")
            .then(Commands.literal("burn")
                .then(Commands.argument("record", IdentifierArgument.id())
                    .suggests(SUGGEST_RECORDS)
                    .executes((stack) -> loadRecordToHand(stack, stack.getSource().getPlayerOrException()))
                    .then(Commands.argument("target", EntityArgument.player())
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .executes((stack) -> loadRecordToHand(stack, EntityArgument.getPlayer(stack,"target")))
                    )
                )
            )
            .then(Commands.literal("save")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                // Not "record" like remove's: NeoForge copies the command tree for each player through a map keyed by
                // node equality, which ignores suggestions. Two same-named argument leaves would be equal there, and
                // remove would get save's copy, without record suggestions.
                .then(Commands.argument("name", IdentifierArgument.id())
                    .executes(EMIRecordCommand::saveRecord)
                )
            )
            .then(Commands.literal("remove")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.argument("record", IdentifierArgument.id())
                    .suggests(SUGGEST_RECORDS)
                    .executes(EMIRecordCommand::removeRecord)
                )
            )
        );
    }

    private static int saveRecord(CommandContext<CommandSourceStack> stack) throws CommandSyntaxException {
        final Player target = stack.getSource().getPlayerOrException();

        final Identifier saveLoc = IdentifierArgument.getId(stack, "name");

        if (saveLoc.getNamespace().equals(EMIMain.MODID)) {
            throw ERROR_INVALID_NAMESPACE.create(saveLoc);
        }
        // Periods are disallowed because we later strip away the files' extensions.
        if (saveLoc.getPath().contains(".")) {
            throw ERROR_ILLEGAL_NAME.create(saveLoc);
        }


        final Optional<ItemStack> record = CommonUtil.getItemInBothHands(target, ModItems.RECORD_WRITABLE.get());

        if (record.isEmpty()) {
            throw ERROR_NO_ITEM.create(target.getDisplayName());
        }

        if (!((WritableRecordItem) record.get().getItem()).isBurned(record.get())) {
            throw ERROR_RECORD_EMPTY.create(target.getDisplayName());
        }


        final RecordChannel channel = record.get().get(ModDataComponents.CHANNEL.get());
        if (channel == null) {
            if (record.get().has(ModDataComponents.BURNED_MEDIA.get())) {
                throw ERROR_RECORD_BURNED.create(target.getDisplayName());
            }

            throw ERROR_RECORD_EMPTY.create(target.getDisplayName());
        }

        try {
            RecordRepository.saveRecord(saveLoc, channel);
        } catch (IOException e) {
            EMIMain.LOGGER.error("Error encountered while saving record data", e);
            throw new RuntimeException(e);
        }

        stack.getSource().sendSuccess(() -> Component.translatable("commands.evenmoreinstruments.emirecord.success.record_saved"), true);
        return 1;
    }

    private static int loadRecordToHand(CommandContext<CommandSourceStack> stack, Player target) throws CommandSyntaxException {
        final Optional<ItemStack> record = CommonUtil.getItemInBothHands(target, ModItems.RECORD_WRITABLE.get());

        if (record.isEmpty()) {
            throw ERROR_NO_ITEM.create(target.getDisplayName());
        }
        if (record.get().getCount() > 1) {
            throw ERROR_TOO_MANY.create(target.getDisplayName());
        }

        if (((WritableRecordItem) record.get().getItem()).isBurned(record.get())) {
            throw ERROR_RECORD_ALREADY_BURNED.create(target.getDisplayName());
        }


        final Identifier recordName = stack.getArgument("record", Identifier.class);
        final Optional<RecordChannel> recordChannel = RecordRepository.getRecord(recordName);

        if (recordChannel.isEmpty()) {
            throw ERROR_RECORD_INVALID.create(recordName);
        }

        record.get().set(ModDataComponents.BURNED_MEDIA.get(), recordName);

        stack.getSource().sendSuccess(() -> Component.translatable("commands.evenmoreinstruments.emirecord.success.record_burned"), true);
        return 1;
    }

    private static int removeRecord(CommandContext<CommandSourceStack> stack) throws CommandSyntaxException {
        final Identifier name = IdentifierArgument.getId(stack, "record");
        if (name.getNamespace().equals(EMIMain.MODID))
            throw ERROR_INVALID_NAMESPACE.create(name);

        try {
            RecordRepository.removeRecord(name);
        } catch (Exception e) {
            // just assume its i/o
            throw ERROR_RECORD_INVALID.create(name);
        }

        stack.getSource().sendSuccess(() -> Component.translatable("commands.evenmoreinstruments.emirecord.success.record_removed"), true);
        return 1;
    }
}

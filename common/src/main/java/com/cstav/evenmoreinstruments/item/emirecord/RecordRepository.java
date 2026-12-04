package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.EMIMain;
import com.google.common.collect.Streams;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.utils.GameInstance;
import net.minecraft.FileUtil;
import net.minecraft.ResourceLocationException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class RecordRepository {
    // idk of thread safety is important here, idk how minecraft handles data loading. better be safe than sorry.
    private static final ConcurrentHashMap<ResourceLocation, CompoundTag> RECORDS = new ConcurrentHashMap<>();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String RECORDS_DIR = "records";
    private static final String DATA_DIR = EMIMain.MODID+"/"+RECORDS_DIR;
    private static final List<String> DATA_DIR_PATH = List.of(EMIMain.MODID, RECORDS_DIR);

    public static Optional<CompoundTag> getRecord(final ResourceLocation loc) {
        return RECORDS.containsKey(loc)
            ? Optional.of(RECORDS.get(loc).copy())
            : tryGetRecordFromGen(loc);
    }
    public static Set<ResourceLocation> getRecords() {
        return Collections.unmodifiableSet(RECORDS.keySet());
    }

    private static Optional<CompoundTag> tryGetRecordFromGen(final ResourceLocation loc) {
        try {
            final Path file = getRecordPath(loc, true);

            try (final BufferedReader reader = Files.newBufferedReader(file)) {
                loadRecord(loc, JsonParser.parseReader(reader));
            } catch (Exception e) {
                return Optional.empty();
            }

            return Optional.of(RECORDS.get(loc).copy());
        } catch (Exception e) {
            return Optional.empty();
        }
    }


    private static final Gson GSON = new Gson();
    private static final ResourceLocation BURNED_RECORDS_ID = new ResourceLocation(EMIMain.MODID, "burned_record_resources");

    /**
     * Loads the burned records shipped in data packs, under {@code data/<namespace>/evenmoreinstruments/records},
     * as {@code <namespace>:<path(!.json)>}.
     */
    public static void register() {
        ReloadListenerRegistry.register(PackType.SERVER_DATA, new SimpleJsonResourceReloadListener(GSON, DATA_DIR) {
            @Override
            protected void apply(@NotNull Map<ResourceLocation, JsonElement> records,
                                 @NotNull ResourceManager resourceManager,
                                 @NotNull ProfilerFiller profiler) {
                reloadRecords(records);
            }

            @Override
            public @NotNull String getName() {
                return BURNED_RECORDS_ID.toString();
            }
        }, BURNED_RECORDS_ID);
    }

    private static void reloadRecords(final Map<ResourceLocation, JsonElement> records) {
        RECORDS.clear();
        records.forEach(RecordRepository::loadRecord);
    }
    private static void loadRecord(final ResourceLocation loc, final JsonElement channelObj) {
        RECORDS.put(loc, (CompoundTag) JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, channelObj));
        LOGGER.info("Successfully loaded burned record {}", loc);
    }


    public static Stream<ResourceLocation> listRecords(final boolean includeBuiltIn) {
        return Streams.concat(
            // Datapacks
            getRecords().stream()
                // Only non-built-ins
                .filter((loc) -> !loc.getNamespace().equals(EMIMain.MODID) || includeBuiltIn),
            // Generated
            listGeneratedRecords().stream()
        ).distinct();
    }

    /**
     * @return The records saved in-game, under {@code generated/<namespace>/evenmoreinstruments/records},
     * with the same ids data-pack records get
     */
    private static List<ResourceLocation> listGeneratedRecords() {
        final FileToIdConverter converter = FileToIdConverter.json(DATA_DIR);
        final List<ResourceLocation> records = new ArrayList<>();

        // Collected while the directory stream is open
        try (final Stream<Path> namespaces = Files.list(getGenPath())) {
            namespaces.filter(Files::isDirectory).forEach((namespacePath) -> PathPackResources.listPath(
                namespacePath.getFileName().toString(), namespacePath, DATA_DIR_PATH,
                (file, resource) -> {
                    if (file.getPath().endsWith(".json")) {
                        records.add(converter.fileToId(file));
                    }
                }
            ));
        } catch (IOException e) {
            LOGGER.error("Failed to list generated records", e);
        }

        return records;
    }

    public static void saveRecord(final ResourceLocation name, final CompoundTag channel) throws IOException {
        final Path path = getRecordPath(name, false);
        Files.createDirectories(path.getParent());

        try (final FileWriter outStream = new FileWriter(path.toFile())) {
            final JsonElement jsonData = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, channel);

            final Gson gson = new GsonBuilder().setPrettyPrinting().create();
            gson.toJson(jsonData, outStream);
        }

        RECORDS.put(name, channel);
    }

    public static void removeRecord(final ResourceLocation name) throws IOException {
        final Path path = getRecordPath(name, true);

        if (!Files.isRegularFile(path))
            throw new ResourceLocationException("Could not find resource "+name);

        Files.delete(path);
        RECORDS.remove(name);
    }


    /**
     * Queries the {@code generated} level directory
     */
    private static Path getGenPath(final boolean failIfNone) throws IOException {
        final MinecraftServer server = GameInstance.getServer();
        if (server == null)
            throw new IOException("No server is running");

        final Path path = server
            .getWorldPath(LevelResource.GENERATED_DIR)
            .normalize();

        if (!Files.isDirectory(path)) {
            if (failIfNone)
                throw new IOException("Directory not found: "+path);
        } else {
            Files.createDirectories(path);
        }

        return path;
    }
    private static Path getGenPath() throws IOException {
        return getGenPath(false);
    }

    /**
     * Queries the record path from the {@code generated} level directory
     */
    private static Path getRecordPath(ResourceLocation name, boolean failIfNone) throws IOException {
        final Path genPath = getGenPath(failIfNone)
            .resolve(name.getNamespace()).resolve(EMIMain.MODID).resolve(RECORDS_DIR);

        final Path path = FileUtil.createPathToResource(genPath, name.getPath(), ".json");

        // Copied from StructureTemplateManager#createAndValidatePathToStructure
        if (!(path.startsWith(genPath) && FileUtil.isPathNormalized(path) && FileUtil.isPathPortable(path)))
            throw new ResourceLocationException("Invalid resource path: " + path);

        if (!Files.isRegularFile(path)) {
            if (failIfNone)
                throw new ResourceLocationException("Could not find resource "+name);
        }

        return path;
    }

}

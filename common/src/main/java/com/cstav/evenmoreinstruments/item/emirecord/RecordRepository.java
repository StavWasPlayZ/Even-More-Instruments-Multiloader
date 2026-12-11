package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.EMIMain;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.utils.GameInstance;
import net.minecraft.util.FileUtil;
import net.minecraft.IdentifierException;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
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
    // idk if thread safety is important here, idk how minecraft handles data loading. better be safe than sorry.
    private static final ConcurrentHashMap<Identifier, RecordChannel> RECORDS = new ConcurrentHashMap<>();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String RECORDS_DIR = "records";
    private static final String DATA_DIR = EMIMain.MODID+"/"+RECORDS_DIR;
    private static final List<String> DATA_DIR_PATH = List.of(EMIMain.MODID, RECORDS_DIR);

    public static Optional<RecordChannel> getRecord(final Identifier loc) {
        return RECORDS.containsKey(loc)
            ? Optional.of(RECORDS.get(loc))
            : tryGetRecordFromGen(loc);
    }
    public static Set<Identifier> getRecords() {
        return Collections.unmodifiableSet(RECORDS.keySet());
    }

    private static Optional<RecordChannel> tryGetRecordFromGen(final Identifier loc) {
        try {
            final Path file = getRecordPath(loc, true);

            try (final BufferedReader reader = Files.newBufferedReader(file)) {
                loadRecord(loc, JsonParser.parseReader(reader));
            } catch (Exception e) {
                return Optional.empty();
            }

            return Optional.ofNullable(RECORDS.get(loc));
        } catch (Exception e) {
            return Optional.empty();
        }
    }


    private static final Identifier BURNED_RECORDS_ID = EMIMain.loc("burned_record_resources");

    /**
     * Loads the burned records shipped in data packs, under {@code data/<namespace>/evenmoreinstruments/records},
     * as {@code <namespace>:<path(!.json)>}.
     */
    public static void register() {
        ReloadListenerRegistry.register(PackType.SERVER_DATA, new SimpleJsonResourceReloadListener<>(ExtraCodecs.JSON, FileToIdConverter.json(DATA_DIR)) {
            @Override
            protected void apply(@NotNull Map<Identifier, JsonElement> records,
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

    private static void reloadRecords(final Map<Identifier, JsonElement> records) {
        RECORDS.clear();
        records.forEach(RecordRepository::loadRecord);
    }
    /**
     * Reads a record file in {@link RecordChannel#CODEC}'s format, which is the one every EMI version wrote
     */
    private static void loadRecord(final Identifier loc, final JsonElement channelObj) {
        RecordChannel.CODEC.parse(JsonOps.INSTANCE, channelObj)
            .resultOrPartial((error) -> LOGGER.error("Failed to load burned record {}: {}", loc, error))
            .ifPresent((channel) -> {
                RECORDS.put(loc, channel);
                LOGGER.info("Successfully loaded burned record {}", loc);
            });
    }


    /**
     * @return The records saved in-game, under {@code generated/<namespace>/evenmoreinstruments/records},
     * with the same ids data-pack records get
     */
    public static List<Identifier> listGeneratedRecords() {
        final FileToIdConverter converter = FileToIdConverter.json(DATA_DIR);
        final List<Identifier> records = new ArrayList<>();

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

    public static void saveRecord(final Identifier name, final RecordChannel channel) throws IOException {
        final Path path = getRecordPath(name, false);
        Files.createDirectories(path.getParent());

        final JsonElement jsonData = RecordChannel.CODEC.encodeStart(JsonOps.INSTANCE, channel)
            .getOrThrow(IOException::new);

        try (final FileWriter outStream = new FileWriter(path.toFile())) {
            final Gson gson = new GsonBuilder()
                .setPrettyPrinting()
                .create();
            gson.toJson(jsonData, outStream);
        }

        RECORDS.put(name, channel);
    }

    public static void removeRecord(final Identifier name) throws IOException {
        final Path path = getRecordPath(name, true);

        if (!Files.isRegularFile(path))
            throw new IdentifierException("Could not find resource "+name);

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
    private static Path getRecordPath(Identifier name, boolean failIfNone) throws IOException {
        final Path genPath = getGenPath(failIfNone)
            .resolve(name.getNamespace()).resolve(EMIMain.MODID).resolve(RECORDS_DIR);

        // Copied from TemplatePathFactory#createAndValidatePathToStructure
        final List<String> segments = FileUtil.decomposePath(name.getPath() + ".json")
            .getOrThrow((error) -> new IdentifierException("Invalid resource path '" + name + "': " + error));
        if (!segments.stream().allMatch(FileUtil::isPathPartPortable))
            throw new IdentifierException("Resource path '" + name + "' is not portable");

        final Path path = FileUtil.resolvePath(genPath, segments);

        if (!Files.isRegularFile(path)) {
            if (failIfNone)
                throw new IdentifierException("Could not find resource "+name);
        }

        return path;
    }

}

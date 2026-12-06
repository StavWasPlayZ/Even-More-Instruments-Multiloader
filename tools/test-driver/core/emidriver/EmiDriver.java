package emidriver;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.client.KeyMappings;
import com.cstav.evenmoreinstruments.client.ModClientConfigs;
import com.cstav.genshinstrument.event.MidiEvent;
import net.minecraft.client.particle.NoteParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.common.ModConfigSpec;
import javax.sound.midi.ShortMessage;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.Direction;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * EMI's in-game test driver. Reads commands from {@code emidriver.fifo} in the run dir and logs to
 * {@code emidriver.out}. EMI commands are handled here; every other command goes to GI's driver
 * ({@code gidriver.Driver}, compiled into this jar from the GI repo), which shares the output file.
 */
public final class EmiDriver {
    /** Null until Minecraft exists: NeoForge 21.11 constructs mods before it. Set by the waiter thread in start(). */
    private static volatile Minecraft MC = Minecraft.getInstance();

    private static Method giHandle, giLog, giSample;
    private static Field giSampling, giMc;

    /** Set by the NeoForge entrypoint: NeoForge keeps EMI's tags inside "NeoForgeData", Fabric at the top of the NBT */
    static boolean neoforge;
    /** Set by the NeoForge entrypoint: false once a mod failed to load, when worlds can't start */
    static java.util.function.BooleanSupplier modsLoaded = () -> true;

    private EmiDriver() {}

    public static void start() {
        final String fifo = System.getProperty("emidriver.fifo", "emidriver.fifo");
        final String outPath = System.getProperty("emidriver.out", "emidriver.out");
        try {
            if (!new File(fifo).exists() && new ProcessBuilder("mkfifo", fifo).inheritIO().start().waitFor() != 0) {
                throw new IOException("mkfifo " + fifo + " failed");
            }
            final PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(outPath, true), StandardCharsets.UTF_8), true);
            bindGiDriver(out);
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException("emidriver: cannot set up " + fifo + " / " + outPath, e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("emidriver: cannot bind GI's driver (did gidriver.Driver change?)", e);
        }
        log("emidriver started fifo=" + fifo);

        // GI's driver waits for Minecraft in its own start(), which EMI doesn't call: set both drivers' MC here
        final Thread waiter = new Thread(() -> {
            while (MC == null) {
                try { Thread.sleep(200); } catch (InterruptedException ignored) {}
                MC = Minecraft.getInstance();
            }
            try {
                giMc.set(null, MC);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("emidriver: cannot set GI's driver's Minecraft", e);
            }
            startThreads(fifo);
        }, "emidriver-waiter");
        waiter.setDaemon(true);
        waiter.start();
    }

    /** Runs once Minecraft exists */
    private static void startThreads(final String fifo) {
        // Unfocused test windows must not pause the integrated server (the looper ticks on it).
        // In memory only: options.txt keeps these unless something else saves the options.
        MC.execute(() -> {
            MC.options.pauseOnLostFocus = false;
            MC.options.onboardAccessibility = false;
            MC.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE; // no tutorial toasts in screenshots
        });

        final Thread reader = new Thread(() -> {
            while (true) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(fifo), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        // trailing spaces are kept: "suggest /emirecord burn " needs its last one
                        final String l = line.stripLeading().replace("\r", "");
                        if (l.isBlank()) continue;
                        if (l.startsWith("sleep ")) { // sleep on the reader thread, in ms
                            Thread.sleep(Long.parseLong(l.substring(6).trim()));
                            continue;
                        }
                        MC.execute(() -> dispatch(l));
                    }
                } catch (Exception e) {
                    log("reader error " + e);
                    try { Thread.sleep(500); } catch (InterruptedException ignored) {}
                }
            }
        }, "emidriver-reader");
        reader.setDaemon(true);
        reader.start();

        // GI's "sample on" only sets a flag; its sampler thread is started by GI's start(), which we don't call
        final Thread sampler = new Thread(() -> {
            while (true) {
                try { Thread.sleep(3); } catch (InterruptedException ignored) {}
                if (giSampling()) {
                    MC.execute(() -> invokeGi(giSample));
                }
                if (!particleHook) {
                    MC.execute(EmiDriver::hookParticles);
                }
            }
        }, "emidriver-sampler");
        sampler.setDaemon(true);
        sampler.start();
    }

    private static void bindGiDriver(PrintWriter out) throws ReflectiveOperationException {
        final Class<?> gi = Class.forName("gidriver.Driver");
        final Field outField = gi.getDeclaredField("out");
        outField.setAccessible(true);
        outField.set(null, out);
        giHandle = gi.getDeclaredMethod("handle", String.class);
        giLog = gi.getDeclaredMethod("log", String.class);
        giSample = gi.getDeclaredMethod("sample");
        giSampling = gi.getDeclaredField("sampling");
        giMc = gi.getDeclaredField("MC");
        for (var m : List.of(giHandle, giLog, giSample)) m.setAccessible(true);
        giSampling.setAccessible(true);
        giMc.setAccessible(true);
    }

    private static boolean giSampling() {
        try {
            return giSampling.getBoolean(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void invokeGi(Method m, Object... args) {
        try {
            m.invoke(null, args);
        } catch (InvocationTargetException e) {
            throw sneaky(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> RuntimeException sneaky(Throwable t) throws T {
        throw (T) t;
    }

    static void log(String s) {
        invokeGi(giLog, s);
    }

    private static void dispatch(String line) {
        try {
            if (!handle(line)) {
                invokeGi(giHandle, line); // GI logs the "> line" itself
            }
        } catch (Throwable t) {
            log("ERR " + line + " -> " + t);
            t.printStackTrace();
        }
    }

    /** @return false if the command is not EMI's, so GI's driver should take it */
    private static boolean handle(String line) throws Exception {
        final String[] a = line.split(" ");
        final String rest = line.contains(" ") ? line.substring(line.indexOf(' ') + 1) : "";
        switch (a[0]) {
            case "newworld", "hold", "yaw", "lookat", "useon", "break", "sneak", "pulse", "power", "looper", "be", "player",
                 "bstate", "betag", "hand", "inv", "chat", "chatlog", "actionbar", "recbtn", "key", "reckey", "close", "screenopen", "scroll",
                 "creativetab", "particles", "parrots", "emicfg", "midicc", "tooltip", "suggest", "help" -> log("> " + line);
            default -> { return false; }
        }
        switch (a[0]) {
            case "newworld" -> newWorld(rest);
            case "hold" -> { // hold <slot> <item[nbt]> [count]
                final int slot = Integer.parseInt(a[1]);
                runCommand("item replace entity @s hotbar." + slot + " with " + line.split(" ", 3)[2]);
                MC.player.getInventory().setSelectedSlot(slot);
            }
            case "yaw" -> { // yaw <deg> [pitch]
                MC.player.setYRot(Float.parseFloat(a[1]));
                if (a.length > 2) MC.player.setXRot(Float.parseFloat(a[2]));
                log("yaw " + MC.player.getYRot() + " pitch " + MC.player.getXRot() + " facing " + MC.player.getDirection());
            }
            case "lookat" -> { // lookat x y z: face the block's center
                MC.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos(a, 1)));
                log("yaw " + MC.player.getYRot() + " pitch " + MC.player.getXRot() + " facing " + MC.player.getDirection());
            }
            case "useon" -> { // useon x y z [face] [off]: right-click a block face through the client's game mode
                final BlockPos p = pos(a, 1);
                final Direction face = a.length > 4 ? Direction.byName(a[4]) : Direction.UP;
                final InteractionHand hand = a.length > 5 && a[5].equals("off") ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                final Vec3 hit = Vec3.atCenterOf(p).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
                final var result = MC.gameMode.useItemOn(MC.player, hand, new BlockHitResult(hit, face, p, false));
                if (result instanceof InteractionResult.Success success && success.swingSource() == InteractionResult.SwingSource.CLIENT) MC.player.swing(hand);
                log("useon " + p.toShortString() + " " + face + " sneak=" + MC.player.isShiftKeyDown() + " -> " + result
                    + (MC.screen == null ? "" : " (screen " + MC.screen.getClass().getSimpleName() + " was open)"));
            }
            case "break" -> log("break -> " + MC.gameMode.startDestroyBlock(pos(a, 1), Direction.UP));
            case "sneak" -> { // the server learns of it on the next client tick: sleep ~100 ms before acting
                MC.options.keyShift.setDown(a[1].equals("on"));
                log("sneak key " + MC.options.keyShift.isDown());
            }
            case "pulse" -> { // pulse x y z [ms]: a redstone block appears at x y z (must be air), then goes after ms
                final BlockPos p = pos(a, 1);
                final long ms = a.length > 4 ? Long.parseLong(a[4]) : 300;
                setPower(p, true);
                final Thread t = new Thread(() -> {
                    try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
                    MC.execute(() -> setPower(p, false));
                }, "emidriver-pulse");
                t.setDaemon(true);
                t.start();
            }
            case "power" -> setPower(pos(a, 1), a[4].equals("on"));
            case "looper" -> onServer(lvl -> describeLooper(lvl, pos(a, 1)));
            case "be" -> onServer(lvl -> describeBlockEntity(lvl, pos(a, 1)));
            case "player" -> onServerPlayer(sp -> {
                log("player " + sp.getName().getString() + " pos=" + sp.blockPosition().toShortString() + " sneaking=" + sp.isShiftKeyDown()
                    + " slot=" + sp.getInventory().getSelectedSlot() + " gamemode=" + sp.gameMode.getGameModeForPlayer());
                log("  emi=" + savedEntityModTag(sp));
                log("  gi=" + InstrumentEntityData.getModTag(sp) + " open=" + InstrumentEntityData.isOpen(sp));
                log("  main=" + stack(sp.getMainHandItem()));
                log("  off=" + stack(sp.getOffhandItem()));
            });
            case "inv" -> { // the client's inventory
                for (int i = 0; i < MC.player.getInventory().getContainerSize(); i++) {
                    final ItemStack s = MC.player.getInventory().getItem(i);
                    if (!s.isEmpty()) log("  slot" + i + " " + stack(s));
                }
            }
            case "hand" -> log("hand " + (a.length > 1 && a[1].equals("off") ? "off " + stack(MC.player.getOffhandItem()) : "main " + stack(MC.player.getMainHandItem())));
            case "bstate" -> log("bstate " + pos(a, 1).toShortString() + " " + MC.level.getBlockState(pos(a, 1)));
            case "betag" -> {
                final BlockEntity be = MC.level.getBlockEntity(pos(a, 1));
                log("betag " + pos(a, 1).toShortString() + " " + (be == null ? "no block entity" : orAbsent(savedModTag(be.saveWithFullMetadata(MC.level.registryAccess())))));
            }
            case "chatlog" -> { // chat lines added since the last chatlog, oldest first
                final List<GuiMessage> msgs = field(MC.gui.getChat(), "allMessages"); // newest first
                int n = 0;
                while (n < msgs.size() && msgs.get(n) != lastChat) n++;
                for (int i = n - 1; i >= 0; i--) log("  chat " + msgs.get(i).content().getString());
                if (!msgs.isEmpty()) lastChat = msgs.get(0);
                log("chatlog " + n + " new");
            }
            case "chat" -> { // chat [n]: the last n chat lines, newest first (command feedback lands here)
                final int n = a.length > 1 ? Integer.parseInt(a[1]) : 5;
                final List<GuiMessage> msgs = field(MC.gui.getChat(), "allMessages");
                for (int i = 0; i < Math.min(n, msgs.size()); i++) log("  chat" + i + " " + msgs.get(i).content().getString());
            }
            case "actionbar" -> {
                final Component c = field(MC.gui, net.minecraft.client.gui.Gui.class, "overlayMessageString");
                final int time = field(MC.gui, net.minecraft.client.gui.Gui.class, "overlayMessageTime");
                log("actionbar '" + (c == null ? "" : c.getString()) + "' key=" + (c == null ? null : key(c)) + " ticksLeft=" + time);
            }
            case "recbtn" -> { // recbtn [click]: EMI's injected record button in the current instrument screen
                final Screen s = MC.screen;
                AbstractWidget btn = null;
                if (s != null) {
                    for (GuiEventListener c : s.children()) {
                        if (c instanceof AbstractWidget w && String.valueOf(key(w.getMessage())).startsWith("button.evenmoreinstruments.")) {
                            btn = w;
                        }
                    }
                }
                if (btn == null) {
                    log("recbtn none (screen=" + (s == null ? null : s.getClass().getSimpleName()) + ")");
                } else if (a.length > 1 && a[1].equals("click")) {
                    final double x = btn.getX() + btn.getWidth() / 2.0, y = btn.getY() + btn.getHeight() / 2.0;
                    log("recbtn click '" + btn.getMessage().getString() + "' -> " + s.mouseClicked(mouse(x, y), false) + "/" + s.mouseReleased(mouse(x, y)));
                } else {
                    log("recbtn '" + btn.getMessage().getString() + "' key=" + key(btn.getMessage()) + " " + btn.getX() + "," + btn.getY()
                        + " " + btn.getWidth() + "x" + btn.getHeight() + " active=" + btn.active + " visible=" + btn.visible);
                }
            }
            case "key" -> { // key <name> [down|up|tap]
                final String mode = a.length > 2 ? a[2] : "tap";
                if (!mode.equals("up")) realKey(a[1], true);
                if (!mode.equals("down")) realKey(a[1], false);
            }
            case "reckey" -> { // press and release EMI's record key mapping through the real keyboard input path
                final String k = KeyMappings.RECORD.saveString();
                realKey(k, true);
                realKey(k, false);
            }
            case "close" -> {
                if (MC.screen != null) MC.screen.onClose();
                log("screen " + (MC.screen == null ? null : MC.screen.getClass().getSimpleName()));
            }
            case "screenopen" -> {
                final Screen parent = MC.screen;
                switch (a[1]) {
                    case "controls" -> MC.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(parent, MC.options));
                    case "inventory" -> MC.setScreen(MC.gameMode.getPlayerMode().isCreative()
                        ? new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(MC.player, MC.player.connection.enabledFeatures(), MC.options.operatorItemsTab().get())
                        : new net.minecraft.client.gui.screens.inventory.InventoryScreen(MC.player));
                    case "modlist" -> MC.setScreen(modListScreen(parent));
                    default -> throw new IllegalArgumentException("screenopen modlist|controls|inventory");
                }
                log("screen " + MC.screen.getClass().getName());
            }
            case "scroll" -> { // scroll x y amount: mouse wheel over a point of the current screen (positive scrolls up)
                final double x = Double.parseDouble(a[1]), y = Double.parseDouble(a[2]), d = Double.parseDouble(a[3]);
                log("scroll " + x + "," + y + " " + d + " -> " + MC.screen.mouseScrolled(x, y, 0, d));
            }
            case "creativetab" -> creativeTab(a[1]);
            case "particles" -> { // particles x y z r: note particles seen within r of the point since the last call
                final Vec3 c = new Vec3(Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]));
                final double r = Double.parseDouble(a[4]);
                int n = 0;
                synchronized (NOTE_PARTICLES) {
                    for (var e : NOTE_PARTICLES) {
                        if (e.pos.closerThan(c, r)) {
                            if (n < 20) log("  note particle " + fmt(e.pos) + " gt" + e.tick);
                            n++;
                        }
                    }
                    NOTE_PARTICLES.clear();
                }
                log("particles " + n + " note particles within " + r + " of " + fmt(c));
            }
            case "parrots" -> {
                final double r = Double.parseDouble(a[1]);
                for (Parrot p : MC.level.getEntitiesOfClass(Parrot.class, MC.player.getBoundingBox().inflate(r))) {
                    final BlockPos jb = field(p, Parrot.class, "jukebox");
                    log("  parrot " + p.getId() + " " + fmt(p.position()) + " party=" + p.isPartyParrot() + " jukebox=" + (jb == null ? null : jb.toShortString()));
                }
            }
            case "emicfg" -> { // emicfg get|set <FIELD> [value] | save, on EMI's ModClientConfigs; set is in memory only, like GI's cfg
                if (a[1].equals("save")) {
                    ModClientConfigs.CONFIGS.save();
                    log("emicfg saved");
                    break;
                }
                @SuppressWarnings("unchecked")
                final ModConfigSpec.ConfigValue<Object> cv = (ModConfigSpec.ConfigValue<Object>) ModClientConfigs.class.getField(a[2]).get(null);
                if (a[1].equals("set")) {
                    final Object cur = cv.get();
                    cv.set(cur instanceof Enum<?> e ? enumValue(e, a[3]) : cur instanceof Boolean ? Boolean.parseBoolean(a[3]) : a[3]);
                    log("emicfg " + a[2] + " " + cur + " -> " + cv.get());
                } else {
                    log("emicfg " + a[2] + " = " + cv.get());
                }
            }
            case "midicc" -> { // midicc <cc> <value> [ch], through GI's MIDI event like GI's midi
                final int ch = a.length > 3 ? Integer.parseInt(a[3]) : 0;
                MidiEvent.EVENT.invoker().onMidi(new MidiEvent.MidiEventArgs(
                    new ShortMessage(ShortMessage.CONTROL_CHANGE, ch, Integer.parseInt(a[1]), Integer.parseInt(a[2])), -1));
                log("midicc " + a[1] + "=" + a[2] + " ch" + ch);
            }
            case "tooltip" -> { // tooltip <inventory slot>
                final ItemStack s = MC.player.getInventory().getItem(Integer.parseInt(a[1]));
                log("tooltip slot" + a[1] + " " + stack(s));
                for (Component c : s.getTooltipLines(Item.TooltipContext.of(MC.level), MC.player, TooltipFlag.Default.NORMAL)) log("  | " + c.getString());
            }
            case "suggest" -> { // suggest <command line>: what the client offers, server-side suggestions included
                // The client keeps one pending server request, so each suggest waits for the one before it
                final String cmd = rest.startsWith("/") ? rest.substring(1) : rest;
                final CompletableFuture<Void> prev = suggestChain, done = new CompletableFuture<>();
                suggestChain = done;
                prev.whenComplete((v, t) -> MC.execute(() -> {
                    final var conn = MC.player.connection;
                    final var parse = conn.getCommands().parse(cmd, conn.getSuggestionsProvider());
                    conn.getCommands().getCompletionSuggestions(parse).orTimeout(5, TimeUnit.SECONDS).whenComplete((sg, ex) -> MC.execute(() -> {
                        if (ex != null) {
                            log("suggest '" + rest + "' failed: " + ex);
                        } else {
                            log("suggest '" + rest + "' -> " + sg.getList().size());
                            sg.getList().forEach(x -> log("  " + x.getText()));
                        }
                        done.complete(null);
                    }));
                }));
            }
            case "help" -> log("EMI commands: newworld hold yaw lookat useon break sneak pulse power looper be player bstate betag hand inv"
                + " chat chatlog actionbar recbtn key reckey close screenopen scroll creativetab particles parrots emicfg midicc tooltip suggest;"
                + " everything else goes to GI's driver");
            default -> throw new IllegalStateException("unreachable: " + a[0]);
        }
        return true;
    }

    private static GuiMessage lastChat;
    private static CompletableFuture<Void> suggestChain = CompletableFuture.completedFuture(null);

    private record SeenParticle(Vec3 pos, int tick) {}
    private static final List<SeenParticle> NOTE_PARTICLES = new java.util.ArrayList<>();
    private static volatile boolean particleHook;

    /**
     * Swaps the particle engine's queue of new particles for one that notes each note particle as it is added.
     * Particles can't be counted by scanning the engine between frames: an unfocused or hidden window may draw
     * about one frame a second, and each frame runs up to 10 client ticks after the queued tasks, so a note
     * particle (6 ticks) is added and gone within one frame.
     */
    private static void hookParticles() {
        if (particleHook || MC.particleEngine == null) return;
        particleHook = true; // tried once: a failure is reported once, not every few ms
        try {
            final Field f = ParticleEngine.class.getDeclaredField("particlesToAdd");
            f.setAccessible(true);
            @SuppressWarnings("unchecked") final Queue<Particle> old = (Queue<Particle>) f.get(MC.particleEngine);
            final ArrayDeque<Particle> q = new ArrayDeque<>() {
                @Override
                public boolean add(Particle p) {
                    if (p instanceof NoteParticle) {
                        synchronized (NOTE_PARTICLES) {
                            NOTE_PARTICLES.add(new SeenParticle(p.getBoundingBox().getCenter(), MC.gui.getGuiTicks()));
                        }
                    }
                    return super.add(p);
                }
            };
            q.addAll(old);
            f.set(MC.particleEngine, q);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("emidriver: cannot hook ParticleEngine.particlesToAdd", e);
        }
    }

    private static Screen modListScreen(Screen parent) throws ReflectiveOperationException {
        for (String cls : List.of("com.terraformersmc.modmenu.gui.ModsScreen", "net.neoforged.neoforge.client.gui.ModListScreen")) {
            try {
                return (Screen) Class.forName(cls).getConstructor(Screen.class).newInstance(parent);
            } catch (ClassNotFoundException ignored) {}
        }
        throw new IllegalStateException("no mod list screen: neither ModMenu nor NeoForge's ModListScreen is present");
    }

    @SuppressWarnings("unchecked")
    private static void creativeTab(String id) throws ReflectiveOperationException {
        final var feats = MC.player.connection.enabledFeatures();
        CreativeModeTabs.tryRebuildTabContents(feats, MC.options.operatorItemsTab().get() && MC.player.canUseGameMasterBlocks(), MC.level.registryAccess());
        if (id.equals("list")) {
            // Display order: NeoForge sorts the tabs itself; on Fabric it is registry order, paged by Fabric API
            List<CreativeModeTab> tabs = CreativeModeTabs.allTabs();
            try {
                tabs = (List<CreativeModeTab>) Class.forName("net.neoforged.neoforge.common.CreativeModeTabRegistry").getMethod("getSortedCreativeModeTabs").invoke(null);
            } catch (ClassNotFoundException ignored) {}
            int i = 0;
            for (CreativeModeTab t : tabs) {
                Object page = "-";
                try {
                    page = t.getClass().getMethod("fabric_getPage").invoke(t); // Fabric API's FabricCreativeModeTabImpl (0.141+)
                } catch (NoSuchMethodException ignored) {}
                log("  tab" + i++ + " " + BuiltInRegistries.CREATIVE_MODE_TAB.getKey(t) + " '" + t.getDisplayName().getString() + "' page=" + page
                    + " row=" + t.row() + " column=" + t.column() + " type=" + t.getType() + " icon=" + t.getIconItem().getItem());
            }
            return;
        }
        final CreativeModeTab t = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse(id.contains(":") ? id : "minecraft:" + id));
        if (t == null) throw new IllegalArgumentException("no creative tab " + id);
        log("tab " + id + " '" + t.getDisplayName().getString() + "' items=" + t.getDisplayItems().size());
        int i = 0;
        for (ItemStack s : t.getDisplayItems()) {
            log("  " + i++ + " " + BuiltInRegistries.ITEM.getKey(s.getItem()) + " '" + s.getHoverName().getString() + "'" + (s.getComponentsPatch().isEmpty() ? "" : " " + s.getComponentsPatch()));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumValue(Enum<?> e, String v) {
        return Enum.valueOf((Class) e.getDeclaringClass(), v);
    }

    private static String fmt(Vec3 v) {
        return String.format("(%.2f, %.2f, %.2f)", v.x, v.y, v.z);
    }

    // World

    private static void newWorld(String name) {
        // A mod that failed to load leaves (Neo)Forge's datapack registries unregistered: a world would crash its
        // server with a missing registry and leave the client hanging on the loading screen
        if (!modsLoaded.getAsBoolean()) {
            throw new IllegalStateException("mod loading failed (see \"Failed to complete lifecycle event\" in the client log"
                + " and the error screen): no world can start; restart the client");
        }
        if (MC.getLevelSource().levelExists(name)) {
            log("loading existing world " + name);
            MC.createWorldOpenFlows().openWorld(name, () -> log("ERR world " + name + " failed to open"));
            return;
        }
        log("creating flat creative world " + name);
        final LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
            new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
        MC.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(0, false, false),
            ra -> ra.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
            MC.screen);
    }

    private static IntegratedServer server() {
        final IntegratedServer srv = MC.getSingleplayerServer();
        if (srv == null) throw new IllegalStateException("no integrated server: this command needs a single-player world");
        return srv;
    }

    private static void onServerPlayer(Consumer<ServerPlayer> action) {
        final UUID id = MC.player.getUUID();
        server().execute(() -> {
            try {
                action.accept(server().getPlayerList().getPlayer(id));
            } catch (Throwable t) {
                log("ERR (server) " + t);
            }
        });
    }

    private static void onServer(Consumer<ServerLevel> action) {
        onServerPlayer(sp -> action.accept(sp.level()));
    }

    private static void runCommand(String cmd) {
        onServerPlayer(sp -> server().getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(LevelBasedPermissionSet.OWNER), cmd));
    }

    private static void setPower(BlockPos p, boolean on) {
        onServer(lvl -> {
            final BlockState cur = lvl.getBlockState(p);
            if (on && !cur.isAir()) throw new IllegalStateException("power: " + p.toShortString() + " holds " + cur + ", not air");
            if (!on && !cur.is(Blocks.REDSTONE_BLOCK)) throw new IllegalStateException("power: no redstone block at " + p.toShortString());
            lvl.setBlockAndUpdate(p, on ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
            log("power " + p.toShortString() + " " + (on ? "on" : "off"));
        });
    }

    // State

    private static void describeLooper(ServerLevel lvl, BlockPos p) {
        if (!(lvl.getBlockEntity(p) instanceof LooperBlockEntity lbe)) {
            log("looper none at " + p.toShortString() + " (" + lvl.getBlockState(p) + ")");
            return;
        }
        final BlockState st = lvl.getBlockState(p);
        final StringBuilder props = new StringBuilder();
        st.getValues().forEach((k, v) -> props.append(k.getName()).append('=').append(v).append(' '));
        log("looper " + p.toShortString() + " " + props.toString().trim() + " signal=" + st.getAnalogOutputSignal(lvl, p, Direction.NORTH));
        log("  recordIn=" + lbe.isRecordIn() + " record=" + (lbe.isRecordIn() ? lbe.getItem(0).getItem() : "-") + " footage=" + lbe.hasFootage()
            + " writable=" + lbe.isWritable() + " recording=" + lbe.isRecording() + " locked=" + lbe.isLocked()
            + " ticks=" + lbe.getTicks() + " repeatTick=" + lbe.getChannel().map(c -> c.repeatTick().orElse(-1)).orElse(null));
        lbe.getChannel().ifPresent(c -> log("  channel instrument=" + c.instrumentId() + " notes=" + c.noteCount()));
    }

    private static void describeBlockEntity(ServerLevel lvl, BlockPos p) {
        log("block " + p.toShortString() + " " + lvl.getBlockState(p));
        final BlockEntity be = lvl.getBlockEntity(p);
        if (be == null) {
            log("  no block entity");
            return;
        }
        final CompoundTag nbt = be.saveWithFullMetadata(lvl.registryAccess());
        log("  nbt=" + nbt);
        log("  emi=" + orAbsent(savedModTag(nbt)));
        log("  persistent=" + orAbsent(savedPersistentData(nbt)));
    }

    // EMI's tags are read from the saved NBT: on NeoForge, getPersistentData() and both of IModDataHelper's
    // block-entity getters create an empty compound, which then shows up in the world ("NeoForgeData":{}).

    /** @return The block entity's persistent data as saved, or null if it has none */
    private static CompoundTag savedPersistentData(CompoundTag nbt) {
        final String key = neoforge ? "NeoForgeData" : EMIMain.MODID; // on Fabric the persistent data is the EMI tag
        return nbt.getCompound(key).orElse(null);
    }

    /** @return The block entity's EMI tag as saved, or null if it has none */
    private static CompoundTag savedModTag(CompoundTag nbt) {
        final CompoundTag pd = savedPersistentData(nbt);
        if (!neoforge || pd == null) return pd;
        return pd.getCompound(EMIMain.MODID).orElse(null);
    }

    /** @return The entity's EMI tag as saved, or "absent" */
    private static String savedEntityModTag(ServerPlayer sp) {
        final TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, sp.registryAccess());
        sp.saveWithoutId(output);
        final CompoundTag nbt = output.buildResult();
        if (!neoforge) { // Fabric: EntityNBTInjector's root key
            return orAbsent(nbt.getCompound(EMIMain.MODID + ":instrument_caps").orElse(null));
        }
        return orAbsent(nbt.getCompoundOrEmpty("NeoForgeData").getCompound(EMIMain.MODID).orElse(null));
    }

    private static String orAbsent(CompoundTag tag) {
        return tag == null ? "absent" : tag.toString();
    }

    private static String stack(ItemStack s) {
        return s.isEmpty() ? "empty" : s.getCount() + "x " + s.getItem() + (s.getComponentsPatch().isEmpty() ? "" : " " + s.getComponentsPatch());
    }

    // Helpers

    private static BlockPos pos(String[] a, int from) {
        return new BlockPos(Integer.parseInt(a[from]), Integer.parseInt(a[from + 1]), Integer.parseInt(a[from + 2]));
    }

    private static String key(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : null;
    }

    /** Real key input: through KeyboardHandler, so key mappings and Architectury's screen input events fire. */
    private static void realKey(String name, boolean down) {
        final int k = name.matches("\\d+") ? Integer.parseInt(name)
            : InputConstants.getKey(name.startsWith("key.") ? name : "key.keyboard." + name).getValue();
        try { // private since 1.21.9
            final Method keyPress = KeyboardHandler.class.getDeclaredMethod("keyPress", long.class, int.class, KeyEvent.class);
            keyPress.setAccessible(true);
            keyPress.invoke(MC.keyboardHandler, MC.getWindow().handle(), down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE,
                new KeyEvent(k, GLFW.glfwGetKeyScancode(k), 0));
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        log("realKey " + name + "=" + k + (down ? " down" : " up") + " screen=" + (MC.screen == null ? null : MC.screen.getClass().getSimpleName()));
    }

    /** Left button (GLFW numbers mouse buttons from 0) */
    private static MouseButtonEvent mouse(double x, double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
    }

    private static <T> T field(Object o, String name) throws ReflectiveOperationException {
        return field(o, o.getClass(), name);
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object o, Class<?> owner, String name) throws ReflectiveOperationException {
        final Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return (T) f.get(o);
    }
}

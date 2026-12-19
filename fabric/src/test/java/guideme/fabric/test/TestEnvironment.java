package guideme.fabric.test;

import guideme.internal.GuideOnStartup;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;

/**
 * The Fabric counterpart of the environment NeoForge's unit tests run in: Minecraft is bootstrapped (with the built-in
 * registries frozen) and the vanilla data has been loaded, which binds the item components (NeoForge's
 * EphemeralTestServerProvider starts a server for that). The tests run inside Fabric Loader, so the classes are
 * transformed as in the game.
 */
public final class TestEnvironment {
    private static boolean initialized;

    private TestEnvironment() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Fabric API moves the freezing of the built-in registries from the bootstrap to the start of the client or
        // server (after the mods registered their entries), which a unit test does not have
        BuiltInRegistries.bootStrap();
        GuideOnStartup.runDatapackReload();
    }
}

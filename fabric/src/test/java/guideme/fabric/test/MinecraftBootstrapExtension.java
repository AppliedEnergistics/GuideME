package guideme.fabric.test;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Bootstraps Minecraft's registries for a unit test. The Fabric counterpart of NeoForge's
 * {@code EphemeralTestServerProvider} for the tests that only need the game to be bootstrapped, not a running server.
 * The tests run inside Fabric Loader (fabric-loader-junit), so the mods' classes are transformed as in the game.
 */
public class MinecraftBootstrapExtension implements BeforeAllCallback {
    @Override
    public void beforeAll(ExtensionContext context) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
}

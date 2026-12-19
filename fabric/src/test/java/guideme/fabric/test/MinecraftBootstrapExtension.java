package guideme.fabric.test;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Sets up the environment NeoForge's unit tests run in ({@link TestEnvironment}) before the tests of a class.
 * Registered for every test (META-INF/services, junit-platform.properties) and by the tests that used NeoForge's
 * EphemeralTestServerProvider upstream. JUnit may load this extension outside of Fabric Loader's class loader, so the
 * environment is set up through the class loader of the test class.
 */
public class MinecraftBootstrapExtension implements BeforeAllCallback {
    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        var loader = context.getRequiredTestClass().getClassLoader();
        loader.loadClass(TestEnvironment.class.getName()).getMethod("initialize").invoke(null);
    }
}

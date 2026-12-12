package guideme.internal.scene;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.ItemActivation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.telemetry.TelemetryEventSender;
import net.minecraft.client.telemetry.WorldSessionTelemetryManager;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.ServerLinks;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jetbrains.annotations.Nullable;

public class FakeRenderEnvironment implements AutoCloseable {
    private final LocalPlayer fakePlayer;
    private final @Nullable LocalPlayer originalPlayer;

    private FakeRenderEnvironment(LocalPlayer fakePlayer, @Nullable LocalPlayer originalPlayer) {
        this.fakePlayer = fakePlayer;
        this.originalPlayer = originalPlayer;
    }

    public static FakeRenderEnvironment create(LocalPlayer fakePlayer) {
        Minecraft minecraft = Minecraft.getInstance();

        var camera = new Camera();
        minecraft.getEntityRenderDispatcher().prepare(camera, null);

        var originalPlayer = minecraft.player;
        minecraft.player = fakePlayer;

        return new FakeRenderEnvironment(fakePlayer, originalPlayer);
    }

    public static LocalPlayer createFakePlayer(RegistryAccess registries) {
        var minecraft = Minecraft.getInstance();

        // use the real packet listener (with attached registry access) if available
        // to avoid various mixins into CPL's constructor (i.e. forgified fabric-network-api) from firing again.
        ClientPacketListener packetListener;
        if (minecraft.getConnection() != null && minecraft.getConnection().registryAccess() == registries) {
            packetListener = minecraft.getConnection();
        } else {
            var connection = new Connection(PacketFlow.CLIENTBOUND);
            packetListener = new ClientPacketListener(minecraft, connection, new CommonListenerCookie(
                    new LevelLoadTracker(),
                    new GameProfile(UUID.randomUUID(), "Site Exporter"),
                    new WorldSessionTelemetryManager(TelemetryEventSender.DISABLED, false, null, null,
                            UUID.randomUUID()),
                    registries.freeze(),
                    FeatureFlags.VANILLA_SET,
                    null,
                    // NeoForge resolves the storage location of client session attachments in the constructor of
                    // the packet listener, which fails without either server data or a singleplayer world.
                    // This also keeps us away from the attachments of a world or server that is actually running.
                    new ServerData("GuideME", "guideme.invalid", ServerData.Type.OTHER),
                    null,
                    Map.of(),
                    null,
                    Map.of(),
                    new ServerLinks(List.of()),
                    Map.of(),
                    false,
                    SuggestionBox.EMPTY,
                    ConnectionType.NEOFORGE));
        }
        var levelData = new ClientLevel.ClientLevelData(
                Difficulty.NORMAL,
                false,
                false);
        var overworldType = registries
                .lookupOrThrow(Registries.DIMENSION_TYPE)
                .get(Level.OVERWORLD.identifier())
                .orElseThrow();
        return new LocalPlayer(
                minecraft,
                new ClientLevel(packetListener, levelData, Level.OVERWORLD, overworldType, 100, 100, null, 0),
                packetListener,
                new StatsCounter(),
                new ClientRecipeBook(),
                Input.EMPTY,
                false,
                minecraft.computeChatAbilities(),
                new ItemActivation());
    }

    @Override
    public void close() {
        var minecraft = Minecraft.getInstance();
        // Only restore the original player if nobody replaced the fake player in the meantime
        if (minecraft.player == fakePlayer) {
            minecraft.player = originalPlayer;
        }
    }
}

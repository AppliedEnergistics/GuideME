package guideme.internal.hotkey;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mojang.blaze3d.platform.InputConstants;
import guideme.PageAnchor;
import guideme.indices.ItemIndex;
import guideme.internal.GuideMEClient;
import guideme.internal.GuideRegistry;
import guideme.internal.MutableGuide;
import guideme.internal.screen.GuideScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;

/**
 * Tooltips are handled while a frame is being extracted. Changing the page or screen at that point releases textures
 * that the frame still references, which crashes the game when it is drawn. These tests ensure that holding the hotkey
 * only ever navigates from the client tick.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class OpenGuideHotkeyTest {
    private static final int TICKS_TO_OPEN = 10;
    private static final PageAnchor TARGET = PageAnchor.page(Identifier.parse("testmod:target"));

    private final Gui gui = mock(Gui.class);
    private final MutableGuide guide = mockGuide();

    private MockedStatic<Minecraft> minecraft;
    private MockedStatic<InputConstants> input;
    private MockedStatic<GuideRegistry> registry;
    private MockedStatic<GuideMEClient> guideClient;

    OpenGuideHotkeyTest(MinecraftServer server) {
    }

    @BeforeAll
    static void registerListeners() {
        OpenGuideHotkey.init();
        OpenGuideHotkey.getHotkey().setKey(InputConstants.Type.MOUSE.getOrCreate(4));
    }

    @BeforeEach
    void setUp() throws Exception {
        var font = mock(Font.class);
        when(font.width(anyString())).thenReturn(1);
        when(font.width(any(FormattedText.class))).thenReturn(10);

        var client = mock(Minecraft.class);
        setField(client, "gui", gui);
        setField(client, "font", font);
        when(client.getDeltaTracker()).thenReturn(mock(DeltaTracker.class));

        minecraft = mockStatic(Minecraft.class);
        minecraft.when(Minecraft::getInstance).thenReturn(client);
        input = mockStatic(InputConstants.class);
        registry = mockStatic(GuideRegistry.class);
        registry.when(GuideRegistry::getAll).thenReturn(List.of(guide));
        guideClient = mockStatic(GuideMEClient.class);

        // The hotkey state is static. Reset it by hovering an item that is not in the guide.
        tick();
        extractTooltip(Items.DIRT);
        tick();
        input.when(() -> InputConstants.isKeyDown(anyInt())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        guideClient.close();
        registry.close();
        input.close();
        minecraft.close();
    }

    @Test
    void navigatesOpenGuideOnNextTickInsteadOfWhileExtractingTooltip() {
        var screen = openGuideScreen(guide);

        holdUntilTriggered();
        verify(screen, never()).navigateTo(any(PageAnchor.class));

        tick();
        verify(screen).navigateTo(TARGET);
        guideClient.verify(() -> GuideMEClient.openGuideAtAnchor(any(), any()), never());

        // The request is only handled once
        tick();
        verify(screen).navigateTo(TARGET);
    }

    @Test
    void opensGuideOnNextTickWhenAnotherScreenIsOpen() {
        when(gui.screen()).thenReturn(mock(Screen.class));

        assertOpensGuideOnNextTick();
    }

    @Test
    void opensGuideOnNextTickWhenADifferentGuideIsOpen() {
        var screen = openGuideScreen(mockGuide());

        assertOpensGuideOnNextTick();
        verify(screen, never()).navigateTo(any(PageAnchor.class));
    }

    @Test
    void doesNotOpenGuideWhenKeyIsReleasedEarly() {
        var screen = openGuideScreen(guide);

        for (int i = 0; i < TICKS_TO_OPEN - 1; i++) {
            tick();
            extractTooltip(Items.STICK);
        }
        input.when(() -> InputConstants.isKeyDown(anyInt())).thenReturn(false);
        tick();
        extractTooltip(Items.STICK);
        tick();

        verify(screen, never()).navigateTo(any(PageAnchor.class));
    }

    private void assertOpensGuideOnNextTick() {
        holdUntilTriggered();
        guideClient.verify(() -> GuideMEClient.openGuideAtAnchor(any(), any()), never());

        tick();
        guideClient.verify(() -> GuideMEClient.openGuideAtAnchor(guide, TARGET));
    }

    /**
     * Ends right after the tooltip in which the key has been held for long enough, before the next tick.
     */
    private static void holdUntilTriggered() {
        for (int i = 0; i < TICKS_TO_OPEN; i++) {
            tick();
            extractTooltip(Items.STICK);
        }
    }

    private static void tick() {
        NeoForge.EVENT_BUS.post(new ClientTickEvent.Post());
    }

    private static void extractTooltip(Item item) {
        NeoForge.EVENT_BUS.post(new ItemTooltipEvent(new ItemStack(item), null, new ArrayList<>(), TooltipFlag.NORMAL,
                Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT));
    }

    private GuideScreen openGuideScreen(MutableGuide openGuide) {
        var screen = mock(GuideScreen.class);
        when(screen.getGuide()).thenReturn(openGuide);
        when(screen.getCurrentPageId()).thenReturn(Identifier.parse("testmod:current"));
        when(gui.screen()).thenReturn(screen);
        return screen;
    }

    private static MutableGuide mockGuide() {
        var index = mock(ItemIndex.class);
        when(index.get(Identifier.parse("minecraft:stick"))).thenReturn(TARGET);
        var guide = mock(MutableGuide.class);
        when(guide.isAvailableToOpenHotkey()).thenReturn(true);
        when(guide.getIndex(ItemIndex.class)).thenReturn(index);
        return guide;
    }

    private static void setField(Minecraft client, String name, Object value) throws Exception {
        var field = Minecraft.class.getField(name);
        field.setAccessible(true);
        field.set(client, value);
    }
}

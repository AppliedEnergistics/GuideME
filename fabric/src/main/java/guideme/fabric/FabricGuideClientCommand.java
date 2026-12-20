package guideme.fabric;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import com.mojang.brigadier.CommandDispatcher;
import guideme.Guides;
import guideme.PageAnchor;
import guideme.internal.GuideMEClient;
import guideme.internal.GuideRegistry;
import guideme.internal.GuidebookText;
import guideme.internal.command.GuideIdArgument;
import guideme.internal.command.PageAnchorArgument;
import guideme.internal.siteexport.ExportFeedbackSink;
import guideme.internal.siteexport.SiteExporter;
import java.io.IOException;
import java.nio.file.Files;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The client command /guidemec on Fabric. Same tree as {@code guideme.internal.command.GuideClientCommand}, which is
 * written against the command source of NeoForge's client commands (CommandSourceStack), while Fabric's client commands
 * use {@link FabricClientCommandSource}.
 */
public final class FabricGuideClientCommand {
    private FabricGuideClientCommand() {
    }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        var rootCommand = literal("guidemec");

        rootCommand.then(
                argument("guide", GuideIdArgument.argument())
                        .then(literal("export")
                                .executes(context -> {
                                    var guideId = GuideIdArgument.getGuide(context, "guide");
                                    var outputFolder = Minecraft.getInstance().gameDirectory.toPath()
                                            .resolve("guideme_exports").resolve(guideId.toDebugFileName());
                                    try {
                                        Files.createDirectories(outputFolder);
                                    } catch (IOException e) {
                                        context.getSource().sendError(Component
                                                .literal("Failed to create output folder for export: " + outputFolder));
                                        return 1;
                                    }

                                    var guide = GuideRegistry.getById(guideId);
                                    if (guide == null) {
                                        context.getSource()
                                                .sendError(Component.literal("Couldn't find guide " + guideId));
                                        return 1;
                                    }

                                    new SiteExporter(Minecraft.getInstance(), outputFolder, guide)
                                            .export(new ExportFeedbackSink() {
                                                @Override
                                                public void sendFeedback(Component message) {
                                                    context.getSource().sendFeedback(message);
                                                }

                                                @Override
                                                public void sendError(Component message) {
                                                    context.getSource().sendError(message);
                                                }
                                            });
                                    return 0;
                                }))
                        .then(literal("open")
                                .executes(context -> {
                                    var guideId = GuideIdArgument.getGuide(context, "guide");
                                    var guide = Guides.getById(guideId);
                                    if (guide == null) {
                                        context.getSource()
                                                .sendError(GuidebookText.ItemInvalidGuideId.text(guideId.toString()));
                                        return 1;
                                    }

                                    GuideMEClient.openGuideAtPreviousPage(guide, guide.getStartPage());
                                    return 0;
                                })
                                .then(
                                        argument("page", PageAnchorArgument.argument())
                                                .executes(context -> {
                                                    var guideId = GuideIdArgument.getGuide(context, "guide");
                                                    var guide = Guides.getById(guideId);
                                                    var anchor = context.getArgument("page", PageAnchor.class);
                                                    GuideMEClient.openGuideAtAnchor(guide, anchor);
                                                    return 0;
                                                }))

                        ));

        dispatcher.register(rootCommand);
    }
}

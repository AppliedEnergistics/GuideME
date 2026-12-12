package guideme.internal.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import guideme.PageAnchor;
import guideme.internal.GuideMEProxy;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * An argument for commands that identifies a registered GuideME guide.
 */
public class PageAnchorArgument implements SerializableArgument.ContextFree<PageAnchor> {
    public static final PageAnchorArgument INSTANCE = new PageAnchorArgument();
    public static final SerializableArgument.Type<PageAnchorArgument> TYPE = SerializableArgument
            .singletonType(INSTANCE);
    private static final List<String> EXAMPLES = List.of("index.md", "index.md#anchor");
    private static final SimpleCommandExceptionType ERROR_INVALID = new SimpleCommandExceptionType(
            Component.translatable("argument.resource_or_id.invalid"));

    public static ArgumentType<PageAnchor> argument() {
        return INSTANCE.toBrigadier();
    }

    @Override
    public SerializableArgument.Type<PageAnchorArgument> type() {
        return TYPE;
    }

    @Override
    public PageAnchor parse(StringReader reader) throws CommandSyntaxException {
        var i = reader.getCursor();
        var pageId = Identifier.read(reader);
        if (hasConsumedWholeArg(reader)) {
            return PageAnchor.page(pageId);
        } else if (reader.peek() == '#') {
            reader.read();
            var fragment = reader.readString();
            if (!hasConsumedWholeArg(reader)) {
                reader.setCursor(i);
                throw ERROR_INVALID.createWithContext(reader);
            }

            return new PageAnchor(pageId, fragment);
        } else {
            reader.setCursor(i);
            throw ERROR_INVALID.createWithContext(reader);
        }
    }

    private static boolean hasConsumedWholeArg(StringReader reader) {
        return !reader.canRead() || reader.peek() == ' ';
    }

    public static PageAnchor getPageAnchor(CommandContext<CommandSourceStack> context, String name) {
        return context.getArgument(name, PageAnchor.class);
    }

    @Override
    public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context,
            SuggestionsBuilder builder) {
        var guideId = GuideIdArgument.getGuide(context, "guide");
        return SuggestionContext.suggestResource(GuideMEProxy.instance().getAvailablePages(guideId), builder);
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}

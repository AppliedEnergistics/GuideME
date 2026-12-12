package guideme.internal.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import guideme.internal.GuideMEProxy;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.resources.Identifier;

/**
 * An argument for commands that identifies a registered GuideME guide.
 */
public class GuideIdArgument implements SerializableArgument.ContextFree<Identifier> {
    public static final GuideIdArgument INSTANCE = new GuideIdArgument();
    public static final SerializableArgument.Type<GuideIdArgument> TYPE = SerializableArgument.singletonType(INSTANCE);
    private static final List<String> EXAMPLES = List.of("ae2:guide");

    public static ArgumentType<Identifier> argument() {
        return INSTANCE.toBrigadier();
    }

    @Override
    public SerializableArgument.Type<GuideIdArgument> type() {
        return TYPE;
    }

    @Override
    public Identifier parse(StringReader reader) throws CommandSyntaxException {
        return Identifier.read(reader);
    }

    public static Identifier getGuide(CommandContext<?> context, String name) {
        return context.getArgument(name, Identifier.class);
    }

    @Override
    public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context,
            SuggestionsBuilder builder) {
        return SuggestionContext.suggestResource(GuideMEProxy.instance().getAvailableGuides(), builder);
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}

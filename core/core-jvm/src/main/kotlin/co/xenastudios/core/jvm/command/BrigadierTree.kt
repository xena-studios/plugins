package co.xenastudios.core.jvm.command

import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandFeedback
import co.xenastudios.core.common.command.CommandNode
import co.xenastudios.core.common.command.CommandResult
import co.xenastudios.core.common.command.CommandSource
import com.mojang.brigadier.Command
import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.SuggestionProvider
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import com.mojang.brigadier.tree.LiteralCommandNode
import java.util.concurrent.CompletableFuture
import java.util.function.BiPredicate
import java.util.function.Function
import java.util.function.Predicate
import java.util.function.Supplier

/**
 * Builds Brigadier nodes from a plugin's command tree, so clients get the whole tree: its
 * literals, argument names to fill in and our suggestions, and see only the commands they may
 * use. Running one hands the line back to [CommandDispatcher], so parsing, hooks and errors are
 * the core's, the same as on every platform ([co.xenastudios.core.common.command.CommandRegistrar]).
 *
 * Every argument is a string to Brigadier, read by our own parser when it runs: a word, and the
 * last argument of a command the rest of the line, so extra words reach our dispatcher and get
 * our usage line. Vanilla clients know Brigadier's string types, so nothing needs installing,
 * where an argument type of our own would need a client mod. Every node runs, so a command
 * typed short gets our usage line too, not "Unknown or incomplete command".
 *
 * Its callbacks are Java's functional interfaces, so one object of a platform's may be several
 * of them (Paper's is, to load one class). Generic over the server's command source [S], so
 * it's tested on the JVM with plain Brigadier: platform-fabric gives it Minecraft's,
 * platform-velocity Velocity's. Brigadier is the server's
 * (Minecraft's, or Velocity's fork of it, which keeps Mojang's API), never shipped.
 */
public class BrigadierTree<S> private constructor(
    private val wrap: Function<S, CommandSource>,
    private val dispatcher: Supplier<CommandDispatcher>,
    private val feedback: Supplier<CommandFeedback>,
    private val runOn: ((() -> Unit) -> Unit)?,
    private val word: ArgumentType<String>,
    private val permits: BiPredicate<S, String>?,
    // For a node: the words between it and its root (0 for the root), and a literal's permission.
    private val depth: Int,
    private val permission: String?,
) : Command<S>, SuggestionProvider<S>, Predicate<S> {
    /**
     * The tree's builder. Each node it builds is a [BrigadierTree] too, as the one object for
     * each of Brigadier's callbacks on it (who may use it, running it, suggesting for it), so a
     * plugin loads one class for all of them.
     */
    public constructor(
        /** Our view of a Brigadier source: permissions, name, replies. */
        wrap: Function<S, CommandSource>,
        /** The dispatcher in use now: a reload replaces it without rebuilding these nodes' callbacks. */
        dispatcher: Supplier<CommandDispatcher>,
        /** What a source is told after a command: read on every run, so the plugin can set it once its translations are loaded. */
        feedback: Supplier<CommandFeedback> = Supplier { CommandFeedback.ENGLISH },
        /**
         * Where a command runs: right away on Brigadier's thread by default (Minecraft's server
         * thread on Fabric), or handed to the plugin's own thread on a proxy, whose commands arrive
         * on the proxy's pool. A handed-off command always counts as run for Brigadier; our reply
         * says how it went.
         */
        runOn: ((() -> Unit) -> Unit)? = null,
        /**
         * The type of each argument but a command's last (which takes the rest of the line):
         * Brigadier's word by default, which reads letters, digits and `_-.+` only. Paper's gives
         * the client a word but reads any word on the server, so a selector (`@a`) reaches our parser.
         */
        word: ArgumentType<String> = StringArgumentType.word(),
        /**
         * Whether a source has a permission node, for who sees a command; by default [wrap]'s
         * answer. A platform can answer without making our view of the source.
         */
        permits: BiPredicate<S, String>? = null,
    ) : this(wrap, dispatcher, feedback, runOn, word, permits, 0, null)

    /** One root node, called [label]: the root's name or one of its aliases. */
    public fun build(root: CommandNode, label: String): LiteralCommandNode<S> = literal(root, label, 0).build()

    private fun at(depth: Int, permission: String?) = BrigadierTree(wrap, dispatcher, feedback, runOn, word, permits, depth, permission)

    // Each node knows its depth: every node is one word but a last argument, so the root starts
    // that many words before it. Where it starts can't be read from the context's nodes alone:
    // Paper 1.20.6, after /minecraft:reload, hands the command a context without the root's literal.
    private fun literal(node: CommandNode, label: String, depth: Int): LiteralArgumentBuilder<S> {
        val builder = LiteralArgumentBuilder.literal<S>(label)
        val ours = at(depth, node.permission?.node)
        builder.requires(ours)
        builder.executes(ours)
        if (node.children.isNotEmpty()) {
            for (child in node.children) {
                for (name in listOf(child.name) + child.aliases) builder.then(literal(child, name, depth + 1))
            }
        } else {
            arguments(node, 0, depth + 1)?.let { builder.then(it) }
        }
        return builder
    }

    // The arguments from [index] on, each the child of the one before.
    private fun arguments(node: CommandNode, index: Int, depth: Int): ArgumentBuilder<S, *>? {
        val argument = node.arguments.getOrNull(index) ?: return null
        val last = index == node.arguments.lastIndex
        val type = if (last) StringArgumentType.greedyString() else word
        val builder = RequiredArgumentBuilder.argument<S, String>(argument.name, type)
        val ours = at(depth, null)
        builder.suggests(ours)
        builder.executes(ours)
        arguments(node, index + 1, depth + 1)?.let { builder.then(it) }
        return builder
    }

    /** Whether [source] may use this node: a literal's permission. */
    override fun test(source: S): Boolean {
        val permission = permission ?: return true
        val check = permits
        return if (check != null) check.test(source, permission) else wrap.apply(source).hasPermission(permission)
    }

    /** Runs this node: the line from its root on goes to our dispatcher. */
    override fun run(context: CommandContext<S>): Int {
        val source = wrap.apply(context.source)
        val line = ours(lineAt(context, depth))
        val hop = runOn
        if (hop != null) {
            hop { feedback.get().message(dispatcher.get().dispatch(source, line), source)?.let(source::reply) }
            return Command.SINGLE_SUCCESS
        }
        val result = dispatcher.get().dispatch(source, line)
        feedback.get().message(result, source)?.let(source::reply)
        return if (result == CommandResult.Ran) Command.SINGLE_SUCCESS else 0
    }

    /**
     * Completes the word being typed, which starts after the last space: our dispatcher suggests
     * whole words, and a greedy argument's "word" is only its last one.
     */
    override fun getSuggestions(context: CommandContext<S>, builder: SuggestionsBuilder): CompletableFuture<Suggestions> {
        val start = wordsBefore(builder.input, builder.start, depth)
        val typed = ours(builder.input.substring(start, builder.start) + builder.remaining)
        val wordStart = builder.start + builder.remaining.lastIndexOf(' ') + 1
        val offset = builder.createOffset(wordStart)
        for (suggestion in dispatcher.get().suggest(wrap.apply(context.source), typed)) offset.suggest(suggestion)
        return offset.buildFuture()
    }

    // A root registered under the plugin's prefix (`xsample:pay`, when another plugin has
    // `/pay`) is our dispatcher's `pay`.
    private fun ours(line: String): String {
        val colon = line.indexOf(':')
        val space = line.indexOf(' ').let { if (it < 0) line.length else it }
        return if (colon in 1 until space) line.substring(colon + 1) else line
    }

    internal companion object {
        // The line from the root of a node [depth] words below it that ran in [context]: from the
        // node that ran, the last one parsed (after execute's "run", in the last context of the
        // chain), back [depth] words.
        internal fun <S> lineAt(context: CommandContext<S>, depth: Int): String {
            var last = context
            while (true) last = last.child ?: break
            val ran = last.nodes.lastOrNull() ?: return context.input
            return context.input.substring(wordsBefore(context.input, ran.range.start, depth))
        }

        // Where the word [words] words before [from] starts in [input], the words split by spaces.
        internal fun wordsBefore(input: String, from: Int, words: Int): Int {
            var i = from
            repeat(words) {
                while (i > 0 && input[i - 1] == ' ') i--
                while (i > 0 && input[i - 1] != ' ') i--
            }
            return i
        }
    }
}

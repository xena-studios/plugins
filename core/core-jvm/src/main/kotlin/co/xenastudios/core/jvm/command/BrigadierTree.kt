package co.xenastudios.core.jvm.command

import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandFeedback
import co.xenastudios.core.common.command.CommandNode
import co.xenastudios.core.common.command.CommandResult
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.permission.has
import com.mojang.brigadier.Command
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
 * Generic over the server's command source [S], so it's tested on the JVM with plain Brigadier:
 * platform-fabric gives it Minecraft's, platform-velocity Velocity's. Brigadier is the server's
 * (Minecraft's, or Velocity's fork of it, which keeps Mojang's API), never shipped.
 */
public class BrigadierTree<S>(
    /** Our view of a Brigadier source: permissions, name, replies. */
    private val wrap: (S) -> CommandSource,
    /** The dispatcher in use now: a reload replaces it without rebuilding these nodes' callbacks. */
    private val dispatcher: () -> CommandDispatcher,
    /** What a source is told after a command: read on every run, so the plugin can set it once its translations are loaded. */
    private val feedback: () -> CommandFeedback = { CommandFeedback.ENGLISH },
    /**
     * Where a command runs: right away on Brigadier's thread by default (Minecraft's server
     * thread on Fabric), or handed to the plugin's own thread on a proxy, whose commands arrive
     * on the proxy's pool. A handed-off command always counts as run for Brigadier; our reply
     * says how it went.
     */
    private val runOn: ((() -> Unit) -> Unit)? = null,
) {
    /** One root node, called [label]: the root's name or one of its aliases. */
    public fun build(root: CommandNode, label: String): LiteralCommandNode<S> = literal(root, label, 0).build()

    // Each node knows its depth, the words between it and the root (0 for the root): every node
    // is one word but a last argument, so the root starts that many words before it. Where it
    // starts can't be read from the context's nodes alone: Paper 1.20.6, after /minecraft:reload,
    // hands the command a context without the root's literal.
    private fun literal(node: CommandNode, label: String, depth: Int): LiteralArgumentBuilder<S> {
        val builder = LiteralArgumentBuilder.literal<S>(label)
        builder.requires { source -> wrap(source).has(node.permission) }
        builder.executes(Run(depth))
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
        val type = if (last) StringArgumentType.greedyString() else StringArgumentType.word()
        val builder = RequiredArgumentBuilder.argument<S, String>(argument.name, type)
        builder.suggests(Suggest(depth))
        builder.executes(Run(depth))
        arguments(node, index + 1, depth + 1)?.let { builder.then(it) }
        return builder
    }

    // Runs a node [depth] words below its root: the line from the root on goes to our dispatcher.
    private inner class Run(private val depth: Int) : Command<S> {
        override fun run(context: CommandContext<S>): Int {
            val source = wrap(context.source)
            val line = ours(lineAt(context, depth))
            val hop = runOn
            if (hop != null) {
                hop { feedback().message(dispatcher().dispatch(source, line), source)?.let(source::reply) }
                return Command.SINGLE_SUCCESS
            }
            val result = dispatcher().dispatch(source, line)
            feedback().message(result, source)?.let(source::reply)
            return if (result == CommandResult.Ran) Command.SINGLE_SUCCESS else 0
        }
    }

    // A root registered under the plugin's prefix (`xsample:pay`, when another plugin has
    // `/pay`) is our dispatcher's `pay`.
    private fun ours(line: String): String {
        val colon = line.indexOf(':')
        val space = line.indexOf(' ').let { if (it < 0) line.length else it }
        return if (colon in 1 until space) line.substring(colon + 1) else line
    }

    // Completes the word being typed, which starts after the last space, for an argument [depth]
    // words below its root: our dispatcher suggests whole words, and a greedy argument's "word"
    // is only its last one.
    private inner class Suggest(private val depth: Int) : SuggestionProvider<S> {
        override fun getSuggestions(context: CommandContext<S>, builder: SuggestionsBuilder): CompletableFuture<Suggestions> {
            val start = wordsBefore(builder.input, builder.start, depth)
            val typed = ours(builder.input.substring(start, builder.start) + builder.remaining)
            val wordStart = builder.start + builder.remaining.lastIndexOf(' ') + 1
            val offset = builder.createOffset(wordStart)
            for (suggestion in dispatcher().suggest(wrap(context.source), typed)) offset.suggest(suggestion)
            return offset.buildFuture()
        }
    }

    public companion object {
        /**
         * The line our dispatcher gets: from this plugin's root word on, so `/execute as Zach
         * run pay Bob 5` hands over `pay Bob 5`.
         */
        public fun <S> line(context: CommandContext<S>): String = context.input.substring(commandStart(context))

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

        private fun <S> commandStart(context: CommandContext<S>): Int {
            // The last context in a chain (after execute's "run") is the one with our nodes.
            var last = context
            while (true) last = last.child ?: break
            return last.nodes.firstOrNull()?.range?.start ?: 0
        }
    }
}

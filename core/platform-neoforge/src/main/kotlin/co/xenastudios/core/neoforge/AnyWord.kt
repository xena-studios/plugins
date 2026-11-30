package co.xenastudios.core.neoforge

import com.google.gson.JsonObject
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import net.minecraft.commands.synchronization.ArgumentTypeInfo
import net.minecraft.commands.synchronization.ArgumentTypeInfos
import net.minecraft.network.FriendlyByteBuf
import java.lang.reflect.Modifier

/**
 * The type of each argument but a command's last ([co.xenastudios.core.jvm.command.BrigadierTree]'s
 * `word`): Brigadier's word to the client, any word to the server, so a target selector
 * (`@a[distance=..10]`) reaches our parser, as on Paper. Brigadier's own word reads only
 * `[A-Za-z0-9_-.+]` and stops a selector before our code sees it.
 *
 * Minecraft sends each argument's type by its class ([ArgumentTypeInfos.unpack]), so this type is
 * listed there once, by the class, as the info for itself, and unpacks to the template of
 * Brigadier's word: the command packet carries `brigadier:string` (a word), which every client
 * knows, and nothing is added to Minecraft's registry of argument types (that would need a client
 * mod). The list is private, so this reaches in, once, when the plugin starts (by its type: its
 * name differs between Fabric, NeoForge and Forge). If it can't, commands keep Brigadier's word ([type]
 * says which).
 */
internal object AnyWord :
    ArgumentType<String>,
    ArgumentTypeInfo<AnyWord, ArgumentTypeInfo.Template<AnyWord>> {

    // The word's template: what the client is sent for this type. Read when the first packet is
    // made, once Minecraft has listed its own types (a mod starts before that).
    @Suppress("UNCHECKED_CAST")
    private val word by lazy { ArgumentTypeInfos.unpack(StringArgumentType.word()) as ArgumentTypeInfo.Template<AnyWord> }

    private val listed: Boolean by lazy {
        try {
            // The one static map: BY_CLASS in Mojang's names, another name in Fabric's and Forge's.
            val maps = ArgumentTypeInfos::class.java.declaredFields.filter {
                Modifier.isStatic(it.modifiers) && Map::class.java.isAssignableFrom(it.type)
            }
            val field = maps.firstOrNull { it.name == "BY_CLASS" } ?: maps.single()
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val byClass = field.get(null) as MutableMap<Class<*>, ArgumentTypeInfo<*, *>>
            // NeoForge and Forge add theirs (registerByClass) holding this lock.
            synchronized(ArgumentTypeInfos::class.java) { byClass.putIfAbsent(AnyWord::class.java, this) }
            true
        } catch (e: Exception) {
            false
        } catch (e: LinkageError) {
            false
        }
    }

    /** This type where it could be listed with Minecraft, else Brigadier's word. */
    fun type(): ArgumentType<String> = if (listed) this else StringArgumentType.word()

    // Up to the next space: the line's words are split by spaces, as our dispatcher splits them.
    override fun parse(reader: StringReader): String {
        val start = reader.cursor
        while (reader.canRead() && reader.peek() != ' ') reader.skip()
        return reader.string.substring(start, reader.cursor)
    }

    override fun unpack(argument: AnyWord): ArgumentTypeInfo.Template<AnyWord> = word

    // Only templates from [unpack] are ever written, and they're the word's, whose info writes
    // them; nothing reads this type from a packet.
    override fun serializeToNetwork(template: ArgumentTypeInfo.Template<AnyWord>, buffer: FriendlyByteBuf): Unit =
        throw UnsupportedOperationException("A word is sent as Brigadier's")

    override fun deserializeFromNetwork(buffer: FriendlyByteBuf): ArgumentTypeInfo.Template<AnyWord> =
        throw UnsupportedOperationException("A word is read as Brigadier's")

    override fun serializeToJson(template: ArgumentTypeInfo.Template<AnyWord>, json: JsonObject) {}

    override fun toString(): String = "word()"
}

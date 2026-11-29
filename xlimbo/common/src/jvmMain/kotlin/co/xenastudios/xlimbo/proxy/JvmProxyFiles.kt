package co.xenastudios.xlimbo.proxy

import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.family.Family
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.jvm.config.ConfigFile
import co.xenastudios.core.jvm.config.RememberingYaml
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xlimbo.Loaded
import co.xenastudios.xlimbo.XLimboMessages
import co.xenastudios.xlimbo.config.XLimboProxyConfig
import java.nio.file.Path

/**
 * The companion's files on a proxy: the family's `config.yml`, then `config.yml` in the plugin's
 * [folder] ([XLimboProxyConfig]), then `lang/`, with the same messages as the limbo server's.
 * [config] alone as the proxy starts; [translations] off its threads.
 */
public class JvmProxyFiles(
    private val folder: Path,
    private val family: Family,
    /** The jar's translations: [LangFolder.shipped] of `JvmFiles.LANGUAGES`. */
    private val shipped: Map<LanguageTag, String>,
    private val log: Log,
) : ProxyFiles {
    private val file = ConfigFile(XLimboProxyConfig, folder.resolve("config.yml"), RememberingYaml())

    @Volatile
    private var last: Config? = null

    override fun load(): Loaded {
        val config = config()
        return translations(config.config, config.problems)
    }

    /** `config.yml` alone, its problems unlogged: [translations] logs them. */
    public fun config(): Loaded {
        val problems = ArrayList<String>()
        val config = when (val loaded = file.load()) {
            is Outcome.Ok -> {
                loaded.value.notices.forEach { log.info("config.yml: ${it.message}") }
                loaded.value.problems.forEach { problems += it.describe("config.yml") }
                loaded.value.config
            }
            is Outcome.Err -> {
                problems += "${loaded.error}; ${if (last == null) "using the defaults" else "keeping the settings from before"} until it's fixed."
                last ?: XLimboProxyConfig.defaults
            }
        }
        last = config
        return Loaded(config, Translations.of(XLimboMessages.catalog, emptyMap()), problems)
    }

    /** The family's settings and `lang/`, for [config]; logs every problem, [configProblems] among them. */
    public fun translations(config: Config, configProblems: List<String> = emptyList()): Loaded {
        val problems = ArrayList(configProblems)
        val familyLoad = family.load()
        familyLoad.error?.let { problems += it.message }
        familyLoad.problems.forEach { problems += it.describe("plugins/Xena/config.yml") }
        familyLoad.notices.forEach { log.info("plugins/Xena/config.yml: ${it.message}") }
        val look = family.look(config, XLimboProxyConfig.messages)
        val lang = LangFolder(folder, XLimboMessages.catalog, shipped).load(look.languages, look.theme)
        lang.notices.forEach { log.info(it.message) }
        lang.problems.forEach { problems += it.message }
        problems.forEach(log::warn)
        return Loaded(config, lang.translations, problems)
    }
}

package co.xenastudios.core.jvm.menu

import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.i18n.MessageCatalog
import co.xenastudios.core.common.i18n.TranslationCheck
import co.xenastudios.core.common.menu.MenuMessages
import co.xenastudios.core.jvm.config.JvmYaml
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * core/lang/menu/<tag>.yml, the menu words plugins copy into their lang files: every language
 * the family ships, each with every one of [MenuMessages], and no tag or placeholder the English
 * doesn't have.
 */
class MenuLangTest {
    @Test
    fun everyLanguageHasEveryMenuWord() {
        val folder = File(System.getProperty("xena.menuLang"))
        val files = folder.listFiles().orEmpty().filter { it.name.endsWith(".yml") }.associate { LanguageTag.of(it.name.removeSuffix(".yml")) to it.readText() }
        assertEquals(setOf("de", "es", "fr", "pl", "pt-BR", "ru", "zh-CN"), files.keys.map { it.toString() }.toSet())
        TranslationCheck.verify(MessageCatalog.of(MenuMessages), files, JvmYaml)
    }
}

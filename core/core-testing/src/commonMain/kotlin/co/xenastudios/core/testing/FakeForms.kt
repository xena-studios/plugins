package co.xenastudios.core.testing

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.menu.Form
import co.xenastudios.core.common.menu.FormAnswer
import co.xenastudios.core.common.menu.Forms

/**
 * Bedrock forms for tests, as Floodgate would send them: the players in [bedrock] play on
 * Bedrock, each form sent is kept as what they see ([showing]), and a test answers it ([answer],
 * or `null` to close it).
 *
 * ```kotlin
 * val forms = FakeForms().also { it.bedrock += steve; menus.forms = it }
 * flows.start(steve, punish)
 * forms.answer(steve, FormAnswer.Button(0))
 * ```
 */
public class FakeForms : Forms {
    /** Who plays on Bedrock. */
    public val bedrock: MutableSet<PlayerRef> = HashSet()

    /** Every form sent, in order. */
    public val sent: MutableList<Pair<PlayerRef, Form>> = ArrayList()

    private val waiting = HashMap<PlayerRef, Pair<Form, (FormAnswer?) -> Unit>>()

    override fun isBedrock(player: PlayerRef): Boolean = player in bedrock

    override fun send(player: PlayerRef, form: Form, answer: (FormAnswer?) -> Unit): Boolean {
        if (player !in bedrock) return false
        sent += player to form
        waiting[player] = form to answer
        return true
    }

    /** The form [player] has open, if any. */
    public fun showing(player: PlayerRef): Form? = waiting[player]?.first

    /** [player] answers their open form with [answer] (`null`: they close it). */
    public fun answer(player: PlayerRef, answer: FormAnswer?) {
        val (_, handler) = waiting.remove(player) ?: error("$player has no form open")
        handler(answer)
    }
}

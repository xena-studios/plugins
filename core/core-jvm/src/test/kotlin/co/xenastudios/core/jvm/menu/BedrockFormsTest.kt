package co.xenastudios.core.jvm.menu

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.menu.CustomForm
import co.xenastudios.core.common.menu.FormAnswer
import co.xenastudios.core.common.menu.FormElement
import co.xenastudios.core.common.menu.ModalForm
import co.xenastudios.core.common.menu.SimpleForm
import org.geysermc.cumulus.form.Form
import org.geysermc.cumulus.form.impl.FormDefinition
import org.geysermc.cumulus.form.impl.FormDefinitions
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.geysermc.cumulus.form.CustomForm as CumulusCustom
import org.geysermc.cumulus.form.ModalForm as CumulusModal
import org.geysermc.cumulus.form.SimpleForm as CumulusSimple

/**
 * Our forms as Cumulus' (what Floodgate sends a Bedrock client), and the client's answers read
 * back, through Cumulus' own response handling: the JSON a Bedrock client sends for each form.
 * Floodgate and a real client aren't here (CI has neither).
 */
class BedrockFormsTest {
    private val steve = PlayerRef.of(kotlin.uuid.Uuid.parse("00000000-0000-0000-0009-000000000001"))
    private val sent = ArrayList<Pair<UUID, Any>>()
    private val forms = BedrockForms({ it.leastSignificantBits == 0x0009000000000001L }, { uuid, form -> sent += uuid to form; true }, javaClass.classLoader)

    // Answers [form] as a Bedrock client would, with [json].
    private fun respond(form: Any, json: String?) {
        val cumulus = form as Form
        val definition: FormDefinition<Form, *, *> = FormDefinitions.instance().definitionFor(cumulus)
        definition.handleFormResponse(cumulus, json)
    }

    @Test
    fun aSimpleFormIsButtonsAndItsAnswerTheOnePressed() {
        var answer: FormAnswer? = null
        assertTrue(forms.send(steve, SimpleForm("Template", "Player: Steve", listOf("Spam", "§7Hacking", "« Back"))) { answer = it })
        val (uuid, form) = sent.single()
        assertEquals(0x0009000000000001L, uuid.leastSignificantBits)
        val simple = assertIs<CumulusSimple>(form)
        assertEquals("Template", simple.title())
        assertEquals("Player: Steve", simple.content())
        assertEquals(listOf("Spam", "§7Hacking", "« Back"), simple.buttons().map { it!!.text() })
        respond(form, "1")
        assertEquals(1, assertIs<FormAnswer.Button>(answer).index)
    }

    @Test
    fun aCustomFormsFieldsAreReadInOrder() {
        var answer: FormAnswer? = FormAnswer.Button(-1)
        val ours = CustomForm(
            "Duration",
            listOf(
                FormElement.Label("Player: Steve"),
                FormElement.StepSlider("Duration", listOf("1h", "1d", "Permanent")),
                FormElement.Dropdown("Reason", listOf("Spam", "Hacking"), 1),
                FormElement.Slider("Amount", 1f, 64f, 1f, 16f),
                FormElement.Input("Or type one", "7d"),
                FormElement.Toggle("Go back"),
            ),
        )
        forms.send(steve, ours) { answer = it }
        val custom = assertIs<CumulusCustom>(sent.single().second)
        assertEquals(6, custom.content().size)
        respond(custom, """[null, 2, 0, 32, "5d", true]""")
        val values = assertIs<FormAnswer.Values>(answer).values
        assertEquals(listOf(null, 2, 0, 32f, "5d", true), values)
        // A closed form: no answer.
        forms.send(steve, ours) { answer = it }
        respond(sent.last().second, null)
        assertNull(answer)
    }

    @Test
    fun aModalIsTwoButtons() {
        var answer: FormAnswer? = null
        forms.send(steve, ModalForm("Punish Steve", "Duration: 5d", "Confirm", "« Back")) { answer = it }
        val modal = assertIs<CumulusModal>(sent.single().second)
        assertEquals("Confirm", modal.button1())
        assertEquals("« Back", modal.button2())
        respond(modal, "true")
        assertTrue(assertIs<FormAnswer.Modal>(answer).yes)
        forms.send(steve, ModalForm("t", "c", "y", "n")) { answer = it }
        respond(sent.last().second, "false")
        assertFalse(assertIs<FormAnswer.Modal>(answer).yes)
    }

    @Test
    fun withoutFloodgateOrGeyserThereAreNoForms() {
        assertNull(BedrockForms.find(javaClass.classLoader))
        assertTrue(forms.isBedrock(steve))
        assertFalse(forms.isBedrock(PlayerRef.of(kotlin.uuid.Uuid.parse("00000000-0000-0000-0000-000000000002"))))
    }
}

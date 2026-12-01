package co.xenastudios.core.jvm.menu

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.common.menu.CustomForm
import co.xenastudios.core.common.menu.Form
import co.xenastudios.core.common.menu.FormAnswer
import co.xenastudios.core.common.menu.FormElement
import co.xenastudios.core.common.menu.Forms
import co.xenastudios.core.common.menu.ModalForm
import co.xenastudios.core.common.menu.SimpleForm
import java.lang.reflect.Method
import java.util.UUID
import java.util.function.Consumer

/**
 * [Forms] through Floodgate's API, or Geyser's where Geyser runs on the server itself (Fabric,
 * NeoForge), with Cumulus' forms, which both take: found by name with reflection, so no plugin
 * carries either and nothing of theirs loads until a Bedrock player opens a flow
 * (decisions/2026-11-30-menu-flows.md). Each platform's `Menus.forms` asks [find] the first time
 * a flow opens.
 *
 * Every Cumulus call is by name, against the Cumulus Floodgate 2.2 ships (1.1) and Geyser's
 * (2.0), whose builders have the same methods. Tested against Cumulus' own classes
 * (`BedrockFormsTest`); a real Bedrock client isn't, as CI has none.
 */
public class BedrockForms internal constructor(
    private val bedrock: (UUID) -> Boolean,
    private val sender: (UUID, Any) -> Boolean,
    private val cumulus: ClassLoader,
) : Forms {
    override fun isBedrock(player: PlayerRef): Boolean = try {
        bedrock(player.javaUuid)
    } catch (e: Exception) {
        false
    }

    override fun send(player: PlayerRef, form: Form, answer: (FormAnswer?) -> Unit): Boolean = try {
        sender(player.javaUuid, build(form, answer))
    } catch (e: ReflectiveOperationException) {
        false
    } catch (e: RuntimeException) {
        false
    }

    /** [form] as Cumulus' own, which calls [answer] once it's answered or closed. */
    internal fun build(form: Form, answer: (FormAnswer?) -> Unit): Any {
        val builder: Any
        val type: Class<*>
        when (form) {
            is SimpleForm -> {
                type = cls("org.geysermc.cumulus.form.SimpleForm\$Builder")
                builder = cls("org.geysermc.cumulus.form.SimpleForm").getMethod("builder").invoke(null)
                type.getMethod("content", String::class.java).invoke(builder, form.content)
                val button = type.getMethod("button", String::class.java)
                for (text in form.buttons) button.invoke(builder, text)
            }
            is ModalForm -> {
                type = cls("org.geysermc.cumulus.form.ModalForm\$Builder")
                builder = cls("org.geysermc.cumulus.form.ModalForm").getMethod("builder").invoke(null)
                type.getMethod("content", String::class.java).invoke(builder, form.content)
                type.getMethod("button1", String::class.java).invoke(builder, form.yes)
                type.getMethod("button2", String::class.java).invoke(builder, form.no)
            }
            is CustomForm -> {
                type = cls("org.geysermc.cumulus.form.CustomForm\$Builder")
                builder = cls("org.geysermc.cumulus.form.CustomForm").getMethod("builder").invoke(null)
                for (element in form.elements) add(type, builder, element)
            }
        }
        val general = cls("org.geysermc.cumulus.form.util.FormBuilder")
        general.getMethod("title", String::class.java).invoke(builder, form.title)
        // Exactly one of the two is called, once: an answer, or a close (or an answer Cumulus couldn't read).
        general.getMethod("validResultHandler", Consumer::class.java).invoke(builder, Consumer<Any> { response -> answer(read(form, response)) })
        general.getMethod("closedOrInvalidResultHandler", Runnable::class.java).invoke(builder, Runnable { answer(null) })
        return general.getMethod("build").invoke(builder)
    }

    private fun add(type: Class<*>, builder: Any, element: FormElement) {
        val string = String::class.java
        when (element) {
            is FormElement.Label -> type.getMethod("label", string).invoke(builder, element.text)
            is FormElement.Dropdown -> type.getMethod("dropdown", string, List::class.java, Int::class.javaPrimitiveType).invoke(builder, element.text, element.options, element.default)
            is FormElement.StepSlider -> type.getMethod("stepSlider", string, List::class.java, Int::class.javaPrimitiveType).invoke(builder, element.text, element.steps, element.default)
            is FormElement.Slider -> {
                val float = Float::class.javaPrimitiveType
                type.getMethod("slider", string, float, float, float, float).invoke(builder, element.text, element.min, element.max, element.step, element.default)
            }
            is FormElement.Input -> type.getMethod("input", string, string, string).invoke(builder, element.text, element.placeholder, element.default)
            is FormElement.Toggle -> type.getMethod("toggle", string, Boolean::class.javaPrimitiveType).invoke(builder, element.text, element.default)
        }
    }

    // Cumulus' response as ours: the button, each field's value, or which of the modal's two.
    private fun read(form: Form, response: Any): FormAnswer? = try {
        when (form) {
            is SimpleForm -> FormAnswer.Button(call(response, "org.geysermc.cumulus.response.SimpleFormResponse", "clickedButtonId") as Int)
            is ModalForm -> FormAnswer.Modal(call(response, "org.geysermc.cumulus.response.ModalFormResponse", "clickedFirst") as Boolean)
            is CustomForm -> {
                val type = cls("org.geysermc.cumulus.response.CustomFormResponse")
                val int = Int::class.javaPrimitiveType
                FormAnswer.Values(
                    form.elements.mapIndexed { i, element ->
                        val getter = when (element) {
                            is FormElement.Label -> null
                            is FormElement.Dropdown -> "asDropdown"
                            is FormElement.StepSlider -> "asStepSlider"
                            is FormElement.Slider -> "asSlider"
                            is FormElement.Input -> "asInput"
                            is FormElement.Toggle -> "asToggle"
                        }
                        getter?.let { type.getMethod(it, int).invoke(response, i) }
                    },
                )
            }
        }
    } catch (e: ReflectiveOperationException) {
        null
    } catch (e: RuntimeException) {
        null
    }

    private fun call(target: Any, type: String, method: String): Any? = cls(type).getMethod(method).invoke(target)

    private fun cls(name: String): Class<*> = Class.forName(name, true, cumulus)

    public companion object {
        /**
         * Floodgate's forms, else Geyser's, if either's API is visible from [loader] (the
         * plugin's own class loader sees other plugins' and mods' classes); `null` if neither is.
         */
        @JvmStatic
        public fun find(loader: ClassLoader): BedrockForms? = floodgate(loader) ?: geyser(loader)

        private fun floodgate(loader: ClassLoader): BedrockForms? = through(loader, "org.geysermc.floodgate.api.FloodgateApi", "getInstance", "isFloodgatePlayer")

        private fun geyser(loader: ClassLoader): BedrockForms? = through(loader, "org.geysermc.geyser.api.GeyserApi", "api", "isBedrockPlayer")

        private fun through(loader: ClassLoader, apiName: String, instance: String, check: String): BedrockForms? = try {
            val type = Class.forName(apiName, true, loader)
            val api = type.getMethod(instance).invoke(null)
            if (api == null) {
                null
            } else {
                val isBedrock = type.getMethod(check, UUID::class.java)
                val form = Class.forName("org.geysermc.cumulus.form.Form", true, type.classLoader)
                val send: Method = type.getMethod("sendForm", UUID::class.java, form)
                BedrockForms({ isBedrock.invoke(api, it) == true }, { uuid, built -> send.invoke(api, uuid, built) != false }, type.classLoader)
            }
        } catch (e: ReflectiveOperationException) {
            null
        } catch (e: LinkageError) {
            null
        } catch (e: RuntimeException) {
            null
        }
    }
}

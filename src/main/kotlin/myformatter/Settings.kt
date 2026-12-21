package myformatter

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.panel

/** Which alignments are on. Each one is independent of the others. */
@Service
@State(name = "MyFormatterSettings", storages = [Storage("myFormatter.xml")])
class FormatterSettings : SimplePersistentStateComponent<FormatterSettings.Data>(Data()) {
    class Data : BaseState() {
        var alignParameters by property(true)
        var alignAssignments by property(true)
    }

    var alignParameters: Boolean
        get() = state.alignParameters
        set(value) { state.alignParameters = value }

    var alignAssignments: Boolean
        get() = state.alignAssignments
        set(value) { state.alignAssignments = value }

    companion object {
        fun getInstance(): FormatterSettings = service()
    }
}

class FormatterConfigurable : BoundConfigurable("My Formatter") {
    override fun createPanel(): DialogPanel {
        val settings = FormatterSettings.getInstance()
        return panel {
            row {
                checkBox("Align parameters")
                    .comment("Go: the type column. PHP: the <code>\$name</code> column, also of class properties, and the values of named arguments.")
                    .bindSelected(settings::alignParameters)
            }
            row {
                checkBox("Align assignments")
                    .comment("The operators (<code>=</code>, <code>:=</code>, <code>+=</code>, <code>.=</code>, ...) of consecutive assignments.")
                    .bindSelected(settings::alignAssignments)
            }
        }
    }

    override fun apply() {
        super.apply()
        EditorFormatter.refreshAll()
    }
}

package dev.typephp.phpstorm

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.project.Project
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent

@Service(Service.Level.PROJECT)
@State(name = "TypePhpSettings", storages = [Storage("typephp.xml")])
internal class TypePhpSettings : PersistentStateComponent<TypePhpSettings.State> {
    data class State(
        var enabled: Boolean = true,
        var phpPath: String = "",
        var tphpPath: String = "",
        var backendPath: String = "",
        var autoDownloadBackend: Boolean = true,
    )

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    companion object {
        fun getInstance(project: Project): TypePhpSettings = project.service()
    }
}

internal class TypePhpSettingsConfigurable(private val project: Project) : Configurable {
    private val enabledCheckbox = JBCheckBox("Enable TypePHP (.tphp) Language Server")
    private val phpPathField = JBTextField()
    private val tphpPathField = JBTextField()
    private val backendPathField = JBTextField()
    private val autoDownloadCheckbox = JBCheckBox("Auto-download phpantom_lsp backend when not found")

    override fun getDisplayName(): String = "TypePHP (.tphp)"

    override fun createComponent(): JComponent {
        phpPathField.emptyText.text = "Auto-detect (PATH / Homebrew / Herd)"
        tphpPathField.emptyText.text = "Auto-detect (bin/tphp, vendor/autoload.php, global shim)"
        backendPathField.emptyText.text = "Auto-detect (phpantom_lsp)"

        reset()

        return FormBuilder.createFormBuilder()
            .addComponent(enabledCheckbox)
            .addLabeledComponent("PHP executable:", phpPathField)
            .addLabeledComponent("tphp CLI path:", tphpPathField)
            .addLabeledComponent("LSP backend path:", backendPathField)
            .addComponent(autoDownloadCheckbox)
            .addComponentFillVertically(javax.swing.JPanel(), 0)
            .panel
    }

    override fun isModified(): Boolean {
        val state = TypePhpSettings.getInstance(project).state
        return enabledCheckbox.isSelected != state.enabled ||
            phpPathField.text.trim() != state.phpPath ||
            tphpPathField.text.trim() != state.tphpPath ||
            backendPathField.text.trim() != state.backendPath ||
            autoDownloadCheckbox.isSelected != state.autoDownloadBackend
    }

    override fun apply() {
        val state = TypePhpSettings.getInstance(project).state
        state.enabled = enabledCheckbox.isSelected
        state.phpPath = phpPathField.text.trim()
        state.tphpPath = tphpPathField.text.trim()
        state.backendPath = backendPathField.text.trim()
        state.autoDownloadBackend = autoDownloadCheckbox.isSelected

        val clientManager = LspClientManager.getInstance(project)
        if (state.enabled) {
            clientManager.stopAndRestartClientsIfNeeded(TypePhpLspIntegrationProvider::class.java)
        } else {
            clientManager.stopClients(TypePhpLspIntegrationProvider::class.java)
        }
    }

    override fun reset() {
        val state = TypePhpSettings.getInstance(project).state
        enabledCheckbox.isSelected = state.enabled
        phpPathField.text = state.phpPath
        tphpPathField.text = state.tphpPath
        backendPathField.text = state.backendPath
        autoDownloadCheckbox.isSelected = state.autoDownloadBackend
    }
}

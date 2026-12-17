package dev.typephp.phpstorm

import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.extensions.PluginId
import org.jetbrains.plugins.textmate.api.TextMateBundleProvider
import java.nio.file.Files

internal class TypePhpTextMateBundleProvider : TextMateBundleProvider {
    override fun getBundles(): List<TextMateBundleProvider.PluginBundle> {
        val plugin = PluginManagerCore.getPlugin(PluginId.getId("dev.typephp.phpstorm")) ?: return emptyList()
        val bundleDir = plugin.pluginPath.resolve("textmate")
        if (!Files.isDirectory(bundleDir)) {
            return emptyList()
        }
        return listOf(TextMateBundleProvider.PluginBundle("TypePHP", bundleDir))
    }
}

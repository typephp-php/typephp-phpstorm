package dev.typephp.phpstorm

import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.extensions.PluginId
import org.jetbrains.plugins.textmate.api.TextMateBundleProvider
import java.nio.file.Files
import java.nio.file.Path

internal class TypePhpTextMateBundleProvider : TextMateBundleProvider {
    override fun getBundles(): List<TextMateBundleProvider.PluginBundle> {
        val pluginRoot = PluginManagerCore.getPlugin(PluginId.getId("dev.typephp.lang"))?.pluginPath
            ?: resolveFallbackPluginRoot()
            ?: return emptyList()

        val bundleDir = pluginRoot.resolve("textmate")
        if (!Files.isDirectory(bundleDir)) {
            return emptyList()
        }

        return listOf(TextMateBundleProvider.PluginBundle("TypePHP", bundleDir))
    }

    private fun resolveFallbackPluginRoot(): Path? {
        val location = TypePhpTextMateBundleProvider::class.java.protectionDomain?.codeSource?.location
            ?: return null
        val codePath = runCatching { Path.of(location.toURI()) }.getOrNull() ?: return null
        return if (Files.isRegularFile(codePath)) codePath.parent?.parent else codePath.parent
    }
}
package dev.typephp.phpstorm

import org.jetbrains.plugins.textmate.api.TextMateBundleProvider
import java.nio.file.Files
import java.nio.file.Path

internal class TypePhpTextMateBundleProvider : TextMateBundleProvider {
    override fun getBundles(): List<TextMateBundleProvider.PluginBundle> {
        val location = TypePhpTextMateBundleProvider::class.java.protectionDomain?.codeSource?.location
            ?: return emptyList()
        val codePath = runCatching { Path.of(location.toURI()) }.getOrNull() ?: return emptyList()
        val pluginRoot = if (Files.isRegularFile(codePath)) codePath.parent?.parent else codePath.parent
        val bundleDir = pluginRoot?.resolve("textmate") ?: return emptyList()
        if (!Files.isDirectory(bundleDir)) {
            return emptyList()
        }
        return listOf(TextMateBundleProvider.PluginBundle("TypePHP", bundleDir))
    }
}

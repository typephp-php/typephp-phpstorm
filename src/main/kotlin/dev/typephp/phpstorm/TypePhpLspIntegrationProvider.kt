package dev.typephp.phpstorm

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.wsl.WSLCommandLineOptions
import com.intellij.execution.wsl.WslPath
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.api.ProjectWideLspClientDescriptor
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspFormattingCustomizer
import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import com.intellij.platform.lsp.api.lsWidget.LspClientWidgetItem
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

private const val LSP_BOOTSTRAP_CODE =
    "require \$argv[1]; exit(\\TypePHP\\Lang\\Internal\\Cli\\CommandRunner::run(array_slice(\$argv, 2)));"

internal class TypePhpLspIntegrationProvider : LspIntegrationProvider {
    override fun fileOpened(
        project: Project,
        file: VirtualFile,
        clientStarter: LspIntegrationProvider.LspClientStarter,
    ) {
        if (!TypePhpSettings.getInstance(project).state.enabled) {
            return
        }
        if (file.extension.equals("tphp", ignoreCase = true)) {
            clientStarter.ensureClientStarted(TypePhpLspClientDescriptor(project))
        }
    }

    override fun createWidgetItem(
        lspClient: LspClient,
        currentFile: VirtualFile?,
    ) = LspClientWidgetItem(
        lspClient,
        currentFile,
        TypePhpIconProvider.TPHP_ICON,
        TypePhpSettingsConfigurable::class.java,
    )
}

private class TypePhpLspClientDescriptor(project: Project) :
    ProjectWideLspClientDescriptor(project, "TypePHP") {

    override fun isSupportedFile(file: VirtualFile): Boolean =
        file.extension.equals("tphp", ignoreCase = true)

    override val lspCustomization: LspCustomization = object : LspCustomization() {
        override val formattingCustomizer: LspFormattingCustomizer = object : LspFormattingSupport() {
            override fun shouldFormatThisFileExclusivelyByServer(
                file: VirtualFile,
                ideCanFormatThisFileItself: Boolean,
                serverExplicitlyWantsToFormatThisFile: Boolean,
            ): Boolean = isSupportedFile(file)
        }
    }

    override fun createCommandLine(): GeneralCommandLine {
        val settings = TypePhpSettings.getInstance(project).state
        val extraArgs = buildList {
            if (settings.backendPath.isNotBlank()) {
                add("--backend=${settings.backendPath}")
            }
            if (!settings.autoDownloadBackend) {
                add("--no-auto-install")
            }
        }

        val basePath = project.basePath

        if (basePath != null) {
            val wslPath = WslPath.parseWindowsUncPath(basePath)
            if (wslPath != null) {
                return createWslCommandLine(wslPath, settings, extraArgs)
            }
        }

        val phpExe = resolvePhpExecutable(settings.phpPath)
        val explicitTphp = settings.tphpPath.takeIf { it.isNotBlank() }?.let { Path.of(it) }

        val cmd = when {
            explicitTphp != null && Files.isRegularFile(explicitTphp) -> {
                val lower = explicitTphp.toString().lowercase()
                if (lower.endsWith(".bat") || lower.endsWith(".cmd")) {
                    GeneralCommandLine(listOf(explicitTphp.toString(), "lsp") + extraArgs)
                } else {
                    GeneralCommandLine(listOf(phpExe, explicitTphp.toString(), "lsp") + extraArgs)
                }
            }

            else -> resolveLocalCommandLine(basePath, phpExe, extraArgs)
        }

        if (basePath != null && Files.isDirectory(Path.of(basePath))) {
            cmd.withWorkDirectory(basePath)
        }

        return cmd
    }

    private fun createWslCommandLine(
        wslPath: WslPath,
        settings: TypePhpSettings.State,
        extraArgs: List<String>,
    ): GeneralCommandLine {
        val distro = wslPath.distribution
        val linuxRoot = wslPath.linuxPath.trimEnd('/')
        val phpExe = settings.phpPath.ifBlank { "php" }

        val linuxCandidates = buildList {
            if (settings.tphpPath.isNotBlank()) {
                add(settings.tphpPath)
            }
            add("$linuxRoot/bin/tphp")
            add("$linuxRoot/vendor/bin/tphp")
            val userHome = distro.userHome?.trimEnd('/')
            if (!userHome.isNullOrBlank()) {
                add("$userHome/.local/bin/tphp")
                add("$userHome/.config/composer/vendor/bin/tphp")
                add("$userHome/.composer/vendor/bin/tphp")
            }
        }

        val resolvedScript = linuxCandidates.firstOrNull { candidate ->
            runCatching { File(distro.getWindowsPath(candidate)).isFile }.getOrDefault(false)
        }

        val cmd = if (resolvedScript != null) {
            GeneralCommandLine(listOf(phpExe, resolvedScript, "lsp") + extraArgs)
        } else {
            GeneralCommandLine(listOf("tphp", "lsp") + extraArgs)
        }

        val options = WSLCommandLineOptions().apply {
            remoteWorkingDirectory = linuxRoot
        }
        return distro.patchCommandLine(cmd, project, options)
    }

    private fun resolveLocalCommandLine(
        basePath: String?,
        phpExe: String,
        extraArgs: List<String>,
    ): GeneralCommandLine {
        val localBin = basePath?.let { Path.of(it, "bin", "tphp") }
        if (localBin != null && Files.isRegularFile(localBin)) {
            return GeneralCommandLine(listOf(phpExe, localBin.toString(), "lsp") + extraArgs)
        }

        val vendorAutoload = basePath?.let { Path.of(it, "vendor", "autoload.php") }
        val vendorRunner = basePath?.let {
            Path.of(it, "vendor", "typephp", "lang", "src", "Internal", "Cli", "CommandRunner.php")
        }
        if (
            vendorAutoload != null && vendorRunner != null &&
            Files.isRegularFile(vendorAutoload) && Files.isRegularFile(vendorRunner)
        ) {
            return GeneralCommandLine(
                listOf(phpExe, "-r", LSP_BOOTSTRAP_CODE, "--", vendorAutoload.toString(), "lsp") + extraArgs,
            )
        }

        val vendorBin = basePath?.let { Path.of(it, "vendor", "bin", "tphp") }
        if (vendorBin != null && Files.isRegularFile(vendorBin)) {
            return GeneralCommandLine(listOf(phpExe, vendorBin.toString(), "lsp") + extraArgs)
        }

        for (shim in globalShimCandidates()) {
            if (Files.isRegularFile(shim)) {
                return GeneralCommandLine(listOf(phpExe, shim.toString(), "lsp") + extraArgs)
            }
        }

        return GeneralCommandLine(listOf("tphp", "lsp") + extraArgs)
    }

    private fun resolvePhpExecutable(configured: String): String {
        if (configured.isNotBlank()) {
            return configured
        }

        val onPath = findExecutableInPath(if (SystemInfo.isWindows) "php.exe" else "php")
        if (onPath != null) {
            return onPath
        }

        val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
        val candidates = buildList {
            when {
                SystemInfo.isMac -> {
                    add(Path.of("/opt/homebrew/bin/php"))
                    add(Path.of("/usr/local/bin/php"))
                    if (home != null) {
                        add(Path.of(home, "Library", "Application Support", "Herd", "bin", "php"))
                    }
                }

                SystemInfo.isLinux -> {
                    add(Path.of("/usr/bin/php"))
                    add(Path.of("/usr/local/bin/php"))
                }

                SystemInfo.isWindows -> {
                    if (home != null) {
                        add(Path.of(home, ".config", "herd", "bin", "php.bat"))
                    }
                    add(Path.of("C:\\php\\php.exe"))
                }
            }
        }

        return candidates.firstOrNull { Files.isRegularFile(it) }?.toString() ?: "php"
    }

    private fun findExecutableInPath(binaryName: String): String? {
        val pathEnv = System.getenv("PATH")?.takeIf { it.isNotBlank() } ?: return null
        val names = if (SystemInfo.isWindows) {
            listOf(binaryName, "php.bat", "php.cmd")
        } else {
            listOf(binaryName)
        }

        for (rawDir in pathEnv.split(File.pathSeparator)) {
            val trimmed = rawDir.trim()
            if (trimmed.isEmpty()) {
                continue
            }
            for (name in names) {
                val candidate = runCatching { Path.of(trimmed, name) }.getOrNull() ?: continue
                if (Files.isRegularFile(candidate) && (SystemInfo.isWindows || Files.isExecutable(candidate))) {
                    return candidate.toString()
                }
            }
        }

        return null
    }

    private fun globalShimCandidates(): List<Path> = buildList {
        if (SystemInfo.isWindows) {
            val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
            if (appData != null) {
                add(Path.of(appData, "Composer", "vendor", "bin", "tphp"))
            }
        }
        val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
        if (home != null) {
            add(Path.of(home, ".local", "bin", "tphp"))
            add(Path.of(home, ".config", "composer", "vendor", "bin", "tphp"))
            add(Path.of(home, ".composer", "vendor", "bin", "tphp"))
        }
    }
}

package dev.typephp.phpstorm

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.wsl.WSLCommandLineOptions
import com.intellij.execution.wsl.WslPath
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.api.ProjectWideLspClientDescriptor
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
        if (file.extension.equals("tphp", ignoreCase = true)) {
            clientStarter.ensureClientStarted(TypePhpLspClientDescriptor(project))
        }
    }
}

private class TypePhpLspClientDescriptor(project: Project) :
    ProjectWideLspClientDescriptor(project, "TypePHP") {

    override fun isSupportedFile(file: VirtualFile): Boolean =
        file.extension.equals("tphp", ignoreCase = true)

    override fun createCommandLine(): GeneralCommandLine {
        val basePath = project.basePath

        if (basePath != null) {
            val wslPath = WslPath.parseWindowsUncPath(basePath)
            if (wslPath != null) {
                val distro = wslPath.distribution
                val linuxRoot = wslPath.linuxPath.trimEnd('/')
                val linuxCandidates = listOf(
                    "$linuxRoot/bin/tphp",
                    "$linuxRoot/vendor/bin/tphp",
                )
                val resolvedScript = linuxCandidates.firstOrNull { candidate ->
                    File(distro.getWindowsPath(candidate)).isFile
                }

                val cmd = if (resolvedScript != null) {
                    GeneralCommandLine("php", resolvedScript, "lsp")
                } else {
                    GeneralCommandLine("tphp", "lsp")
                }

                val options = WSLCommandLineOptions().apply {
                    remoteWorkingDirectory = linuxRoot
                }
                return distro.patchCommandLine(cmd, project, options)
            }
        }

        val localBin = basePath?.let { Path.of(it, "bin", "tphp") }
        val vendorAutoload = basePath?.let { Path.of(it, "vendor", "autoload.php") }
        val vendorRunner = basePath?.let {
            Path.of(it, "vendor", "typephp", "lang", "src", "Internal", "Cli", "CommandRunner.php")
        }
        val vendorBin = basePath?.let { Path.of(it, "vendor", "bin", "tphp") }
        val homeShim = System.getProperty("user.home")
            ?.takeIf { it.isNotBlank() }
            ?.let { Path.of(it, ".local", "bin", "tphp") }

        val cmd = when {
            localBin != null && Files.isRegularFile(localBin) ->
                GeneralCommandLine("php", localBin.toString(), "lsp")

            vendorAutoload != null && vendorRunner != null &&
                Files.isRegularFile(vendorAutoload) && Files.isRegularFile(vendorRunner) ->
                GeneralCommandLine(
                    "php",
                    "-r",
                    LSP_BOOTSTRAP_CODE,
                    "--",
                    vendorAutoload.toString(),
                    "lsp",
                )

            vendorBin != null && Files.isRegularFile(vendorBin) ->
                GeneralCommandLine("php", vendorBin.toString(), "lsp")

            homeShim != null && Files.isRegularFile(homeShim) ->
                GeneralCommandLine("php", homeShim.toString(), "lsp")

            else ->
                GeneralCommandLine("tphp", "lsp")
        }

        if (basePath != null && Files.isDirectory(Path.of(basePath))) {
            cmd.withWorkDirectory(basePath)
        }

        return cmd
    }
}

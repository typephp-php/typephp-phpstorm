package dev.typephp.phpstorm

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.wsl.WSLCommandLineOptions
import com.intellij.execution.wsl.WslPath
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspServerSupportProvider
import com.intellij.platform.lsp.api.ProjectWideLspServerDescriptor
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

internal class TypePhpLspServerSupportProvider : LspServerSupportProvider {
    override fun fileOpened(
        project: Project,
        file: VirtualFile,
        serverStarter: LspServerSupportProvider.LspServerStarter,
    ) {
        if (file.extension.equals("tphp", ignoreCase = true)) {
            serverStarter.ensureServerStarted(TypePhpLspServerDescriptor(project))
        }
    }
}

private class TypePhpLspServerDescriptor(project: Project) :
    ProjectWideLspServerDescriptor(project, "TypePHP") {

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

        val localCandidates = buildList {
            if (basePath != null) {
                add(Path.of(basePath, "bin", "tphp"))
                add(Path.of(basePath, "vendor", "bin", "tphp"))
            }
            val home = System.getProperty("user.home")
            if (!home.isNullOrBlank()) {
                add(Path.of(home, ".local", "bin", "tphp"))
            }
        }

        val script = localCandidates.firstOrNull { Files.isRegularFile(it) }
        val cmd = if (script != null) {
            GeneralCommandLine("php", script.toString(), "lsp")
        } else {
            GeneralCommandLine("tphp", "lsp")
        }

        if (basePath != null && Files.isDirectory(Path.of(basePath))) {
            cmd.withWorkDirectory(basePath)
        }

        return cmd
    }
}

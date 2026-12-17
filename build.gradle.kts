plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.1.20"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        phpstorm("2025.2")
        bundledPlugin("org.jetbrains.plugins.textmate")
    }
}

kotlin {
    jvmToolchain(21)
}

intellijPlatform {
    buildSearchableOptions = false
    instrumentCode = false

    pluginConfiguration {
        id = "dev.typephp.phpstorm"
        name = "TypePHP (.tphp)"
        version = providers.gradleProperty("pluginVersion")
        description = """
            Syntax highlighting, structural linting, and LSP autocompletion (including generics)
            for TypePHP (.tphp) files powered by <code>tphp lsp</code> and <code>phpantom_lsp</code>.
        """.trimIndent()

        vendor {
            name = "Reymart Calicdan"
            url = "https://github.com/typephp-php"
        }

        ideaVersion {
            sinceBuild = "252"
            untilBuild = provider { null }
        }
    }
}

tasks {
    prepareSandbox {
        from(layout.projectDirectory.dir("textmate")) {
            into("${intellijPlatform.projectName.get()}/textmate")
        }
    }
}

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.3.20"
    id("org.jetbrains.intellij.platform") version "2.10.5"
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
        phpstorm("2026.1.4")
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
        id = "dev.typephp.lang"
        name = "TypePHP (.tphp)"
        version = providers.gradleProperty("pluginVersion")
        description = """
            <p>Language support for <b>TypePHP (<code>.tphp</code>)</b> — a typed PHP superset with generics,
            refinements, array shapes, arrow callables, typestates, and scoped type aliases.</p>
            <h3>Features</h3>
            <ul>
              <li>Full <code>.tphp</code> TextMate syntax highlighting and custom file icon</li>
              <li>Native IntelliJ Platform LSP integration powered by <code>tphp lsp</code> and <code>phpantom_lsp</code> (auto-downloaded on first use)</li>
              <li>Generic member completion, completion inside <code>&lt;...&gt;</code>, hover, and go-to-definition across <code>.tphp</code> and <code>.php</code> files</li>
              <li>Instant syntax, missing-argument, and undefined-symbol diagnostics with zero static type-inference false positives</li>
            </ul>
            <h3>Requirements</h3>
            <ul>
              <li>PHP 8.2+</li>
              <li><code>typephp/lang</code> installed via Composer (<code>composer require typephp/lang</code>) or global <code>tphp</code></li>
            </ul>
        """.trimIndent()
        changeNotes = """
            <ul>
              <li>Migrated to the IntelliJ Platform 2026.1.4+ <code>LspIntegrationProvider</code> / <code>ProjectWideLspClientDescriptor</code> API.</li>
              <li>Removed internal <code>PluginManagerCore.getPlugin</code> usage for full 2026.2+ / 2026.3+ compatibility.</li>
            </ul>
        """.trimIndent()

        vendor {
            name = "Reymart Calicdan"
            email = "reymart.calicdan06@gmail.com"
            url = "https://github.com/typephp-php/typephp-phpstorm"
        }

        ideaVersion {
            sinceBuild = "261.26222"
            untilBuild = provider { null }
        }
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
}

tasks {
    prepareSandbox {
        from(layout.projectDirectory.dir("textmate")) {
            into("${intellijPlatform.projectName.get()}/textmate")
        }
    }
}

buildscript {
    dependencies {
        // Official AGP built-in Kotlin upgrade mechanism; no kotlin.android plugin.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")
    }
}
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
val pythonExecutable = providers.gradleProperty("pythonExecutable").orElse(
    if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "python" else "python3"
)
val validateTemplates by tasks.registering(Exec::class) {
    group = "verification"
    description = "Validate templates, inventory, geometry and malformed-content rejection."
    workingDir(rootDir)
    commandLine(pythonExecutable.get(), "tools/validate_templates.py", "--self-test")
    inputs.dir("app/src/main/assets/packs")
    inputs.dir("schema")
    inputs.file("tools/validate_templates.py")
}

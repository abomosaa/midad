plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.example.midad"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.example.midad"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Both languages must remain available without Play/network downloads.
    bundle { language { enableSplit = false } }
    signingConfigs.getByName("debug") {
        // Evaluation builds only. The source bundle preserves this standard debug key.
        storeFile = rootProject.file("dev-signing/midad-debug.keystore")
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging.resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}
kotlin { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
tasks.named("preBuild") { dependsOn(rootProject.tasks.named("validateTemplates")) }

// A Git checkout does not contain the ignored evaluation key. Source bundles do.
// Missing keys are generated locally; an existing key is never replaced.
val evaluationDebugKey = rootProject.file("dev-signing/midad-debug.keystore")
val keytoolName = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "keytool.exe" else "keytool"
val ensureEvaluationDebugKey by tasks.registering(Exec::class) {
    group = "build setup"
    description = "Create a missing evaluation-only debug signing key without replacing an existing key."
    outputs.file(evaluationDebugKey)
    onlyIf { !evaluationDebugKey.exists() }
    doFirst { evaluationDebugKey.parentFile.mkdirs() }
    commandLine(
        file("${System.getProperty("java.home")}/bin/$keytoolName").absolutePath,
        "-genkeypair", "-v", "-keystore", evaluationDebugKey.absolutePath,
        "-storepass", "android", "-alias", "androiddebugkey", "-keypass", "android",
        "-keyalg", "RSA", "-keysize", "2048", "-validity", "36500",
        "-dname", "CN=Android Debug,O=Android,C=US", "-noprompt"
    )
}
tasks.matching { it.name == "preDebugBuild" || it.name.startsWith("validateSigningDebug") }
    .configureEach { dependsOn(ensureEvaluationDebugKey) }

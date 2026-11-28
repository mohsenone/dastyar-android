import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val tinyAvaAssetDir = layout.buildDirectory.dir("generated/tinyava-assets")

val fetchTinyAvaModels = tasks.register("fetchTinyAvaModels") {
    val pins = layout.projectDirectory.file("src/main/java/app/dastyar/agent/voice/tinyava/TinyAvaModels.kt")
    inputs.file(pins)
    outputs.dir(tinyAvaAssetDir)
    doLast {
        val text = pins.asFile.readText()
        fun constant(name: String): String {
            val match = Regex("""const val $name = "([^"]+)"""").find(text)
                ?: throw GradleException("TinyAvaModels.$name is missing")
            return match.groupValues[1]
        }
        val modelCommit = constant("MODEL_COMMIT")
        val spaceCommit = constant("SPACE_COMMIT")
        val specRe = Regex(
            """val \w+ = Spec\(\s*name = "([^"]+)",\s*size = ([0-9_]+)L,\s*sha256 = "([0-9a-fA-F]+)",\s*url = "([^"]+)"""",
        )
        val specs = specRe.findAll(text).map { match ->
            val url = match.groupValues[4]
                .replace("\$MODEL_COMMIT", modelCommit)
                .replace("\$SPACE_COMMIT", spaceCommit)
            TinyFetch(
                name = match.groupValues[1],
                size = match.groupValues[2].replace("_", "").toLong(),
                sha256 = match.groupValues[3].lowercase(),
                url = url,
            )
        }.toList()
        if (specs.size != 5) throw GradleException("expected 5 tiny-ava files in TinyAvaModels.kt, found ${specs.size}")
        val cache = rootProject.file("build-cache/tts-models")
        cache.mkdirs()
        val destRoot = tinyAvaAssetDir.get().asFile.resolve("tinyava")
        destRoot.mkdirs()
        specs.forEach { spec ->
            val cached = cache.resolve(spec.name)
            if (!tinyVerified(cached, spec.size, spec.sha256)) {
                tinyDownload(spec, cached)
            }
            val dest = destRoot.resolve(spec.name)
            if (!tinyVerified(dest, spec.size, spec.sha256)) {
                cached.copyTo(dest, overwrite = true)
            }
            if (!tinyVerified(dest, spec.size, spec.sha256)) {
                dest.delete()
                throw GradleException("tiny-ava copy failed checksum: ${spec.name}")
            }
            logger.lifecycle("tiny-ava ok ${spec.name} ${spec.size} ${spec.sha256}")
        }
    }
}

android {
    namespace = "app.dastyar.agent.voice"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = false
    }
    sourceSets.named("main") {
        assets.srcDir(tinyAvaAssetDir)
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

tasks.configureEach {
    if (name == "preBuild" || name.contains("Assets")) {
        dependsOn(fetchTinyAvaModels)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.hilt.android)
    implementation(libs.onnxruntime.android)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.json)
}

private data class TinyFetch(val name: String, val size: Long, val sha256: String, val url: String)

private fun tinyVerified(file: java.io.File, size: Long, sha256: String): Boolean {
    if (!file.isFile || file.length() != size) return false
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(1024 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (n > 0) digest.update(buf, 0, n)
        }
    }
    val hex = digest.digest().joinToString("") { "%02x".format(it) }
    return hex.equals(sha256, ignoreCase = true)
}

private fun tinyDownload(spec: TinyFetch, dest: java.io.File) {
    val part = dest.parentFile.resolve(spec.name + ".part")
    part.delete()
    val command = listOf(
        "curl",
        "--fail",
        "--location",
        "--retry",
        "5",
        "--retry-all-errors",
        "--retry-delay",
        "2",
        "--connect-timeout",
        "20",
        "--max-time",
        "600",
        "-A",
        "dastyar-build",
        "-o",
        part.absolutePath,
        spec.url,
    )
    val process = ProcessBuilder(command)
        .redirectErrorStream(true)
        .start()
    val log = process.inputStream.bufferedReader().readText()
    val code = process.waitFor()
    if (code != 0) {
        part.delete()
        throw GradleException("tiny-ava download failed for ${spec.name} (curl $code). $log")
    }
    if (!tinyVerified(part, spec.size, spec.sha256)) {
        val actual = if (part.isFile) part.length() else -1L
        part.delete()
        throw GradleException("tiny-ava checksum mismatch for ${spec.name} (size $actual, expected ${spec.size})")
    }
    if (dest.exists()) dest.delete()
    if (!part.renameTo(dest)) {
        part.copyTo(dest, overwrite = true)
        part.delete()
    }
    if (!tinyVerified(dest, spec.size, spec.sha256)) {
        throw GradleException("tiny-ava cache is not valid after download: ${spec.name}")
    }
}

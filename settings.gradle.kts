pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}


dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "Upgrading Self"

include(":app")

// CI diagnostics: surface the real Gradle failure as a GitHub annotation
// (step logs are not visible without sign-in). Remove once APK builds.
gradle.buildFinished {
    val f = failure
    if (f != null) {
        val chain = generateSequence(f) { it.cause }.take(6)
            .joinToString(" <- ") { it.toString() }
        val msg = chain.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A").take(1800)
        println("::error title=GradleFailure::$msg")
    }
}
gradle.settingsEvaluated {
    val sdk = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT") ?: "none"
    val platforms = try {
        java.io.File(sdk, "platforms").list()?.sorted()?.joinToString(",") ?: "no-platforms-dir"
    } catch (e: Exception) { "err:" + e.message }
    println("::notice title=CIEnv::ANDROID_HOME=$sdk platforms=$platforms java=" + System.getProperty("java.version"))
}

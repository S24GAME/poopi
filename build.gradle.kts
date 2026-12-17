// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.android) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.kotlin.serialization) apply false
}

// TEMP DIAGNOSTIC: surface build errors as GitHub annotations (remove after fix)
try {
    val lm = (gradle as org.gradle.api.internal.GradleInternal).services.get(org.gradle.internal.logging.LoggingManagerInternal::class.java)
    lm.addOutputEventListener(object : org.gradle.internal.logging.events.OutputEventListener {
        override fun onOutput(event: org.gradle.internal.logging.events.OutputEvent) {
            val msg = (event as? org.gradle.internal.logging.events.LogEvent)?.message ?: return
            if (msg.contains("e: ") || msg.contains("error:") || msg.contains("FAILURE") || msg.contains("What went wrong") || msg.contains("Could not") || msg.contains("Unresolved") || msg.contains("Compilation error")) {
                println("::error::DIAG " + msg.replace("\n", " | ").take(900))
            }
        }
    })
} catch (e: Exception) {
    println("::error::DIAG listener failed: " + e.message)
}
gradle.buildFinished {
    failure?.let { f ->
        var c: Throwable? = f
        var depth = 0
        while (c != null && depth < 8) {
            println("::error::DIAGFAIL " + c.javaClass.simpleName + ": " + (c.message ?: "").replace("\n", " | ").take(900))
            c = c.cause; depth++
        }
    }
}

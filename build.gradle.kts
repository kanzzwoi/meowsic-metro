plugins {
    alias(libs.plugins.hilt) apply (false)
    alias(libs.plugins.kotlin.ksp) apply (false)
    alias(libs.plugins.kotlin.serialization) apply false
}

buildscript {
    repositories {
        google()
        mavenCentral()
        maven { setUrl("https://jitpack.io") }
        maven { setUrl("https://maven.aliyun.com/repository/public") }
    }
    dependencies {
        classpath(libs.gradle)
        classpath(kotlin("gradle-plugin", libs.versions.kotlin.get()))
    }
}

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

subprojects {
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        compilerOptions {
            if (project.findProperty("enableComposeCompilerReports") == "true") {
                arrayOf("reports", "metrics").forEach {
                    freeCompilerArgs.add("-P")
                    freeCompilerArgs.add("plugin:androidx.compose.compiler.plugins.kotlin:${it}Destination=${project.layout.buildDirectory}/compose_metrics")
                }
            }
        }
    }
}

// innertubex v0.14.0 ships Kotlin metadata 2.5.0, but Dagger/Hilt 2.60.1
// depends on kotlin-metadata-jvm 2.3.21, whose reader only supports up to
// 2.4.0, so hiltJavaCompile fails with "Provided Metadata instance has
// version 2.5.0". Force the newer reader on every configuration,
// including the ksp/annotationProcessor classpaths Hilt runs on.
subprojects {
    configurations.all {
        resolutionStrategy {
            eachDependency {
                if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
                    useVersion("2.5.0")
                    because("innertubex v0.14.0 metadata is 2.5.0; Dagger's bundled reader only supports up to 2.4.0")
                }
            }
        }
    }
}

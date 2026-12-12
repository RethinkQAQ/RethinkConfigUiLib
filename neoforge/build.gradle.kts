import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.artifacts.ModuleDependency
import org.gradle.jvm.tasks.Jar

plugins {
    id("multiloader-loader")
    id("net.neoforged.moddev") version "2.0.150"
}

configureMixinSupport(MixinTarget.NEOFORGE)
val convertedAccess = configureAccessConversion()

mixin {
    add(sourceSets["main"], "${commonMod.id}.refmap.json")
    config("${commonMod.id}.mixins.json")
    config("${commonMod.id}.neoforge.mixins.json")
}

val snakeYaml = "org.snakeyaml:snakeyaml-engine:${providers.gradleProperty("rcui.snakeyaml_engine_version").get()}"
val snakeYamlBundle = configurations.detachedConfiguration(project.dependencies.create(snakeYaml))

dependencies {
    implementation(project(":core"))
    implementation(project(":config")) {
        (this as ModuleDependency).exclude(mapOf("group" to "org.snakeyaml", "module" to "snakeyaml-engine"))
    }
    compileOnly(snakeYaml)
    runtimeOnly(files({ snakeYamlBundle.files }))
}

// ModDev loads the registered source set directly during development rather than
// the finished jar. Make core part of that output as well as the final artifact.
val coreClasses = project(":core").layout.buildDirectory.dir("classes/java/main")
val configClasses = project(":config").layout.buildDirectory.dir("classes/java/main")
val configResources = project(":config").layout.buildDirectory.dir("resources/main")
sourceSets.named("main") {
    output.dir(coreClasses)
    output.dir(configClasses)
    output.dir(configResources)
}
tasks.named("classes") {
    dependsOn(":core:classes", ":config:classes", ":config:processResources")
}
tasks.named<Jar>("sourcesJar") {
    from(project(":core").file("src/main/java"))
    from(project(":config").file("src/main/java"))
}

tasks.named<Jar>("jar") {
    from(configClasses)
    from(configResources)
    from({ snakeYamlBundle.files.map { zipTree(it) } }) {
        exclude("META-INF/MANIFEST.MF", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
    }
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE
}

afterEvaluate {
    publishing.publications.named<MavenPublication>("mavenJava") {
        artifactId = "${providers.gradleProperty("rcui.artifact_base").get()}-neoforge"
        version = "${commonMod.mc}-${commonMod.version}"
    }
}

val prepareReleaseJar = tasks.register("prepareReleaseJar") {
    group = "build"
    description = "Copies the selected neoforge production JAR to the public release name."
    dependsOn("build")
    doLast {
        val libs = layout.buildDirectory.dir("libs").get().asFile
        val candidates = libs.listFiles().orEmpty().filter { file ->
            file.extension == "jar" && file.name != "rethink-config-ui-lib-${commonMod.mc}-neoforge.jar" &&
                !file.name.contains("sources") && !file.name.contains("javadoc") &&
                !file.name.contains("dev") && !file.name.contains("slim")
        }.sortedByDescending { it.lastModified() }
        val selected = candidates.firstOrNull() ?: error("No neoforge production JAR found in ${libs.path}")
        selected.copyTo(libs.resolve("rethink-config-ui-lib-${commonMod.mc}-neoforge.jar"), overwrite = true)
    }
}

neoForge {
    version = commonMod.dep("neoforge")
    accessTransformers.from(convertedAccess.flatMap { it.output })
    if (!commonMod.unobfuscated && !providers.gradleProperty("skipOptionalDependencies").isPresent) {
        commonMod.depOrNull("parchment")?.let { parchmentVersion ->
            parchment {
                minecraftVersion = commonMod.mc
                mappingsVersion = parchmentVersion
            }
        }
    }
    runs {
        if (providers.gradleProperty("run.client").map { it.toBoolean() }.orElse(true).get()) {
            register("client") {
                client()
                ideName = "NeoForge Client ${commonMod.mc}"
                disableIdeRun()
                jvmArgument("-Drethink_config_ui_lib_example=true")
            }
        }
        if (providers.gradleProperty("run.server").map { it.toBoolean() }.orElse(true).get()) {
            register("server") {
                server()
                ideName = "NeoForge Server ${commonMod.mc}"
                disableIdeRun()
            }
        }
    }
    mods {
        register(commonMod.id) { sourceSet(sourceSets.main.get()) }
    }
}

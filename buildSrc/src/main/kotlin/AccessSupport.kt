import com.rethinkqaq.gradle.aw2at.AccessWidenerConverter
import org.gradle.api.Project
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.named
import org.gradle.language.jvm.tasks.ProcessResources

private val accessFormat = Attribute.of("com.rethinkqaq.access-format", String::class.java)

/**
 * Resolves the selected AW through a cacheable artifact transform. The result
 * can be shared by ForgeGradle's AT transform and final resource processing.
 */
fun Project.resolveAccessTransformer(
    accessWidener: java.io.File,
    namespace: String
): org.gradle.api.file.FileCollection {
    check(accessWidener.isFile) { "Missing Access Widener: $accessWidener" }

    dependencies.artifactTypes.maybeCreate("accesswidener").attributes
        .attribute(accessFormat, "access-widener")
    dependencies.registerTransform(AccessWidenerAtTransform::class.java) {
        from.attribute(accessFormat, "access-widener")
        to.attribute(accessFormat, "access-transformer")
        parameters.namespace.set(namespace)
    }

    val input = configurations.create("accessWidenerToAccessTransformer") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }
    dependencies.add(input.name, files(accessWidener))
    return input.incoming.artifactView {
        attributes.attribute(accessFormat, "access-transformer")
    }.files
}

abstract class ConvertAccessWidenerToAt : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val accessWidener: RegularFileProperty

    @get:Input
    abstract val namespace: Property<String>

    @get:OutputFile
    abstract val output: RegularFileProperty

    @TaskAction
    fun convert() {
        AccessWidenerConverter.convert(
            accessWidener.get().asFile,
            output.get().asFile,
            namespace.get()
        )
    }
}

/** Task-backed variant used by ModDevGradle for compile-time AT and packaging. */
fun Project.configureAccessConversion(): TaskProvider<ConvertAccessWidenerToAt> {
    val accessWidener = rootProject.file(
        "common/src/main/resources/accesswideners/${commonMod.mc}-${commonMod.id}.accesswidener"
    )
    val task = tasks.register<ConvertAccessWidenerToAt>("convertAccessWidenerToAt") {
        this.accessWidener.set(accessWidener)
        namespace.set(if (commonMod.unobfuscated) "official" else "named")
        output.set(layout.buildDirectory.file("generated/access-transformer/META-INF/accesstransformer.cfg"))
    }
    tasks.named<ProcessResources>("processResources") {
        from(task.flatMap { it.output }) { into("META-INF") }
    }
    return task
}

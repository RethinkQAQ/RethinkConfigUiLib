import com.rethinkqaq.gradle.aw2at.AccessWidenerConverter
import org.gradle.api.artifacts.transform.CacheableTransform
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity

@CacheableTransform
abstract class AccessWidenerAtTransform : TransformAction<AccessWidenerAtTransform.Parameters> {
    interface Parameters : TransformParameters {
        @get:Input
        val namespace: Property<String>
    }

    @get:InputArtifact
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val inputArtifact: Provider<FileSystemLocation>

    override fun transform(outputs: TransformOutputs) {
        AccessWidenerConverter.convert(
            inputArtifact.get().asFile,
            outputs.file("accesstransformer.cfg"),
            parameters.namespace.get()
        )
    }
}

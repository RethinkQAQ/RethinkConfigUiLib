package com.rethinkqaq.gradle.aw2at

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccessWidenerConverterTest {
    @Rule
    @JvmField
    val temporaryFolder = TemporaryFolder()

    @Test
    fun convertsAccessKindsAndPreservesNamesAndDescriptors() {
        val result = convert(
            """accessWidener v2 official
                |accessible class com/example/Visible
                |extendable class com/example/Extensible
                |mutable field com/example/Thing count I
                |accessible field com/example/Thing label Ljava/lang/String;
                |accessible method com/example/Thing update (Ljava/lang/String;[I)V
                |transitive-accessible method com/example/Child inherited (I)Ljava/lang/Object;
            """.trimMargin()
        )

        val lines = result.readLines().toSet()
        assertTrue("public com.example.Visible" in lines)
        assertTrue("default-f com.example.Extensible" in lines)
        assertTrue("default-f com.example.Thing count" in lines)
        assertTrue("public com.example.Thing label" in lines)
        assertTrue("public com.example.Thing update(Ljava/lang/String;[I)V" in lines)
        assertTrue("public com.example.Child inherited(I)Ljava/lang/Object;" in lines)
        assertFalse(lines.any { "official" in it || "named" in it })
    }

    @Test
    fun acceptsNamedNamespaceWithoutRenamingEntries() {
        val result = convert(
            """accessWidener v2 named
                |accessible method net/minecraft/client/gui/GuiGraphics fill (II)V
            """.trimMargin(),
            "named"
        )

        assertTrue("public net.minecraft.client.gui.GuiGraphics fill(II)V" in result.readLines())
    }

    @Test
    fun headerOnlyWidenerProducesAnEmptyAt() {
        val result = convert("accessWidener v2 official\n")

        assertTrue(result.isFile)
        assertEquals("", result.readText())
    }

    @Test
    fun rejectsNamespaceMismatch() {
        val source = sourceFile("accessWidener v2 intermediary\n")
        val output = temporaryFolder.newFile("mismatch.cfg")

        val error = org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            AccessWidenerConverter.convert(source, output, "official")
        }

        assertTrue(error.message.orEmpty().contains("intermediary"))
        assertFalse(output.exists() && output.length() > 0)
    }

    @Test
    fun rejectsInvalidAwRules() {
        val source = sourceFile("accessWidener v2 named\nmutable class com/example/Invalid\n")
        val output = temporaryFolder.newFile("invalid.cfg")

        org.junit.Assert.assertThrows(AwProcessingException::class.java) {
            AccessWidenerConverter.convert(source, output, "named")
        }
    }

    @Test
    fun rejectsTransitiveRulesInV1() {
        val source = sourceFile(
            "accessWidener v1 named\ntransitive-accessible class com/example/Invalid\n"
        )
        val output = temporaryFolder.newFile("v1.cfg")

        org.junit.Assert.assertThrows(AwProcessingException::class.java) {
            AccessWidenerConverter.convert(source, output, "named")
        }
    }

    private fun convert(contents: String, namespace: String = "official"): File {
        val source = sourceFile(contents)
        val output = temporaryFolder.newFile("result-${temporaryFolder.root.listFiles().size}.cfg")
        AccessWidenerConverter.convert(source, output, namespace)
        return output
    }

    private fun sourceFile(contents: String): File =
        temporaryFolder.newFile("input-${temporaryFolder.root.listFiles().size}.accesswidener")
            .apply { writeText(contents) }
}

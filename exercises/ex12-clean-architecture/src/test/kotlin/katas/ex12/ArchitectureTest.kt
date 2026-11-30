package katas.ex12

// GIVEN: do not change. Reads the import lines of each layer and fails when one points the wrong way.
// In a big project the same job is done by Gradle modules or tools like Konsist or ArchUnit.

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class ArchitectureTest {
    private val root = File("src/main/kotlin/katas/ex12")

    private fun importsIn(layer: String): List<Pair<String, String>> =
        root.resolve(layer).walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
            file.readLines().filter { it.startsWith("import ") }.map { file.name to it.removePrefix("import ").trim() }
        }.toList()

    private fun assertNoImports(layer: String, vararg forbidden: String) {
        assertTrue(root.resolve(layer).isDirectory, "Missing directory $layer (run the tests from the module directory)")
        val violations = importsIn(layer).filter { (_, imp) -> forbidden.any { imp.startsWith(it) } }
        assertTrue(violations.isEmpty(), "Layer '$layer' breaks the dependency rule:\n" + violations.joinToString("\n") { "  ${it.first}: import ${it.second}" })
    }

    @Test fun `domain imports nothing from data, presentation, Android or network libraries`() = assertNoImports(
        "domain", "katas.ex12.data", "katas.ex12.presentation", "android", "androidx", "retrofit2", "okhttp3", "java.net", "kotlinx.serialization",
    )

    @Test fun `presentation imports nothing from data`() = assertNoImports("presentation", "katas.ex12.data")

    @Test fun `data imports nothing from presentation`() = assertNoImports("data", "katas.ex12.presentation")
}

package dev.hridaya.kubenexus

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the modules' layering honest. The domain and core modules are plain Kotlin, so the
 * compiler already stops them depending on Android or the data layer; the app module has to
 * depend on :data for dependency injection, so its imports are checked here instead.
 */
class ArchitectureTest {

    private data class Import(val from: String, val to: String, val text: String)

    /** The composition root, which starts the data layer and so may name it. */
    private val compositionRoot = "KubeNexusApp.kt"

    @Test
    fun `the UI never reaches into the data layer`() {
        val reached = importsOf("app", "dev.hridaya.kubenexus")
            .filter { it.to == "data" && !it.text.startsWith(compositionRoot) }
        assertEquals(emptyList<String>(), reached.map { it.text })
    }

    /**
     * Everything else goes through a use case, even one that does nothing but pass the call on.
     * Whatever :data binds for :domain counts as a repository.
     */
    @Test
    fun `only use cases call repositories`() {
        val app = filesOf("app")
        val domain = filesOf("domain")
        val (modules, data) = filesOf("data").partition { "import org.koin.dsl.module" in it.readText() }

        val bound = modules.flatMap { namesIn(it) }
        val repositories = domain.flatMap { Regex("interface (\\w+)").findAll(it.readText()) }
            .map { it.groupValues[1] }
            .filter { it in bound || it.endsWith("Repository") }
        assertTrue("no repositories found", repositories.isNotEmpty())

        val callers = (app + data + domain.filterNot { it.name.endsWith("UseCase.kt") })
            .flatMap { file ->
                val own = file.nameWithoutExtension.removeSuffix("Impl")
                (namesIn(file).intersect(repositories) - own).map { "${file.name} uses $it" }
            }
        assertEquals("call it from a use case in :domain", emptyList<String>(), callers)
    }

    @Test
    fun `feature packages do not depend on each other in a circle`() {
        val circular = listOf("app" to "presentation", "domain" to "domain", "data" to "data")
            .flatMap { (module, layer) -> circular(importsOf(module, "dev.hridaya.kubenexus.$layer")) }
        assertEquals(emptyList<String>(), circular.map { it.text })
    }

    /** What is left once every import from or to a package that is in no circle is dropped. */
    private fun circular(imports: List<Import>): List<Import> {
        val left = imports.filter { import ->
            imports.any { it.from == import.to } && imports.any { it.to == import.from }
        }
        return if (left.size == imports.size) left else circular(left)
    }

    /** The imports of a [module] between the packages directly under [root]. */
    private fun importsOf(module: String, root: String): List<Import> {
        val sources = sourcesOf(module, root)
        return filesOf(module, root).flatMap { file ->
            val from = file.relativeTo(sources).path.substringBefore('/')
            file.readLines().filter { it.startsWith("import $root.") }.map {
                val name = it.removePrefix("import $root.")
                Import(from, to = name.substringBefore('.'), text = "${file.relativeTo(sources)}: $name")
            }.filter { it.from != it.to }
        }
    }

    /** The names in the code of [file], not in its comments. An implementation goes by its interface. */
    private fun namesIn(file: File): Set<String> = file.readLines()
        .filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("/") }
        .joinToString(" ").split(Regex("\\W+"))
        .map { it.removeSuffix("Impl") }
        .toSet()

    private fun filesOf(module: String, root: String = "dev.hridaya.kubenexus"): List<File> =
        sourcesOf(module, root).walkTopDown().filter { it.extension == "kt" }.toList()

    private fun sourcesOf(module: String, root: String): File {
        // Unit tests run with the module directory as the working directory.
        val sources = File("../$module/src/main/java/${root.replace('.', '/')}")
        assertTrue("sources not found at ${sources.absolutePath}", sources.isDirectory)
        return sources
    }
}

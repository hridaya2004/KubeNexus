package dev.hridaya.kubenexus

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test

/** The naming rules that depend on what a declaration is for. detekt checks how a name is spelled. */
class NamingTest {

    private val scope = Konsist.scopeFromProject()
    private val production = scope.slice { "/src/main/" in it.path }
    private val tests = scope.slice { "/src/test/" in it.path }

    private val classes = production.classes()
    private val interfaces = production.interfaces()
    private val typesWithSupertypes = classes + interfaces

    @Test
    fun `use cases are a verb phrase ending in UseCase and a lone function is the invoke operator`() {
        val useCases = classes.withNameEndingWith("UseCase")
        useCases.assertTrue { useCase ->
            useCase.residesInPackage("..domain..") &&
                VERBS.any { useCase.name.startsWith(it) } &&
                useCase.functions(includeNested = false)
                    .filter { it.hasPublicOrDefaultModifier }
                    .let { it.size > 1 || (it.single().name == "invoke" && it.single().hasOperatorModifier) }
        }
        classes.filter { type -> type.residesInPackage("..domain..") && type.hasFunction { it.name == "invoke" } }
            .assertTrue { it.hasNameEndingWith("UseCase") }
    }

    @Test
    fun `repositories are interfaces in the domain layer and Impl classes in the data layer`() {
        interfaces.withNameEndingWith("Repository").assertTrue { it.residesInPackage("..domain..") }
        classes.withNameEndingWith("Repository").assertFalse { true }
        classes.withNameEndingWith("RepositoryImpl").assertTrue { it.residesInPackage("..data..") }
    }

    @Test
    fun `an Impl class is named after the interface it implements`() {
        classes.withNameEndingWith("Impl").assertTrue { type ->
            type.hasParentWithName(type.name.removeSuffix("Impl"))
        }
    }

    @Test
    fun `view models and only view models end in ViewModel`() {
        classes.filter { it.hasParentWithName("ViewModel") || it.hasAnnotationWithName("HiltViewModel") }
            .assertTrue { it.hasNameEndingWith("ViewModel") }
        classes.withNameEndingWith("ViewModel").assertTrue { it.hasParentWithName("ViewModel") }
    }

    /** One vocabulary for what a screen shows, what it is asked to do and what it does once. */
    @Test
    fun `screen contracts are named UiState, UiAction or UiEffect`() {
        val contracts = typesWithSupertypes.filter { it.residesInPackage("..presentation..") }
        contracts.filter { "Ui" in it.name && it.name != "UiText" }.assertTrue {
            it.name.endsWith("UiState") || it.name.endsWith("UiAction") || it.name.endsWith("UiEffect")
        }
        interfaces.filter { it.name.endsWith("UiAction") || it.name.endsWith("UiEffect") }
            .assertTrue { it.hasSealedModifier }
    }

    @Test
    fun `Room, Hilt and JSON types carry their role as a suffix`() {
        typesWithSupertypes.filter { it.hasAnnotationWithName("Dao") }.assertTrue { it.name.endsWith("Dao") }
        classes.filter { it.hasAnnotationWithName("Entity") }.assertTrue {
            it.hasNameEndingWith("Entity") && it.residesInPackage("..entity..")
        }
        classes.filter { it.hasAnnotationWithName("Database") }.assertTrue { it.hasNameEndingWith("Database") }
        (typesWithSupertypes + production.objects()).filter { it.hasAnnotationWithName("Module") }
            .assertTrue { it.name.endsWith("Module") }
        classes.filter { it.residesInPackage("..remote.dto..") }.assertTrue { it.hasNameEndingWith("Dto") }
    }

    @Test
    fun `composables that emit UI are nouns in PascalCase and those that return a value are not`() {
        production.functions().filter { it.hasAnnotationWithName("Composable") && !it.hasOverrideModifier }
            .assertTrue { it.name.first().isUpperCase() == !it.hasReturnType() }
    }

    @Test
    fun `previews are private and end in Preview`() {
        production.functions()
            .filter { function -> function.hasAnnotation { it.name.startsWith("Preview") } }
            .assertTrue { it.hasPrivateModifier && it.hasNameEndingWith("Preview") }
    }

    @Test
    fun `test classes end in Test and tests are sentences in backticks`() {
        val testFunctions = tests.functions(includeNested = true).filter { it.hasAnnotationWithName("Test") }
        testFunctions.assertTrue { ' ' in it.name.trim('`') }
        tests.classes().filter { type -> type.hasFunction { it.hasAnnotationWithName("Test") } }
            .assertTrue { it.hasNameEndingWith("Test") }
    }

    private companion object {
        val VERBS = listOf(
            "Add", "Check", "Clear", "Create", "Delete", "Describe", "Detect", "Dismiss", "Dump", "Explain", "Get",
            "List", "Login", "Logout", "Move", "Observe", "Refresh", "Remove", "Resolve", "Restart", "Rollback", "Save",
            "Scale", "Select", "Set", "Start", "Stop", "Stream", "Sync", "Terminate", "Test", "Update", "Upload",
        )
    }
}

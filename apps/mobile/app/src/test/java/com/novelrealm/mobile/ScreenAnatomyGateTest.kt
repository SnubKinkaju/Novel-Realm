package com.novelrealm.mobile

import com.lemonappdev.konsist.api.declaration.KoClassDeclaration
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.declaration.KoFunctionDeclaration
import com.lemonappdev.konsist.api.declaration.KoParameterDeclaration
import com.lemonappdev.konsist.api.declaration.KoPropertyDeclaration
import org.junit.Assert.assertEquals
import org.junit.Test

private val SCREEN_LAYERS = setOf("feature", "app")
private val ROUTE_PROPERTY_TYPES = setOf("Int", "Long", "Boolean", "String", "Float", "Double")
private val COMPOSABLE_FILE_ROLES = listOf("Screen", "Panel", "Sheet", "Dialog")
private val CLASS_FILE_ROLES = listOf("Repository", "Store")
private val VIEW_MODEL_REFUSED_IMPORTS =
    listOf("androidx.compose", "android.content.Context", "kotlinx.coroutines.channels")
private val EVENT_STREAMS = listOf("SharedFlow", "MutableSharedFlow", "Channel")
private val SHARED_MUTABLE_STATE = listOf("MutableStateFlow", "MutableState")
private val NEVER_GIVEN_TO_A_COMPOSABLE = listOf("Repository", "Store", "Preferences", "AppContainer")

private val classes: List<KoClassDeclaration> by lazy { productionFiles.flatMap { it.classes(includeNested = true) } }

private val viewModels: List<KoClassDeclaration> by lazy { classes.filter { it.extends("ViewModel") } }

private val enumNames: Set<String> by lazy { classes.filter { it.hasEnumModifier }.map { it.name }.toSet() }

private val composables: List<KoFunctionDeclaration> by lazy {
    productionFiles.flatMap { it.functions(includeNested = true) }.filter { it.isComposable }
}

private fun KoClassDeclaration.extends(parent: String): Boolean = parents().any { it.name == parent }

private val KoFunctionDeclaration.isComposable: Boolean get() = annotations.any { it.name == "Composable" }

private val KoParameterDeclaration.typeName: String get() = type.name.substringBefore('<').removeSuffix("?")

// An inferred type is read from the initializer: `val events = MutableSharedFlow<Int>()` declares none.
private val KoPropertyDeclaration.typeName: String
    get() = (type?.name ?: value.orEmpty()).substringBefore('<').substringBefore('(')

private fun KoFileDeclaration.topLevelComposable(name: String): Boolean =
    functions(includeNested = false).any { it.name == name && it.isComposable }

private fun KoFileDeclaration.typeNames(): Set<String> {
    val types = classes(includeNested = false) + interfaces() + objects()

    return types.map { it.name }.toSet()
}

private fun packageTypeNames(packageName: String): Set<String> =
    productionFiles.filter { it.packageName == packageName }.flatMap { it.typeNames() }.toSet()

private fun place(declaration: KoClassDeclaration): String = "${declaration.packagee?.name}.${declaration.name}"

private fun viewModelProblems(viewModel: KoClassDeclaration): List<String> {
    val file = viewModel.containingFile

    return listOfNotNull(
        "is not named *ViewModel".takeUnless { viewModel.name.endsWith("ViewModel") },
        "is not alone in ${file.name}.kt".takeUnless { file.name == viewModel.name },
        "sits outside feature and app".takeUnless { layerOf(file.packageName) in SCREEN_LAYERS },
        "has no companion Factory or factory()".takeUnless { hasFactory(viewModel) },
    ) + surfaceProblems(viewModel) + dependencyProblems(viewModel) + streamProblems(viewModel)
}

private fun hasFactory(viewModel: KoClassDeclaration): Boolean {
    val companion = viewModel.objects(includeNested = false).firstOrNull { it.hasCompanionModifier } ?: return false

    return companion.properties(includeNested = false).any { it.name == "Factory" } ||
        companion.functions(includeNested = false).any { it.name == "factory" }
}

private fun surfaceProblems(viewModel: KoClassDeclaration): List<String> {
    val action = "${viewModel.name.removeSuffix("ViewModel")}Action"
    val properties = viewModel.properties(includeNested = false).filter { it.hasPublicOrDefaultModifier }
    val functions = viewModel.functions(includeNested = false)
        .filter { it.hasPublicOrDefaultModifier && !it.hasOverrideModifier }
    val onlyState = properties.map { it.name } == listOf("uiState") && properties.single().typeName == "StateFlow"
    val onlyAction = functions.map { it.name } == listOf("onAction") &&
        functions.single().parameters.singleOrNull()?.typeName == action

    return listOfNotNull(
        "exposes more than uiState: StateFlow".takeUnless { onlyState },
        "exposes more than onAction($action)".takeUnless { onlyAction },
        "has no $action in its package".takeUnless { action in packageTypeNames(viewModel.containingFile.packageName) },
    )
}

// Mihon's interactors (`GetHistory`, `SetReadStatus`...) are the classes of the data layer that are not values.
private val interactorNames: Set<String> by lazy {
    classes.filter { inPackage(it.packagee?.name.orEmpty(), "$ROOT.core.data") && !it.hasDataModifier }
        .map { it.name }.toSet()
}

// Mihon's preference classes (`UiPreferences`, `LibraryPreferences`...) are the stores of the member's settings.
private fun dependencyProblems(viewModel: KoClassDeclaration): List<String> {
    val refused = viewModel.primaryConstructor?.parameters.orEmpty().filterNot { parameter ->
        val type = parameter.typeName
        val isId = parameter.name.endsWith("Id") && type == "Long"
        val isStore = type.endsWith("Store") || type.endsWith("Preferences")
        type == "SavedStateHandle" || type.endsWith("Repository") || isStore || isId || type in interactorNames
    }

    return refused.map {
        "takes ${it.name}: ${it.type.name}, not a SavedStateHandle, *Repository, *Store, *Preferences, *Id or an " +
            "interactor of core/data"
    }
}

private fun streamProblems(viewModel: KoClassDeclaration): List<String> {
    val imports = viewModel.containingFile.importNames.filter { imported ->
        VIEW_MODEL_REFUSED_IMPORTS.any { refused -> inPackage(imported, refused) }
    }

    val streams = viewModel.properties(includeNested = false).filter { it.typeName in EVENT_STREAMS }

    return imports.map { "imports $it" } + streams.map { "holds the event stream ${it.name}" }
}

private fun routeProblems(route: KoClassDeclaration): List<String> {
    val base = route.name.removeSuffix("Route")
    val packageName = route.containingFile.packageName
    val siblings = productionFiles.filter { it.packageName == packageName }
    val properties = route.primaryConstructor?.parameters.orEmpty()
        .filterNot { it.typeName in ROUTE_PROPERTY_TYPES || it.typeName in enumNames }
    val screen = "${base}Screen"
    val navigation = "${base}Navigation"

    return listOfNotNull(
        "is not @Serializable".takeUnless { route.annotations.any { annotation -> annotation.name == "Serializable" } },
        "is not a data class".takeUnless { route.hasDataModifier },
        "sits outside feature and app".takeUnless { layerOf(packageName) in SCREEN_LAYERS },
        "has no $screen beside it".takeUnless { siblings.any { file -> file.topLevelComposable(screen) } },
        "has no $navigation beside it".takeUnless { siblings.any { file -> navigation in file.typeNames() } },
    ) + properties.map { "carries ${it.name}: ${it.type.name}, not a primitive, a String or an enum" }
}

private fun composableParameterProblems(function: KoFunctionDeclaration): List<String> {
    val isEntry = function.name.endsWith("Screen") || function.name.endsWith("Panel")

    return function.parameters.mapNotNull { parameter ->
        val type = parameter.typeName

        when {
            type.endsWith("ViewModel") && !(isEntry && parameter.defaultValue != null) ->
                "${function.name} takes the ViewModel ${parameter.name} but is no Screen or Panel defaulting it"
            NEVER_GIVEN_TO_A_COMPOSABLE.any { type.endsWith(it) } ->
                "${function.name} takes ${parameter.name}: ${parameter.type.name}"
            else -> null
        }
    }
}

private fun KoFileDeclaration.declaresClass(predicate: (KoClassDeclaration) -> Boolean): Boolean =
    classes(includeNested = false).any { it.name == name && predicate(it) }

// Mihon's `PreferenceStore` is the interface its stores implement.
private fun KoFileDeclaration.declaresInterface(): Boolean = interfaces(includeNested = false).any { it.name == name }

private fun roleProblem(file: KoFileDeclaration): String? {
    val name = file.name
    val classRole = CLASS_FILE_ROLES.any { name.endsWith(it) }

    return when {
        name.endsWith("ViewModel") && !file.declaresClass { it.extends("ViewModel") } -> "declares no ViewModel $name"
        classRole && !file.declaresClass { true } && !file.declaresInterface() -> "declares no class $name"
        classRole && file.importNames.any { inPackage(it, "androidx.compose") } -> "imports Compose"
        COMPOSABLE_FILE_ROLES.any { name.endsWith(it) } && !file.topLevelComposable(name) ->
            "declares no composable $name"
        name.endsWith("Route") && name !in file.typeNames() -> "declares no route $name"
        else -> null
    }
}

class ScreenAnatomyGateTest {

    @Test
    fun aViewModelExposesOneStateAndOneEntryForItsActions() {
        val problems = viewModels.flatMap { viewModel ->
            viewModelProblems(viewModel).map { "${place(viewModel)} $it" }
        }

        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun aUiStateIsAnImmutableValue() {
        val dataProblems = classes.filter { it.name.endsWith("UiState") }.flatMap { state ->
            val mutable = state.properties(includeNested = false)
                .filter { property -> !property.isVal || property.typeName.startsWith("Mutable") }
            val notData = "${place(state)} is not a data class".takeUnless { state.hasDataModifier }
            listOfNotNull(notData) + mutable.map { "${place(state)}.${it.name} is mutable" }
        }

        val interfaceProblems = productionFiles.flatMap { it.interfaces() }
            .filter { it.name.endsWith("UiState") && !it.hasSealedModifier }
            .map { "${it.name} is an interface that is not sealed" }

        assertEquals(emptyList<String>(), dataProblems + interfaceProblems)
    }

    @Test
    fun anActionIsASealedInterfaceOfValues() {
        val actions = productionFiles.flatMap { it.interfaces() }.filter { it.name.endsWith("Action") }
        val actionNames = actions.map { it.name }.toSet()
        val notSealed = actions.filterNot { it.hasSealedModifier }.map { "${it.name} is not sealed" }
        val notInterfaces = classes.filter { it.name.endsWith("Action") }.map { "${place(it)} is not an interface" }
        val cases = classes.filter { action -> action.parents().any { it.name in actionNames } }
            .filterNot { it.hasDataModifier }
            .map { "${place(it)} is an action case that is not a data class" }
        val objects = productionFiles.flatMap { it.objects() }
            .filter { action -> action.parents().any { it.name in actionNames } }
            .filterNot { it.hasDataModifier }
            .map { "${it.name} is an action case that is not a data object" }

        assertEquals(emptyList<String>(), notSealed + notInterfaces + cases + objects)
    }

    @Test
    fun aRouteIsASerializableValueBesideItsScreen() {
        val objects = productionFiles.flatMap { it.objects() }.filter { it.name.endsWith("Route") }
            .filterNot { route -> route.hasDataModifier && route.annotations.any { it.name == "Serializable" } }
            .map { "${it.name} is not a @Serializable data object" }
        val problems = classes.filter { it.name.endsWith("Route") }
            .flatMap { route -> routeProblems(route).map { "${place(route)} $it" } }

        assertEquals(emptyList<String>(), objects + problems)
    }

    @Test
    fun onlyAScreenOrAPanelSeesAViewModel() {
        assertEquals(emptyList<String>(), composables.flatMap(::composableParameterProblems))
    }

    @Test
    fun aStateHolderIsStableAndRemembered() {
        val holders = classes.filter { it.isTopLevel && it.name.endsWith("State") && !it.name.endsWith("UiState") }
        val problems = holders.mapNotNull { holder ->
            val stable = holder.annotations.any { it.name == "Stable" }
            val remembered = holder.containingFile.topLevelComposable("remember${holder.name}")
            "${place(holder)} is not @Stable with a remember${holder.name}()".takeUnless { stable && remembered }
        }

        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun noFunctionTakesSharedMutableState() {
        val functions = productionFiles.flatMap { it.functions(includeNested = true, includeLocal = true) }
            .flatMap { function -> function.parameters.map { function.name to it } }
        val constructors = classes.flatMap { owner ->
            owner.primaryConstructor?.parameters.orEmpty().map { owner.name to it }
        }

        val problems = (functions + constructors)
            .filter { (_, parameter) -> parameter.typeName in SHARED_MUTABLE_STATE }
            .map { (owner, parameter) -> "$owner takes ${parameter.name}: ${parameter.type.name}" }

        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun aFileRoleTellsWhatTheFileDeclares() {
        val problems = productionFiles.mapNotNull { file ->
            roleProblem(file)?.let { "${file.packageName}.${file.name} $it" }
        }

        assertEquals(emptyList<String>(), problems)
    }
}

package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.catchingResult
import dev.hridaya.kubenexus.core.common.result.flatMap
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.exceptions.YamlEngineException

/** One object of a manifest: the type it declares and its own text. */
internal data class ManifestDocument(
    val apiVersion: String,
    val kind: String,
    val text: String,
    val name: String = "",
) {
    val label: String
        get() = if (name.isBlank()) kind else "$kind '$name'"
}

/**
 * Splits a manifest into its documents and reads what each one declares.
 *
 * The Go core creates exactly one object per call, so a multi-document manifest
 * (a Deployment plus its Service, say) is split here. Each document keeps its
 * original text, so what the user reviewed is exactly what is sent.
 */
internal object ManifestParser {

    private val DOCUMENT_SEPARATOR = Regex("(?m)^---\\s*$")

    fun parse(manifest: String): Result<List<ManifestDocument>> {
        val documents = mutableListOf<ManifestDocument>()
        for (text in DOCUMENT_SEPARATOR.split(manifest).map(String::trim).filter(String::isNotEmpty)) {
            when (val document = parseDocument(text)) {
                is Result.Success -> document.data?.let(documents::add)
                is Result.Error -> return document
            }
        }
        return if (documents.isEmpty()) invalid("The manifest is empty") else Result.Success(documents)
    }

    /** The object [text] declares, or null when it holds only comments. */
    private fun parseDocument(text: String): Result<ManifestDocument?> = load(text).flatMap { content ->
        when (content) {
            null -> Result.Success(null)

            is Map<*, *> -> Result.Success(
                ManifestDocument(
                    apiVersion = content["apiVersion"]?.toString().orEmpty(),
                    kind = content["kind"]?.toString().orEmpty(),
                    text = text,
                    name = (content["metadata"] as? Map<*, *>)?.get("name")?.toString().orEmpty(),
                ),
            )

            else -> invalid("Each document in the manifest must be an object")
        }
    }

    private fun load(text: String): Result<Any?> = catchingResult(
        toError = { cause ->
            val reason = cause.message?.lineSequence()?.firstOrNull().orEmpty()
            AppError.Validation(
                when (cause) {
                    is StackOverflowError -> "The manifest is nested too deeply to read"
                    is YamlEngineException -> "The manifest is not valid YAML: $reason"
                    else -> "The manifest could not be read: $reason"
                },
            )
        },
    ) {
        Result.Success(Load(LoadSettings.builder().setLabel("manifest").build()).loadFromString(text))
    }

    private fun invalid(message: String): Result<Nothing> =
        Result.Error(AppError.Validation(message))
}

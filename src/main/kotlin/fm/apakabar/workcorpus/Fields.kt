package fm.apakabar.workcorpus

internal class Fields(
    private val mapping: Node.Mapping,
) {
    operator fun get(name: String): Node =
        mapping.entries[name]
            ?: throw WorkCorpus.DocumentError("The work's ${shown(within(mapping.place, name))} is missing.")

    fun optional(name: String): Node? = mapping.entries[name]?.takeUnless { it is Node.Null }

    val entries: Map<String, Node> get() = mapping.entries
}

internal fun Node.fields(): Fields = Fields(this as? Node.Mapping ?: throw mismatch("a mapping"))

internal fun Node.items(): List<Node> = (this as? Node.Sequence)?.items ?: throw mismatch("a list")

internal fun Node.text(): String =
    when {
        this is Node.Null -> throw WorkCorpus.WorkShapeError.NullText(shown(place))
        this is Node.Scalar && !(json && bare) -> text
        else -> throw mismatch("text")
    }

private fun Node.mismatch(what: String) = WorkCorpus.DocumentError("The work's ${shown(place)} is not $what.")

private fun shown(place: String): String = place.ifEmpty { "top level" }

package fm.apakabar.workcorpus

import it.krzeminski.snakeyaml.engine.kmp.api.LoadSettings
import it.krzeminski.snakeyaml.engine.kmp.api.lowlevel.Parse
import it.krzeminski.snakeyaml.engine.kmp.events.AliasEvent
import it.krzeminski.snakeyaml.engine.kmp.events.CollectionEndEvent
import it.krzeminski.snakeyaml.engine.kmp.events.CollectionStartEvent
import it.krzeminski.snakeyaml.engine.kmp.events.DocumentStartEvent
import it.krzeminski.snakeyaml.engine.kmp.events.Event
import it.krzeminski.snakeyaml.engine.kmp.events.MappingStartEvent
import it.krzeminski.snakeyaml.engine.kmp.events.NodeEvent
import it.krzeminski.snakeyaml.engine.kmp.events.ScalarEvent
import it.krzeminski.snakeyaml.engine.kmp.exceptions.YamlEngineException

private val UNLIMITED = LoadSettings(codePointLimit = Int.MAX_VALUE)

private val CORE_SCHEMA_NULLS = setOf("", "~", "null", "Null", "NULL")

private class OpenCollection(
    val place: String,
    val mapping: Boolean,
) {
    val entries = LinkedHashMap<String, Node>()
    val items = ArrayList<Node>()
    var key: String? = null

    val awaitingKey: Boolean get() = mapping && key == null

    fun placeOfNext(): String = if (mapping) within(place, checkNotNull(key)) else "$place[${items.size}]"

    fun add(node: Node) {
        if (mapping) {
            entries[checkNotNull(key)] = node
            key = null
        } else {
            items += node
        }
    }

    fun closed(): Node = if (mapping) Node.Mapping(place, entries) else Node.Sequence(place, items)
}

private class YamlTree {
    private val open = ArrayDeque<OpenCollection>()
    var root: Node? = null
        private set

    fun visit(event: Event) {
        when (event) {
            is DocumentStartEvent ->
                if (root != null) {
                    throw WorkCorpus.DocumentError("The work cannot be read as YAML: a second document follows it.")
                }
            is CollectionEndEvent -> placed(open.removeLast().closed())
            is NodeEvent -> visitNode(event)
            else -> Unit
        }
    }

    private fun visitNode(event: NodeEvent) {
        val parent = open.lastOrNull()
        if (parent != null && parent.awaitingKey) return visitKey(event, parent)
        val place = parent?.placeOfNext().orEmpty()
        val shown = place.ifEmpty { "top level" }
        if (isReference(event)) throw WorkCorpus.WorkShapeError.YamlReference(shown)
        if (isTagged(event)) throw WorkCorpus.WorkShapeError.ExplicitTag(shown)
        when (event) {
            is CollectionStartEvent -> open.addLast(OpenCollection(place, mapping = event is MappingStartEvent))
            is ScalarEvent -> placed(scalar(event, place))
        }
    }

    private fun visitKey(
        event: NodeEvent,
        mapping: OpenCollection,
    ) {
        val key = keyOf(event, mapping.place)
        if (isTagged(key)) throw WorkCorpus.WorkShapeError.ExplicitTag(within(mapping.place, key.value))
        if (key.value in mapping.entries) throw WorkCorpus.WorkShapeError.RepeatedKey(key.value)
        mapping.key = key.value
    }

    private fun placed(node: Node) {
        val parent = open.lastOrNull()
        if (parent == null) root = node else parent.add(node)
    }
}

internal fun parseYaml(yaml: String): Node {
    val tree = YamlTree()
    try {
        for (event in Parse(UNLIMITED).parse(yaml)) tree.visit(event)
    } catch (unreadable: YamlEngineException) {
        throw WorkCorpus.DocumentError("The work cannot be read as YAML: ${unreadable.message}", unreadable)
    }
    return tree.root ?: Node.Null(place = "")
}

private fun scalar(
    event: ScalarEvent,
    place: String,
): Node =
    if (event.plain && event.value in CORE_SCHEMA_NULLS) {
        Node.Null(place)
    } else {
        Node.Scalar(place, event.value, bare = event.plain, json = false)
    }

private fun keyOf(
    event: NodeEvent,
    place: String,
): ScalarEvent {
    val shown = place.ifEmpty { "top level" }
    if (isReference(event) || (event is ScalarEvent && event.value == MERGE_KEY)) {
        throw WorkCorpus.WorkShapeError.YamlReference(shown)
    }
    return event as? ScalarEvent ?: throw WorkCorpus.DocumentError("The work's $shown has a key that is not text.")
}

private const val MERGE_KEY = "<<"

private fun isReference(event: NodeEvent): Boolean = event is AliasEvent || event.anchor != null

private fun isTagged(event: NodeEvent): Boolean =
    when (event) {
        is ScalarEvent -> event.tag != null
        is CollectionStartEvent -> !event.implicit
        else -> false
    }

package fm.apakabar.workcorpus

internal sealed interface Node {
    val place: String

    class Scalar(
        override val place: String,
        val text: String,
        val bare: Boolean,
        val json: Boolean,
    ) : Node

    class Null(
        override val place: String,
    ) : Node

    class Mapping(
        override val place: String,
        val entries: Map<String, Node>,
    ) : Node

    class Sequence(
        override val place: String,
        val items: List<Node>,
    ) : Node
}

internal fun within(
    place: String,
    name: String,
): String = if (place.isEmpty()) name else "$place.$name"

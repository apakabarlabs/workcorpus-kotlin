package fm.apakabar.workcorpus

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.encodeStructure

/**
 * A run of pieces a work is divided into: a group of sonnets, a chapter, an act.
 *
 * Creating a part directly does not validate it against a work.
 *
 * @property title Full title shown when the part is introduced.
 * @property summary Reader-facing account of what the part contains.
 * @property first Number of the first piece in the part.
 * @property last Number of the last piece in the part.
 * @throws WorkCorpus.WorkShapeError.PartOutOfRange when the part does not start at piece
 * one or later, or ends before it starts.
 * @throws WorkCorpus.WorkShapeError.InvalidNumber naming the field when a bound decoded from
 * YAML or JSON is not a whole number within 32 bits.
 * @throws WorkCorpus.WorkShapeError.NullText naming the field when a decoded title or summary
 * is null; a null `short` is read as none.
 * @throws WorkCorpus.DocumentError when a decoded part misses a field or a field holds another
 * kind of value than it names.
 */
@Serializable(with = Part.Serializer::class)
data class Part(
    val title: String,
    val summary: String,
    val first: Int,
    val last: Int,
    private val short: String? = null,
) {
    init {
        if (first < 1 || last < first) throw WorkCorpus.WorkShapeError.PartOutOfRange(first = first, last = last)
    }

    /** Compact title when one was supplied, otherwise [title]. */
    val shortTitle: String get() = short ?: title

    /** Inclusive piece-number range occupied by the part. */
    val pieces: IntRange get() = first..last

    /** Stable identity, equal to the first piece number. */
    val id: Int get() = first

    /** Reports whether a numbered piece belongs to the part. */
    fun contains(piece: Int): Boolean = piece in pieces

    internal object Serializer : KSerializer<Part> {
        override val descriptor: SerialDescriptor =
            buildClassSerialDescriptor("fm.apakabar.workcorpus.Part") {
                element("title", String.serializer().descriptor)
                element("summary", String.serializer().descriptor)
                element("first", Int.serializer().descriptor)
                element("last", Int.serializer().descriptor)
                element("short", String.serializer().descriptor, isOptional = true)
            }

        private val titleIndex = descriptor.getElementIndex("title")
        private val summaryIndex = descriptor.getElementIndex("summary")
        private val firstIndex = descriptor.getElementIndex("first")
        private val lastIndex = descriptor.getElementIndex("last")
        private val shortIndex = descriptor.getElementIndex("short")

        override fun deserialize(decoder: Decoder): Part = readPart(treeOf(decoder))

        override fun serialize(
            encoder: Encoder,
            value: Part,
        ) = encoder.encodeStructure(descriptor) {
            encodeStringElement(descriptor, titleIndex, value.title)
            encodeStringElement(descriptor, summaryIndex, value.summary)
            encodeIntElement(descriptor, firstIndex, value.first)
            encodeIntElement(descriptor, lastIndex, value.last)
            value.short?.let { encodeStringElement(descriptor, shortIndex, it) }
        }
    }
}

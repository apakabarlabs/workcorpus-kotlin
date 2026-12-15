package fm.apakabar.workcorpus

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.AbstractDecoder
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.serializer
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class WorkTests {
    @Test
    fun `the serializer reads a work from JSON alone, and sends YAML to the decoding functions`() {
        val error = assertFailsWith<WorkCorpus.DocumentError> { serializer<Work>().deserialize(OtherFormat) }

        assertEquals(
            "A work is read from JSON, not from OtherFormat; " +
                "YAML is read with WorkCorpus.decodeWork or decodeWorkFromBook.",
            error.message,
        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    private object OtherFormat : AbstractDecoder() {
        override val serializersModule: SerializersModule = EmptySerializersModule()

        override fun decodeElementIndex(descriptor: SerialDescriptor): Int = CompositeDecoder.DECODE_DONE
    }

    @Test
    fun `difficult words need a positive score threshold`() {
        assertFailsWith<WorkCorpus.WorkShapeError.InvalidDifficultWordThreshold> {
            validateConfiguration(work(threshold = 0))
        }
    }

    @Test
    fun `the pieces free to read have to be unique members of the work`() {
        assertFailsWith<WorkCorpus.WorkShapeError.InvalidFreePieces> {
            validateConfiguration(work(free = listOf(1, 1)))
        }
    }

    @Test
    fun `a book that does not name its language is refused, and says so`() {
        val book = Fixtures.text("book-with-listening").replace("language: eng\n", "")

        assertNotEquals(Fixtures.text("book-with-listening"), book)
        val error = assertFailsWith<WorkCorpus.DocumentError> { WorkCorpus.decodeWorkFromBook(book) }
        assertTrue("language" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a book that leaves out the marks inside a word or its elisions is refused, naming the key`() {
        for ((left, key) in listOf(MARKS to "interior_marks", ELISIONS to "elisions")) {
            val book = Fixtures.text("book-with-listening").replace(left, "")

            assertNotEquals(Fixtures.text("book-with-listening"), book)
            val error = assertFailsWith<WorkCorpus.DocumentError> { WorkCorpus.decodeWorkFromBook(book) }
            assertEquals("The work's $key is missing.", error.message)
        }
    }

    @Test
    fun `a book whose marks or elisions are not the kind of value they hold is refused there`() {
        val wrongs =
            listOf(
                Triple(MARKS, """interior_marks: ["'"]""" + "\n", "interior_marks is not text"),
                Triple(ELISIONS, "elisions:\n  - th’\n", "elisions is not a mapping"),
                Triple(ELISIONS, "elisions: null\n", "elisions is not a mapping"),
                Triple("  th’: [the]\n", "  th’: the\n", "elisions.th’ is not a list"),
            )
        for ((written, wrong, said) in wrongs) {
            val book = Fixtures.text("book-with-listening").replace(written, wrong)

            assertNotEquals(Fixtures.text("book-with-listening"), book)
            val error = assertFailsWith<WorkCorpus.DocumentError> { WorkCorpus.decodeWorkFromBook(book) }
            assertEquals("The work's $said.", error.message)
        }
    }

    @Test
    fun `a JSON work whose elisions are null is refused, naming the key`() {
        val json = """{"language": "eng", "interior_marks": "", "elisions": null}"""

        for (decode in jsonDecoders(json)) {
            val error = assertFailsWith<WorkCorpus.DocumentError> { decode() }
            assertEquals("The work's elisions is not a mapping.", error.message)
        }
    }

    @Test
    fun `a JSON work whose interior marks are null preserves the named shape error`() {
        val json = """{"language": "eng", "interior_marks": null}"""

        for (decode in jsonDecoders(json)) {
            val error = assertFailsWith<WorkCorpus.WorkShapeError.NullText> { decode() }
            assertEquals(WorkCorpus.WorkShapeError.NullText("interior_marks").message, error.message)
        }
    }

    private fun jsonDecoders(document: String): List<() -> Work> =
        listOf(
            { Json.decodeFromString(serializer<Work>(), document) },
            { Json.decodeFromJsonElement(serializer<Work>(), Json.parseToJsonElement(document)) },
        )

    @Test
    fun `what is wrong with a language is said with the value written out`() {
        assertEquals(
            """The work names its language as "\u{200B}", which is not a language tag such as en, eng or en-GB.""",
            WorkCorpus.WorkShapeError.InvalidLanguage("\u200B").message,
        )
        assertEquals(
            """The work names its language as "\u{85}en", which is not a language tag such as en, eng or en-GB.""",
            WorkCorpus.WorkShapeError.InvalidLanguage("\u0085en").message,
        )
    }

    @Test
    fun `what is wrong with a number is said naming the field`() {
        assertEquals(
            "The work's pieces[0].number is not a whole number that fits in 32 bits.",
            WorkCorpus.WorkShapeError.InvalidNumber("pieces[0].number").message,
        )
    }

    @Test
    fun `a part held so that it ends before it starts cannot be made`() {
        assertEquals(
            WorkCorpus.WorkShapeError.PartOutOfRange(first = 3, last = 2),
            assertFailsWith<WorkCorpus.WorkShapeError.PartOutOfRange> {
                Part(title = "Back", summary = "", first = 3, last = 2)
            },
        )
    }

    private fun work(
        threshold: Int = 3,
        free: List<Int> = listOf(1),
    ): Work {
        val pieces =
            (1..20).map { number ->
                Piece(number = number, title = "Piece $number", lines = listOf("A line of verse,"))
            }
        return Work(
            language = "eng",
            interiorMarks = "'’-",
            elisions = emptyMap(),
            pieces = pieces,
            parts = listOf(Part(title = "The work", summary = "", first = 1, last = pieces.size)),
            free = free,
            stageField = StageFieldScale(untouchedBelow = 0.001, begunBelow = 0.5, mostBelow = 1.0),
            difficultWords = DifficultWordsConfiguration(scoreThreshold = threshold),
        )
    }

    private companion object {
        const val MARKS = """interior_marks: "'’-"""" + "\n"

        val ELISIONS =
            """
            elisions:
              tatter’d: [tattered]
              th’: [the]
            """.trimIndent() + "\n"
    }
}

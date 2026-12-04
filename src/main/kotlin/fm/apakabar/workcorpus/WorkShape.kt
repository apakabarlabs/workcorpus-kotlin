package fm.apakabar.workcorpus

internal fun validateConfiguration(work: Work) {
    validateParts(work.parts, pieceCount = work.pieces.size)
    validateFree(work.free, pieceCount = work.pieces.size)
    validateStageField(work.stageField)
    if (work.difficultWords.scoreThreshold <= 0) throw WorkCorpus.WorkShapeError.InvalidDifficultWordThreshold()
    if (!isLanguageTag(work.language)) throw WorkCorpus.WorkShapeError.InvalidLanguage(work.language)
}

private fun validateParts(
    parts: List<Part>,
    pieceCount: Int,
) {
    val gap = firstBreakInCoverage(parts, pieceCount) ?: return
    val outside = parts.take(gap).firstOrNull { it.last > pieceCount }
    if (outside != null) throw WorkCorpus.WorkShapeError.PartOutOfRange(first = outside.first, last = outside.last)
    throw WorkCorpus.WorkShapeError.PartsDoNotCoverTheWork()
}

private fun firstBreakInCoverage(
    parts: List<Part>,
    pieceCount: Int,
): Int? {
    val starts = listOf(1) + parts.map { it.last + 1 }
    val broken = parts.indices.firstOrNull { parts[it].first != starts[it] || parts[it].last < parts[it].first }
    return broken ?: parts.size.takeIf { starts.last() != pieceCount + 1 }
}

private fun validateFree(
    free: List<Int>,
    pieceCount: Int,
) {
    val distinct = free.toSet()
    val numbered = 1..pieceCount
    if (distinct.isEmpty() || distinct.size != free.size || !distinct.all { it in numbered }) {
        throw WorkCorpus.WorkShapeError.InvalidFreePieces()
    }
}

private fun validateStageField(scale: StageFieldScale) {
    val increasing =
        scale.untouchedBelow > 0 &&
            scale.untouchedBelow < scale.begunBelow &&
            scale.begunBelow < scale.mostBelow &&
            scale.mostBelow <= 1
    if (!increasing) throw WorkCorpus.WorkShapeError.InvalidStageFieldScale()
}

private fun isLanguageTag(value: String): Boolean {
    val subtags = value.split('-')
    val language = subtags.first()
    if (language.length !in SHORTEST_SUBTAG..LONGEST_LANGUAGE_SUBTAG || !language.all { it in 'a'..'z' }) return false
    return subtags.drop(1).all { subtag ->
        subtag.length in SHORTEST_SUBTAG..LONGEST_SUBTAG &&
            subtag.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }
    }
}

private const val SHORTEST_SUBTAG = 2
private const val LONGEST_LANGUAGE_SUBTAG = 3
private const val LONGEST_SUBTAG = 8

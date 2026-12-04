package fm.apakabar.workcorpus

internal fun readWriting(fields: Fields): Writing =
    Writing(
        language = fields["language"].text(),
        interiorMarks = fields["interior_marks"].text(),
        elisions =
            fields["elisions"]
                .fields()
                .entries
                .mapValues { (_, forms) -> forms.items().map { it.text() } },
    )

internal fun readWork(node: Node): Work {
    val fields = node.fields()
    val writing = readWriting(fields)
    return Work(
        language = writing.language,
        interiorMarks = writing.interiorMarks,
        elisions = writing.elisions,
        pieces = fields["pieces"].items().map(::readPiece),
        parts = fields["parts"].items().map(::readPart),
        free = fields["free"].items().map { it.whole() },
        stageField = readStageFieldScale(fields["stage_field"]),
        difficultWords = readDifficultWords(fields["difficult_words"]),
    )
}

internal fun readPiece(node: Node): Piece {
    val fields = node.fields()
    val cuts = readCuts(fields.optional("cuts"))
    return Piece(
        number = fields["number"].whole(),
        title = fields["title"].text(),
        lines = fields["lines"].items().map { it.text() },
        cutSizes = cuts,
    )
}

internal fun readCuts(node: Node?): Map<String, List<Int>> =
    node
        ?.fields()
        ?.entries
        ?.mapValues { (_, sizes) -> sizes.items().map { it.whole() } }
        .orEmpty()

internal fun readPart(node: Node): Part {
    val fields = node.fields()
    return Part(
        title = fields["title"].text(),
        summary = fields["summary"].text(),
        first = fields["first"].whole(),
        last = fields["last"].whole(),
        short = fields.optional("short")?.text(),
    )
}

internal fun readStageFieldScale(node: Node): StageFieldScale {
    val fields = node.fields()
    return StageFieldScale(
        untouchedBelow = fields["untouched_below"].fraction(),
        begunBelow = fields["begun_below"].fraction(),
        mostBelow = fields["most_below"].fraction(),
    )
}

internal fun readDifficultWords(node: Node): DifficultWordsConfiguration =
    DifficultWordsConfiguration(scoreThreshold = node.fields()["score_threshold"].whole())

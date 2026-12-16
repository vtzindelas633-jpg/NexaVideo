package app.nexavideo.ai

internal data class Reply(
    val answer: String,
    val topic: String = "",
    val searches: List<String> = emptyList(),
    val notes: Boolean = false
)

private val plan = Regex("""(?i)^(?:crie |monte |faça |quero )?(?:um )?(?:plano(?: de estudos?)?|roteiro|cronograma)(?: (?:de|para|sobre))?\b""")
private val list = Regex("""(?i)^(?:monte |crie |organize |faça )?(?:uma )?(?:lista|coleção|playlist)(?: de vídeos?)?(?: sobre| de| para)?\b""")
private val notes = Regex("""(?i)^(?:organize |agrupe |mostre )?(?:as )?(?:minhas )?(?:notas|anotações)(?: sobre| de)?\b""")
private val summary = Regex("""(?i)^(?:resuma|resumir|resumo)(?: este texto| do texto)?[:\s]+""")
private val search = Regex("""(?i)^(?:por favor,? )?(?:encontre|pesquise|busque|procure|quero|mostre|ache) +""")
private val videos = Regex("""(?i)^(?:vídeos?|aulas?) (?:sobre |de |para )?""")

internal fun respond(command: String, previous: String = ""): Reply {
    val text = command.trim().take(10000)
    if (summary.containsMatchIn(text)) return Reply(summarize(text.replaceFirst(summary, "")))
    if (notes.containsMatchIn(text)) {
        val filter = text.replaceFirst(notes, "").trim()
        return Reply("Anotações do aparelho por assunto", filter, notes = true)
    }
    val studying = plan.containsMatchIn(text)
    val collection = list.containsMatchIn(text)
    val raw = text.replaceFirst(plan, "").replaceFirst(list, "")
        .replaceFirst(search, "").replaceFirst(videos, "").trim().trimEnd('?', '.')
    val learning = raw.startsWith("aprender ", true) || raw.startsWith("estudar ", true)
    val topic = raw.replaceFirst(Regex("(?i)^(?:aprender|estudar) +"), "").trim()
        .takeUnless { it.isBlank() || it.lowercase() in setOf("isso", "esse tema", "o mesmo assunto") }
        .let { it ?: previous }.take(160)
    if (topic.isBlank() || text.lowercase() in setOf("oi", "olá", "ajuda")) {
        return Reply("Escolha um tema. Posso montar um plano de estudos, criar uma lista de vídeos ou organizar suas notas. Para resumir um texto seu, escreva “Resuma” e cole o texto.")
    }
    if (studying || learning) return Reply(
        "Plano de quatro dias • $topic\n\n" +
            "1. Reserve 20 minutos para uma introdução e anote três conceitos.\n" +
            "2. Acompanhe um exemplo por 30 minutos. Pause e tente explicar cada etapa.\n" +
            "3. Resolva um exercício sem consultar as notas. Registre dúvidas.\n" +
            "4. Em 15 minutos, revise os pontos difíceis e explique o tema com suas palavras.",
        topic, listOf("$topic para iniciantes", "$topic exemplos práticos", "$topic exercícios", "$topic revisão")
    )
    return Reply(
        if (collection) "Busque vídeos de $topic e salve os resultados em uma coleção local."
        else "Posso procurar vídeos sobre $topic ou preparar um plano para esse tema.",
        topic, listOf(topic)
    )
}

private val words = Regex("""\p{L}{4,}""")
private val skip = setOf("para", "pela", "pelo", "como", "esse", "essa", "isso", "este", "esta", "mais", "sobre", "entre", "quando", "também", "muito", "onde", "seus", "suas")

internal fun keywords(text: String) = words.findAll(text.lowercase()).map { it.value }
    .filterNot { it in skip }.groupingBy { it }.eachCount().entries
    .sortedByDescending { it.value }.map { it.key }

// Rank sentences by recurring content words, then restore the author's order.
internal fun summarize(text: String): String {
    val lines = text.take(10000).split(Regex("""(?<=[.!?])\s+|[\r\n]+"""))
        .map { it.trim() }.filter { it.isNotBlank() }.distinct()
    val terms = keywords(lines.joinToString(" ")).take(8)
    val best = lines.indices.sortedByDescending { i -> terms.count { lines[i].contains(it, true) } }
        .take(3).sorted().joinToString(" ") { lines[it] }
    return if (best.length > 850) best.take(849) + "…" else best
}

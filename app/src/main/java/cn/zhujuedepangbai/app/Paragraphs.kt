package cn.zhujuedepangbai.app

/**
 * 保证正文有自然段：模型漏掉换行时，按句号/问号/叹号切成每 2–3 句一段。
 * 已含换行的正文原样保留。
 */
object Paragraphs {
    private val sentenceEnd = Regex("(?<=[。！？!?])")

    fun paragraphize(body: String, sentencesPerParagraph: Int = 3): String {
        val text = body.replace("\r\n", "\n").trim()
        if (text.isEmpty()) return text
        if (text.contains("\n\n")) return text
        val sentences = text.split(sentenceEnd).map { it.trim() }.filter { it.isNotEmpty() }
        if (sentences.size <= sentencesPerParagraph) return text
        return sentences.chunked(sentencesPerParagraph)
            .joinToString("\n\n") { it.joinToString("") }
    }
}

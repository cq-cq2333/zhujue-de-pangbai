package cn.zhujuedepangbai.app

/**
 * 句子级说话人判定：先与主角声纹比相似度，其余按声纹聚成「其他人 N」。
 * 聚类只在当前会话内生效；跨会话不保存他人声纹。
 */
class SpeakerLabeler(
    private val protagonist: FloatArray?,
    private val threshold: Float = DEFAULT_THRESHOLD,
) {
    private val others = ArrayList<FloatArray>()

    fun label(embedding: FloatArray): String = synchronized(this) {
        if (protagonist != null && cosine(protagonist, embedding) >= threshold) return PROTAGONIST
        var bestIndex = -1
        var bestScore = -1f
        others.forEachIndexed { index, centroid ->
            val score = cosine(centroid, embedding)
            if (score > bestScore) {
                bestScore = score
                bestIndex = index
            }
        }
        if (bestIndex >= 0 && bestScore >= threshold) {
            return "$OTHER_PREFIX${bestIndex + 1}"
        }
        others += embedding.copyOf()
        "$OTHER_PREFIX${others.size}"
    }

    companion object {
        const val PROTAGONIST = "主角"
        const val OTHER_PREFIX = "其他人"
        const val DEFAULT_THRESHOLD = 0.55f

        fun cosine(a: FloatArray, b: FloatArray): Float {
            if (a.size != b.size || a.isEmpty()) return 0f
            var dot = 0f
            var normA = 0f
            var normB = 0f
            for (i in a.indices) {
                dot += a[i] * b[i]
                normA += a[i] * a[i]
                normB += b[i] * b[i]
            }
            if (normA <= 0f || normB <= 0f) return 0f
            return dot / (kotlin.math.sqrt(normA) * kotlin.math.sqrt(normB))
        }
    }
}

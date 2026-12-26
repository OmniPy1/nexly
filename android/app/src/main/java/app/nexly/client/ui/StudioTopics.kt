package app.nexly.client.ui

import java.util.Locale
import kotlin.math.ln
import kotlin.math.sqrt

/** Transient, deterministic topic suggestions. Only the caller's visible saves are passed in. */
internal data class SavedTopic(val words: List<String>, val ids: List<String>)

private typealias Vector = Map<String, Double>

internal object SavedTopics {
    private val url = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val word = Regex("""[\p{L}][\p{L}\p{M}\p{N}_]{2,32}""")
    private val filler = "the this and that there with where when what from for about more was were you your our are into only them out have has had she him who how can all any but why now not which will".split(' ').toSet()

    private fun normalize(values: Vector): Vector {
        val size = sqrt(values.values.sumOf { it * it })
        return if (size == 0.0) emptyMap() else values.mapValues { it.value / size }
    }

    private fun similarity(left: Vector, right: Vector): Double =
        left.entries.sumOf { (word, value) -> value * (right[word] ?: 0.0) }

    private fun center(group: List<Vector>): Vector {
        val total = mutableMapOf<String, Double>()
        for (vector in group) for ((key, score) in vector) total[key] = total.getOrDefault(key, 0.0) + score
        return normalize(total)
    }

    /** Sparse TF-IDF and spherical k-means. Bounded at 100 posts, 96 words each, five groups, six passes. */
    fun group(posts: List<Pair<String, String>>): List<SavedTopic> {
        val rows = posts.take(100).distinctBy { it.first }.associate { (id, raw) ->
            val text = raw.take(4096).replace(url, " ").lowercase(Locale.ROOT)
            id to word.findAll(text).map { it.value }.filterNot { it in filler }.take(96).groupingBy { it }.eachCount()
        }
        val common = rows.values.flatMap { it.keys }.groupingBy { it }.eachCount()
        val docs = rows.mapValues { (_, tokens) ->
            normalize(tokens.filterKeys { common.getValue(it) > 1 }.mapValues { (key, count) ->
                (1.0 + ln(count.toDouble())) * (1.0 + ln((1.0 + rows.size) / (1.0 + common.getValue(key))))
            })
        }.filterValues { it.isNotEmpty() }
        if (docs.size < 2) return emptyList()
        val k = sqrt(docs.size.toDouble()).toInt().coerceIn(2, 5)
        val seeds = mutableListOf(docs.values.first())
        while (seeds.size < k) {
            val next = docs.values.minByOrNull { row -> seeds.maxOf { similarity(row, it) } } ?: break
            if (seeds.any { similarity(next, it) > .65 }) break
            seeds += next
        }
        var centers = seeds.toList()
        var groups = emptyMap<Int, List<Map.Entry<String, Vector>>>()
        repeat(6) {
            groups = docs.entries.groupBy { (_, vector) ->
                val nearest = centers.indices.maxByOrNull { similarity(vector, centers[it]) } ?: return@groupBy -1
                if (similarity(vector, centers[nearest]) > 0.0) nearest else -1
            }.filterKeys { it >= 0 }
            centers = centers.indices.map { i ->
                groups[i]?.let { rows -> center(rows.map { it.value }) } ?: centers[i]
            }
        }
        return groups.mapNotNull { (i, members) ->
            if (members.size < 2) return@mapNotNull null
            val words = centers[i].entries.sortedByDescending { it.value }.map { it.key }
                .filter { term -> members.count { term in it.value } > 1 }.take(3)
            if (words.isEmpty()) null else SavedTopic(words, members.map { it.key })
        }.sortedByDescending { it.ids.size }
    }
}

package com.localmusic.player

import kotlin.random.Random

object ShuffleHelper {

    /**
     * Xáo trộn danh sách sao cho:
     * 1. Không bao giờ phát 2 bài trùng nhau liên tiếp (khi có thể sắp xếp về mặt toán học).
     * 2. Tránh đặt [avoidFirstKey] ngay đầu danh sách (bài vừa phát xong).
     * 3. Tránh đặt [avoidLastKey] ngay cuối danh sách (để khi lặp vòng quay về bài hiện tại không bị trùng).
     * 4. Tránh trùng giữa phần tử cuối và phần tử đầu vòng ([checkWrapAround]).
     */
    fun <T> buildNonConsecutiveOrder(
        items: List<T>,
        keySelector: (T) -> String,
        avoidFirstKey: String? = null,
        avoidLastKey: String? = null,
        checkWrapAround: Boolean = true,
        random: Random = Random.Default
    ): List<T> {
        if (items.size <= 1) return items.toList()

        val distinctKeys = items.map(keySelector).distinct().size
        if (distinctKeys <= 1) return items.shuffled(random)

        val attempts = if (items.size > 500) 6 else 16
        var bestOrder: List<T> = emptyList()
        var bestPenalty = Int.MAX_VALUE

        repeat(attempts) {
            val candidate = weightedGreedyAttempt(
                items = items,
                keySelector = keySelector,
                avoidFirstKey = avoidFirstKey,
                random = random
            )
            val penalty = computePenalty(
                order = candidate,
                keySelector = keySelector,
                avoidFirstKey = avoidFirstKey,
                avoidLastKey = avoidLastKey,
                checkWrapAround = checkWrapAround,
                distinctKeys = distinctKeys
            )
            if (penalty == 0) return candidate
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestOrder = candidate
            }
        }
        return bestOrder
    }

    /**
     * Tạo danh sách hàng chờ mới khi bật Trộn bài: giữ nguyên bài đang phát ở vị trí hiện tại
     * và xáo trộn phần còn lại mà không lặp trùng bài đang phát ở cả đầu lẫn cuối vòng.
     */
    fun <T> buildUpcomingShuffled(
        currentItem: T,
        remainingItems: List<T>,
        keySelector: (T) -> String,
        random: Random = Random.Default
    ): List<T> {
        val currentKey = keySelector(currentItem)
        return buildNonConsecutiveOrder(
            items = remainingItems,
            keySelector = keySelector,
            avoidFirstKey = currentKey,
            avoidLastKey = currentKey,
            checkWrapAround = false,
            random = random
        )
    }

    private fun <T> weightedGreedyAttempt(
        items: List<T>,
        keySelector: (T) -> String,
        avoidFirstKey: String?,
        random: Random
    ): List<T> {
        val buckets = items
            .groupBy(keySelector)
            .mapValues { (_, group) -> group.shuffled(random).toMutableList() }
            .toMutableMap()

        val result = ArrayList<T>(items.size)
        var remainingTotal = items.size
        var prevKey: String? = null

        while (remainingTotal > 0) {
            val nonEmpty = buckets.entries.filter { it.value.isNotEmpty() }
            var eligible = nonEmpty.filter { it.key != prevKey }

            if (result.isEmpty() && !avoidFirstKey.isNullOrEmpty()) {
                val filteredFirst = eligible.filter { it.key != avoidFirstKey }
                if (filteredFirst.isNotEmpty()) {
                    eligible = filteredFirst
                }
            }

            val pool = if (eligible.isNotEmpty()) eligible else nonEmpty
            val maxRemaining = pool.maxOf { it.value.size }

            // Nếu một khóa chiếm hơn một nửa số phần tử còn lại thì ưu tiên chèn ngay để không bị kẹt cuối vòng
            val chosenEntry = if (maxRemaining * 2 > remainingTotal) {
                val maxEntries = pool.filter { it.value.size == maxRemaining }
                maxEntries[random.nextInt(maxEntries.size)]
            } else {
                pool[random.nextInt(pool.size)]
            }

            val nextItem = chosenEntry.value.removeAt(chosenEntry.value.lastIndex)
            result.add(nextItem)
            prevKey = chosenEntry.key
            remainingTotal -= 1
        }

        return result
    }

    private fun <T> computePenalty(
        order: List<T>,
        keySelector: (T) -> String,
        avoidFirstKey: String?,
        avoidLastKey: String?,
        checkWrapAround: Boolean,
        distinctKeys: Int
    ): Int {
        var penalty = 0
        for (i in 1 until order.size) {
            if (keySelector(order[i]) == keySelector(order[i - 1])) {
                penalty += 1000
            }
        }
        val firstKey = keySelector(order.first())
        val lastKey = keySelector(order.last())

        if (!avoidFirstKey.isNullOrEmpty() && firstKey == avoidFirstKey) {
            penalty += 100
        }
        if (!avoidLastKey.isNullOrEmpty() && order.size >= 2 && lastKey == avoidLastKey) {
            penalty += 10
        }
        if (checkWrapAround && distinctKeys >= 2 && order.size >= 2 && firstKey == lastKey) {
            penalty += 5
        }
        return penalty
    }
}

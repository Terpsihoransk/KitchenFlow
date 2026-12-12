package ru.kitchenflow.core.data

/**
 * Выбор активного списка из доступных кандидатов. Сохранённый список важнее
 * порядка кандидатов: пока он среди них, приложение остаётся на нём, даже
 * если у другого списка свежее `updatedAt`.
 */
internal object ListSelection {
    fun choose(storedId: String?, candidates: List<String>): String? {
        if (candidates.isEmpty()) return null
        return storedId?.takeIf { it in candidates } ?: candidates.first()
    }
}

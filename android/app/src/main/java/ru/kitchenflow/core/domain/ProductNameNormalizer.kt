package ru.kitchenflow.core.domain

/**
 * Базовая нормализация названия продукта для будущей агрегации списка.
 * Не пытается угадать синонимы: «помидоры» и «помидор» сведёт, «пармезан» и
 * «пекорино» оставит разными.
 */
object ProductNameNormalizer {
    private val punctuation = Regex("[^a-zа-я0-9\\s]")
    private val spaces = Regex("\\s+")

    fun normalize(raw: String): String = raw
        .lowercase()
        .replace('ё', 'е')
        .replace(punctuation, " ")
        .replace(spaces, " ")
        .trim()
}

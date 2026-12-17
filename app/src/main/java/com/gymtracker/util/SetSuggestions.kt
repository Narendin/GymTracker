package com.gymtracker.util

/** Максимум уникальных значений в подсказках: ещё одно значение «на опережение». */
private const val TOP_SUGGESTIONS = 3

/**
 * Числовые подсказки поля ввода подхода: уникальные значения по возрастанию,
 * не более трёх наибольших, и одно дополнительное значение «на опережение» —
 * максимум плюс разница между максимумом и следующим за ним уникальным
 * значением (12 + (12 − 10) = 14). Если уникальных значений меньше трёх,
 * «на опережение» показывается только при двух и более значениях — дельту
 * вычислить нельзя; список пуст — подсказок нет.
 */
fun buildSuggestions(values: List<Double>): List<Double> {
    val unique = values.distinct().sorted()
    if (unique.isEmpty()) return emptyList()
    val top = unique.takeLast(TOP_SUGGESTIONS)
    if (top.size < 2) return top
    val max = top.last()
    val next = top[top.size - 2]
    return top + (max + (max - next))
}
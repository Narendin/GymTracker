package com.gymtracker.util

/**
 * Ключ русской алфавитной сортировки: без учёта регистра, «ё» идёт после «е».
 * SQLite `COLLATE NOCASE` сравнивает кириллицу по байтам и ставит «ё» перед
 * «е», поэтому порядок считается на стороне Kotlin. Для «ё» в ключ записывается
 * «е» и разделитель выше всех букв: «елка» получается меньше «ёлка».
 */
fun russianAlphaKey(name: String): String =
    buildString {
        for (ch in name.lowercase()) {
            if (ch == 'ё') append("е\u1000") else append(ch)
        }
    }

/** Список строк в русском алфавитном порядке (регистр не учитывается, «ё» после «е»). */
fun List<String>.sortedByRussianAlpha(): List<String> = sortedBy { russianAlphaKey(it) }

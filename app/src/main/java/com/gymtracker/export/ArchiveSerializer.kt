package com.gymtracker.export

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json

/**
 * JSON архива:encodeDefaults включает поля со значениями по умолчанию,
 * чтобы архив одной версии читался приложением другой без потерь;
 * ignoreUnknownKeys лишний ключ в старом архиве не ломает чтение.
 */
private val archiveJson = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}

/** Сериализовать архив в JSON-строку файла `data.json`. */
fun serializeArchive(archive: ArchiveDto): String = archiveJson.encodeToString(ArchiveDto.serializer(), archive)

/**
 * Прочитать архив из JSON. Версию формата проверяет вызывающий код до
 * чтения данных: архив новее, чем понимает приложение, не принимается.
 */
fun parseArchive(raw: String): ArchiveDto = archiveJson.decodeFromString(ArchiveDto.serializer(), raw)

/**
 * Имя файла архива: `narendin-gymtracker-archive-ГГГГ-ММ-ДД.zip` по
 * моменту выгрузки в локальной таймзоне. Чистая функция — тестируется.
 */
fun archiveFileName(exportedAtMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val date = LocalDate.ofInstant(Instant.ofEpochMilli(exportedAtMillis), zone)
    val formatted = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    return "narendin-gymtracker-archive-$formatted.zip"
}
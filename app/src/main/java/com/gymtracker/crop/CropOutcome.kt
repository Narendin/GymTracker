package com.gymtracker.crop

/** Результат сохранения выреза: путь файла или причина отказа. */
sealed class CropOutcome {
    /** Вырез сохранён в каталог фото приложения. */
    data class Saved(val path: String) : CropOutcome()

    /** Снимок не расшифровывается. */
    object DecodeFailed : CropOutcome()

    /** Вырез целиком меньше целой единицы 4:3 расшифрованного снимка. */
    object TooSmall : CropOutcome()

    /** Сжатие или запись файла выреза не удались. */
    object WriteFailed : CropOutcome()
}

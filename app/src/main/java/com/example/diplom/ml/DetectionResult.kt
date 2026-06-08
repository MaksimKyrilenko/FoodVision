package com.example.diplom.ml

import android.graphics.RectF

/**
 * Результат детекции одного объекта
 * @param label Класс объекта (например, "apple")
 * @param confidence Уверенность модели (0.0 - 1.0)
 * @param box Координаты bounding box (x1, y1, x2, y2)
 * @param displayName Название на русском языке
 */
data class DetectionResult(
    val label: String,
    val confidence: Float,
    val box: RectF,
    val displayName: String
)

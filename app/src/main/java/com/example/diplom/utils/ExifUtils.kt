package com.example.diplom.utils

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.content.Context
import java.io.IOException

/**
 * Утилиты для работы с EXIF данными изображений
 * Корректирует ориентацию изображений с камеры
 */
object ExifUtils {

    /**
     * Получение угла поворота из EXIF данных
     */
    fun getRotationAngle(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                when (exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (e: IOException) {
            0
        }
    }

    /**
     * Корректировка ориентации изображения
     */
    fun correctOrientation(bitmap: Bitmap, rotationAngle: Int): Bitmap {
        if (rotationAngle == 0) return bitmap

        val matrix = Matrix()
        matrix.postRotate(rotationAngle.toFloat())
        
        return try {
            Bitmap.createBitmap(
                bitmap, 0, 0,
                bitmap.width, bitmap.height,
                matrix, true
            )
        } catch (e: Exception) {
            bitmap
        }
    }

    /**
     * Автоматическая корректировка ориентации
     */
    fun autoCorrectOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val rotation = getRotationAngle(context, uri)
        return correctOrientation(bitmap, rotation)
    }
}

package com.example.diplom.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.example.diplom.ml.DetectionResult

/**
 * View для отрисовки bounding boxes поверх изображения.
 * 
 * Важно: ImageView использует fitCenter, поэтому изображение не занимает
 * весь View — оно масштабируется с сохранением пропорций и центрируется.
 * Overlay должен учитывать эти отступы (letterbox внутри ImageView).
 */
class DetectionOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    
    private var detections: List<DetectionResult> = emptyList()
    private var imageWidth: Float = 0f
    private var imageHeight: Float = 0f
    
    // Реальная область изображения внутри ImageView (с учётом fitCenter padding)
    private var imageRect = RectF()
    
    private val boxPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        isAntiAlias = true
    }
    
    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 42f
        isAntiAlias = true
        isFakeBoldText = true
        style = Paint.Style.FILL
    }
    
    private val bgPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    
    // Цвета для разных классов
    private val colors = listOf(
        Color.rgb(255, 82,  82),   // Красный
        Color.rgb(76,  175, 80),   // Зелёный
        Color.rgb(33,  150, 243),  // Синий
        Color.rgb(255, 193, 7),    // Жёлтый
        Color.rgb(156, 39,  176),  // Фиолетовый
        Color.rgb(0,   188, 212),  // Голубой
        Color.rgb(255, 152, 0),    // Оранжевый
        Color.rgb(233, 30,  99),   // Розовый
        Color.rgb(139, 195, 74),   // Салатовый
        Color.rgb(103, 58,  183)   // Индиго
    )
    
    /**
     * Устанавливает детекции для отрисовки
     */
    fun setDetections(
        detections: List<DetectionResult>,
        imageWidth: Float,
        imageHeight: Float
    ) {
        this.detections = detections
        this.imageWidth = imageWidth
        this.imageHeight = imageHeight
        // Пересчитываем область изображения с новыми размерами
        updateImageRect()
        invalidate()
    }
    
    /**
     * Очищает все детекции
     */
    fun clear() {
        detections = emptyList()
        invalidate()
    }
    
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateImageRect()
    }
    
    /**
     * Вычисляем реальную область изображения внутри View (fitCenter логика).
     * ImageView по умолчанию масштабирует картинку с сохранением пропорций
     * и центрирует её — нам нужно воспроизвести эту же логику.
     */
    private fun updateImageRect() {
        if (imageWidth <= 0 || imageHeight <= 0 || width <= 0 || height <= 0) return
        
        val viewAspect = width.toFloat() / height.toFloat()
        val imgAspect = imageWidth / imageHeight
        
        val scale: Float
        val offsetX: Float
        val offsetY: Float
        
        if (imgAspect > viewAspect) {
            // Изображение шире — масштаб по ширине, padding сверху/снизу
            scale = width.toFloat() / imageWidth
            offsetX = 0f
            offsetY = (height - imageHeight * scale) / 2f
        } else {
            // Изображение выше — масштаб по высоте, padding слева/справа
            scale = height.toFloat() / imageHeight
            offsetX = (width - imageWidth * scale) / 2f
            offsetY = 0f
        }
        
        imageRect = RectF(
            offsetX,
            offsetY,
            offsetX + imageWidth * scale,
            offsetY + imageHeight * scale
        )
    }
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (detections.isEmpty() || imageWidth == 0f || imageHeight == 0f) return

        // Всегда пересчитываем imageRect для корректных координат
        updateImageRect()
        
        val scaleX = imageRect.width() / imageWidth
        val scaleY = imageRect.height() / imageHeight
        
        detections.forEachIndexed { index, det ->
            val color = colors[index % colors.size]
            boxPaint.color = color
            bgPaint.color = color
            
            // Переводим координаты из пикселей изображения в координаты View
            val scaledBox = RectF(
                imageRect.left + det.box.left   * scaleX,
                imageRect.top  + det.box.top    * scaleY,
                imageRect.left + det.box.right  * scaleX,
                imageRect.top  + det.box.bottom * scaleY
            )
            
            // Рисуем рамку
            canvas.drawRoundRect(scaledBox, 8f, 8f, boxPaint)
            
            // Текст: "Помидор 94%"
            val text = "${det.displayName} ${(det.confidence * 100).toInt()}%"
            val textW = textPaint.measureText(text)
            val textH = textPaint.textSize
            
            // Позиция подписи — над боксом, но не выше края экрана
            val labelBottom = if (scaledBox.top > textH + 16f) {
                scaledBox.top - 6f
            } else {
                scaledBox.top + textH + 16f  // Переносим под верхний край бокса
            }
            
            val bgRect = RectF(
                scaledBox.left,
                labelBottom - textH - 10f,
                scaledBox.left + textW + 20f,
                labelBottom + 4f
            )
            canvas.drawRoundRect(bgRect, 6f, 6f, bgPaint)
            canvas.drawText(text, scaledBox.left + 10f, labelBottom - 4f, textPaint)
        }
    }
}

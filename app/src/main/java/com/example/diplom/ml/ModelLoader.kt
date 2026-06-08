package com.example.diplom.ml

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Утилитный класс для загрузки TensorFlow Lite моделей
 * Предоставляет методы для загрузки моделей из assets
 */
object ModelLoader {

    /**
     * Загрузка модели TensorFlow Lite из папки assets
     * @param context Контекст приложения
     * @param modelPath Путь к файлу модели в assets
     * @return MappedByteBuffer с данными модели
     */
    fun loadModelFile(context: Context, modelPath: String): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(modelPath)
        val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        val startOffset = fileDescriptor.startOffset
        val declaredLength = fileDescriptor.declaredLength
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
    }

    /**
     * Создание интерпретатора TensorFlow Lite с настройками по умолчанию
     * @param context Контекст приложения
     * @param modelPath Путь к файлу модели
     * @return Настроенный интерпретатор
     */
    fun createInterpreter(context: Context, modelPath: String): Interpreter {
        val modelBuffer = loadModelFile(context, modelPath)
        val options = Interpreter.Options().apply {
            setNumThreads(4)  // Использование многопоточности
            setUseNNAPI(false) // NNAPI для аппаратного ускорения (опционально)
        }
        return Interpreter(modelBuffer, options)
    }

    /**
     * Загрузка меток классов из текстового файла
     * @param context Контекст приложения
     * @param labelsPath Путь к файлу с метками
     * @return Список меток классов
     */
    fun loadLabels(context: Context, labelsPath: String): List<String> {
        return context.assets.open(labelsPath).bufferedReader().use { reader ->
            reader.readLines()
        }
    }

    /**
     * Получение информации о входных тензорах модели
     * @param interpreter Интерпретатор модели
     * @return Строка с информацией о входных параметрах
     */
    fun getInputInfo(interpreter: Interpreter): String {
        val inputTensor = interpreter.getInputTensor(0)
        return buildString {
            append("Input shape: ${inputTensor.shape().contentToString()}\n")
            append("Input type: ${inputTensor.dataType()}\n")
        }
    }

    /**
     * Получение информации о выходных тензорах модели
     * @param interpreter Интерпретатор модели
     * @return Строка с информацией о выходных параметрах
     */
    fun getOutputInfo(interpreter: Interpreter): String {
        val outputTensor = interpreter.getOutputTensor(0)
        return buildString {
            append("Output shape: ${outputTensor.shape().contentToString()}\n")
            append("Output type: ${outputTensor.dataType()}\n")
        }
    }
}

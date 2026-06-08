@echo off
echo ============================================================
echo УСТАНОВКА TENSORFLOW С ПОДДЕРЖКОЙ GPU
echo ============================================================
echo.
echo Ваша система: RTX 4060 Ti, CUDA 13.2
echo.
echo Шаг 1: Удаление старой версии TensorFlow...
pip uninstall -y tensorflow tensorflow-intel tensorflow-cpu

echo.
echo Шаг 2: Установка TensorFlow с GPU поддержкой...
pip install tensorflow[and-cuda]

echo.
echo Шаг 3: Проверка установки...
python -c "import tensorflow as tf; print('TensorFlow:', tf.__version__); print('GPU devices:', tf.config.list_physical_devices('GPU')); print('CUDA available:', tf.test.is_built_with_cuda())"

echo.
echo ============================================================
echo ГОТОВО!
echo ============================================================
pause

"""
Экспорт модели топ-20 классов в ONNX для Android
"""

from ultralytics import YOLO
import shutil
from pathlib import Path

# Путь к обученной модели
model_path = 'runs/detect/fruits_detection_top20/weights/best.pt'

if not Path(model_path).exists():
    print("ОШИБКА: Модель не найдена!")
    print(f"Ожидается: {model_path}")
    print("Сначала запустите: python train_yolov8n_top20.py")
    exit(1)

print("="*60)
print("ЭКСПОРТ МОДЕЛИ В ONNX")
print("="*60)

# Загружаем модель
model = YOLO(model_path)

# Экспорт в ONNX
print("\nЭкспорт в ONNX формат...")
onnx_path = model.export(
    format='onnx',
    imgsz=640,
    simplify=True,
    opset=12
)

print(f"\n✓ ONNX модель: {onnx_path}")

# Копируем в assets Android приложения
android_assets = Path('../app/src/main/assets')
if android_assets.exists():
    dest = android_assets / 'yolo_fruits_detection_top20.onnx'
    shutil.copy2(onnx_path, dest)
    print(f"✓ Скопировано в Android: {dest}")
    
    # Копируем labels
    labels_src = Path('combined_dataset_top20/detection_labels_top20.txt')
    if labels_src.exists():
        labels_dest = android_assets / 'detection_labels_top20.txt'
        shutil.copy2(labels_src, labels_dest)
        print(f"✓ Labels скопированы: {labels_dest}")
else:
    print(f"\n⚠ Папка Android assets не найдена: {android_assets}")
    print("Скопируйте файл вручную в app/src/main/assets/")

# Размер файла
size_mb = Path(onnx_path).stat().st_size / (1024 * 1024)
print(f"\nРазмер модели: {size_mb:.1f} MB")

print("\n" + "="*60)
print("ГОТОВО!")
print("="*60)
print("\nТеперь обновите Android код для использования новой модели:")
print("1. Добавьте YOLOV8N_TOP20 в DetectionModel enum")
print("2. Обновите FruitsDetector для загрузки новых labels")
print("3. Пересоберите приложение")

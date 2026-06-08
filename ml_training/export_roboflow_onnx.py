"""
Экспорт обученной модели Roboflow в ONNX для Android
"""

from ultralytics import YOLO
import shutil
from pathlib import Path
import yaml

# Путь к обученной модели
model_path = Path('runs/detect/roboflow_fruits_yolov8s/weights/best.pt')

if not model_path.exists():
    print("❌ Модель не найдена!")
    print(f"Ожидается: {model_path}")
    print("\nСначала запусти обучение:")
    print("python train_roboflow_dataset.py")
    exit(1)

print("="*60)
print("ЭКСПОРТ МОДЕЛИ В ONNX")
print("="*60)

# Загружаем модель
print("\n📦 Загрузка модели...")
model = YOLO(str(model_path))

# Экспорт в ONNX
print("🔄 Экспорт в ONNX формат...")
onnx_path = model.export(
    format='onnx',
    imgsz=640,
    simplify=True,
    opset=12
)

print(f"✅ ONNX модель: {onnx_path}")

# Размер файла
size_mb = Path(onnx_path).stat().st_size / (1024 * 1024)
print(f"📦 Размер: {size_mb:.1f} MB")

# Копируем в assets Android приложения
android_assets = Path('../app/src/main/assets')
if android_assets.exists():
    dest = android_assets / 'yolo_fruits_detection_roboflow.onnx'
    shutil.copy2(onnx_path, dest)
    print(f"\n✅ Скопировано в Android:")
    print(f"   {dest}")
    
    # Копируем labels
    dataset_yaml = Path('roboflow_dataset/data.yaml')
    if dataset_yaml.exists():
        with open(dataset_yaml, 'r') as f:
            data_info = yaml.safe_load(f)
        
        labels_dest = android_assets / 'detection_labels_roboflow.txt'
        with open(labels_dest, 'w', encoding='utf-8') as f:
            for label in data_info['names']:
                f.write(label + '\n')
        
        print(f"✅ Labels скопированы:")
        print(f"   {labels_dest}")
        print(f"   Классов: {len(data_info['names'])}")
else:
    print(f"\n⚠️ Папка Android assets не найдена: {android_assets}")
    print("Скопируй файлы вручную:")
    print(f"   {onnx_path}")
    print(f"   → app/src/main/assets/yolo_fruits_detection_roboflow.onnx")

print("\n" + "="*60)
print("ГОТОВО!")
print("="*60)
print("\n📱 Теперь обнови Android код:")
print("1. Добавь YOLOV8S_ROBOFLOW в DetectionModel enum")
print("2. Используй yolo_fruits_detection_roboflow.onnx")
print("3. Используй detection_labels_roboflow.txt")
print("4. Пересобери приложение: gradlew assembleDebug")

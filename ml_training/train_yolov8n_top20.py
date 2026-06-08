"""
Обучение YOLOv8s на топ-20 классах с расширенным датасетом
Ожидаемый результат: mAP50 = 0.75-0.85
"""

from ultralytics import YOLO
import torch
from pathlib import Path

# Проверка GPU
device = 'cuda' if torch.cuda.is_available() else 'cpu'
print(f"Используется устройство: {device}")
if device == 'cuda':
    print(f"GPU: {torch.cuda.get_device_name(0)}")
    print(f"CUDA версия: {torch.version.cuda}")

# Путь к датасету
data_yaml = Path('final_top20_dataset/data.yaml')

if not data_yaml.exists():
    print("ОШИБКА: Датасет не найден!")
    print("Сначала запустите:")
    print("1. python filter_top_classes.py")
    print("2. python download_top20_openimages.py")
    print("3. python combine_top20_datasets.py")
    exit(1)

print("\n" + "="*60)
print("ОБУЧЕНИЕ YOLOv8s НА ТОП-20 КЛАССАХ")
print("="*60)

# Загружаем предобученную модель YOLOv8s (не YOLOv8n!)
model = YOLO('yolov8s.pt')

print("\nПараметры обучения:")
print("- Модель: YOLOv8s (11.2M параметров)")
print("- Классов: 20")
print("- Эпох: 150")
print("- Batch size: 8")
print("- Image size: 640")
print("- Device:", device)

# Обучение
results = model.train(
    data=str(data_yaml),
    epochs=150,           # Больше эпох для большого датасета
    imgsz=640,
    batch=8,              # Меньше batch для YOLOv8s
    device=device,
    project='runs/detect',
    name='fruits_detection_top20_yolov8s',
    patience=20,          # Early stopping после 20 эпох без улучшения
    save=True,
    plots=True,
    verbose=True,
    
    # Оптимизация для лучшей точности
    lr0=0.01,            # Начальный learning rate
    lrf=0.01,            # Финальный learning rate
    momentum=0.937,
    weight_decay=0.0005,
    warmup_epochs=3,
    warmup_momentum=0.8,
    
    # Аугментация
    hsv_h=0.015,         # Изменение оттенка
    hsv_s=0.7,           # Изменение насыщенности
    hsv_v=0.4,           # Изменение яркости
    degrees=10,          # Поворот
    translate=0.1,       # Сдвиг
    scale=0.5,           # Масштаб
    shear=0.0,           # Сдвиг
    perspective=0.0,     # Перспектива
    flipud=0.0,          # Вертикальное отражение
    fliplr=0.5,          # Горизонтальное отражение
    mosaic=1.0,          # Mosaic аугментация
    mixup=0.0,           # Mixup аугментация
    copy_paste=0.0,      # Copy-paste аугментация
)

print("\n" + "="*60)
print("ОБУЧЕНИЕ ЗАВЕРШЕНО!")
print("="*60)

# Выводим финальные метрики
metrics = model.val()
print(f"\nФинальные метрики:")
print(f"mAP50: {metrics.box.map50:.3f}")
print(f"mAP50-95: {metrics.box.map:.3f}")
print(f"Precision: {metrics.box.mp:.3f}")
print(f"Recall: {metrics.box.mr:.3f}")

print(f"\nМодель сохранена в: runs/detect/fruits_detection_top20_yolov8s/weights/best.pt")
print("\nТеперь экспортируйте в ONNX:")
print("python export_top20_onnx.py")

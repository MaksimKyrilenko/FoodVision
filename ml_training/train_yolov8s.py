"""
Обучение YOLOv8s (small) detection модели на LVIS + Kaggle датасете.
YOLOv8s имеет больше параметров чем YOLOv8n и даст лучшую точность.
"""
from ultralytics import YOLO
import torch
from pathlib import Path

def main():
    print("="*60)
    print("ОБУЧЕНИЕ YOLOV8S DETECTION МОДЕЛИ")
    print("="*60)
    
    # Проверяем CUDA
    device = 'cuda' if torch.cuda.is_available() else 'cpu'
    print(f"Устройство: {device}")
    if device == 'cuda':
        print(f"GPU: {torch.cuda.get_device_name(0)}")
    
    # Пути
    data_yaml = Path('combined_dataset/data.yaml')
    
    # Проверяем наличие датасета
    if not data_yaml.exists():
        print(f"\n❌ Датасет не найден: {data_yaml}")
        print(f"Сначала создайте датасет: python combine_datasets.py")
        return
    
    print(f"\n✓ Датасет найден: {data_yaml}")
    
    # Загружаем предобученную модель YOLOv8s
    print(f"\nЗагрузка YOLOv8s (small) модели...")
    model = YOLO('yolov8s.pt')  # Автоматически скачается если нет
    print("✓ Модель загружена")
    
    # Обучаем модель
    print("\nНачинаем обучение YOLOv8s...")
    print("Параметры:")
    print("  Модель: YOLOv8s (11.2M параметров)")
    print("  Эпохи: 50")
    print("  Размер: 640x640")
    print("  Batch: 16")
    print("  Patience: 15 (early stopping)")
    print("  Данные: LVIS + Kaggle (9297 train, 471 val)")
    print("\nОжидаемое время: 2-3 часа")
    print("Ожидаемый результат: mAP50 = 0.50-0.55")
    
    results = model.train(
        data=str(data_yaml),
        epochs=50,
        imgsz=640,
        batch=16,
        device=device,
        project='runs/detect',
        name='fruits_detection_yolov8s',
        patience=15,  # Early stopping
        save=True,
        plots=True,
        verbose=True
    )
    
    print("\n" + "="*60)
    print("✓✓✓ ОБУЧЕНИЕ YOLOV8S ЗАВЕРШЕНО ✓✓✓")
    print("="*60)
    print(f"Модель сохранена: runs/detect/fruits_detection_yolov8s/weights/best.pt")
    
    # Валидация
    print("\nВалидация модели YOLOv8s...")
    metrics = model.val()
    print(f"mAP50: {metrics.box.map50:.3f}")
    print(f"mAP50-95: {metrics.box.map:.3f}")
    
    # Сравнение с YOLOv8n
    print(f"\n{'='*60}")
    print(f"СРАВНЕНИЕ МОДЕЛЕЙ")
    print(f"{'='*60}")
    print(f"YOLOv8n (v1):")
    print(f"  Параметры: 3.0M")
    print(f"  mAP50: 0.449")
    print(f"  Размер: ~6 MB")
    print(f"\nYOLOv8s:")
    print(f"  Параметры: 11.2M")
    print(f"  mAP50: {metrics.box.map50:.3f}")
    print(f"  Размер: ~22 MB")
    print(f"\nУлучшение: {(metrics.box.map50 - 0.449):.3f} ({((metrics.box.map50 / 0.449 - 1) * 100):.1f}%)")
    
    print(f"\nТеперь можно экспортировать модель:")
    print(f"  python export_yolov8s_onnx.py")


if __name__ == '__main__':
    main()

"""
Обучение YOLOv8 Detection модели на датасете LVIS Fruits and Vegetables
"""
from ultralytics import YOLO
import torch

def main():
    print("=" * 60)
    print("ОБУЧЕНИЕ YOLO DETECTION МОДЕЛИ")
    print("=" * 60)
    
    # Проверяем CUDA
    device = 'cuda' if torch.cuda.is_available() else 'cpu'
    print(f"Устройство: {device}")
    if device == 'cuda':
        print(f"GPU: {torch.cuda.get_device_name(0)}")
    
    # Загружаем предобученную detection модель (НЕ -cls!)
    model = YOLO('yolov8n.pt')  # nano версия для быстрого обучения
    print("✓ Модель YOLOv8n загружена")
    
    # Обучаем
    print("\nНачинаем обучение...")
    results = model.train(
        data='LVIS_Fruits_And_Vegetables/data.yaml',
        epochs=100,
        imgsz=640,
        batch=16,
        device=device,
        project='runs/detect',
        name='fruits_detection',
        patience=20,  # Early stopping
        save=True,
        plots=True
    )
    
    print("\n" + "=" * 60)
    print("✓✓✓ ОБУЧЕНИЕ ЗАВЕРШЕНО ✓✓✓")
    print("=" * 60)
    print(f"Модель сохранена: runs/detect/fruits_detection/weights/best.pt")
    
    # Валидация
    print("\nВалидация модели...")
    metrics = model.val()
    print(f"mAP50: {metrics.box.map50:.3f}")
    print(f"mAP50-95: {metrics.box.map:.3f}")

if __name__ == '__main__':
    main()

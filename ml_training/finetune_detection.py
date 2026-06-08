"""
Дообучение YOLOv8 detection модели на объединённом датасете.
Стартуем с существующих весов best.pt, а не с нуля.
"""
from ultralytics import YOLO
import torch
from pathlib import Path

def main():
    print("="*60)
    print("ДООБУЧЕНИЕ YOLO DETECTION МОДЕЛИ")
    print("="*60)
    
    # Проверяем CUDA
    device = 'cuda' if torch.cuda.is_available() else 'cpu'
    print(f"Устройство: {device}")
    if device == 'cuda':
        print(f"GPU: {torch.cuda.get_device_name(0)}")
    
    # Пути
    weights_path = Path('runs/detect/runs/detect/fruits_detection/weights/best.pt')
    data_yaml = Path('combined_dataset/data.yaml')
    
    # Проверяем наличие весов
    if not weights_path.exists():
        # Пробуем альтернативный путь
        alt_weights_path = Path('runs/detect/fruits_detection/weights/best.pt')
        if alt_weights_path.exists():
            weights_path = alt_weights_path
        else:
            print(f"\n❌ Веса не найдены:")
            print(f"  {weights_path}")
            print(f"  {alt_weights_path}")
            print(f"Сначала обучите базовую модель: python train_detection.py")
            return
    
    # Проверяем наличие датасета
    if not data_yaml.exists():
        print(f"\n❌ Датасет не найден: {data_yaml}")
        print(f"Сначала объедините датасеты: python combine_datasets.py")
        return
    
    print(f"\n✓ Веса найдены: {weights_path}")
    print(f"✓ Датасет найден: {data_yaml}")
    
    # Загружаем модель с существующими весами
    print(f"\nЗагрузка модели с весами {weights_path}...")
    model = YOLO(str(weights_path))
    print("✓ Модель загружена")
    
    # Дообучаем модель
    print("\nНачинаем дообучение...")
    print("Параметры:")
    print("  Эпохи: 50")
    print("  Размер: 640x640")
    print("  Batch: 16")
    print("  Patience: 15 (early stopping)")
    print("  Resume: False (стартуем с best.pt, но не resume)")
    
    results = model.train(
        data=str(data_yaml),
        epochs=50,
        imgsz=640,
        batch=16,
        device=device,
        project='runs/detect',
        name='fruits_detection_finetuned',
        patience=15,  # Early stopping
        resume=False,  # Не resume, но стартуем с best.pt
        save=True,
        plots=True,
        verbose=True
    )
    
    print("\n" + "="*60)
    print("✓✓✓ ДООБУЧЕНИЕ ЗАВЕРШЕНО ✓✓✓")
    print("="*60)
    print(f"Модель сохранена: runs/detect/fruits_detection_finetuned/weights/best.pt")
    
    # Валидация
    print("\nВалидация модели...")
    metrics = model.val()
    print(f"mAP50: {metrics.box.map50:.3f}")
    print(f"mAP50-95: {metrics.box.map:.3f}")
    
    # Сравнение с базовой моделью
    print(f"\n{'='*60}")
    print(f"СРАВНЕНИЕ С БАЗОВОЙ МОДЕЛЬЮ")
    print(f"{'='*60}")
    print(f"Базовая модель (LVIS only):")
    print(f"  Путь: {weights_path}")
    print(f"  mAP50: ~0.245 (из логов обучения)")
    print(f"\nДообученная модель (LVIS + Kaggle):")
    print(f"  Путь: runs/detect/fruits_detection_finetuned/weights/best.pt")
    print(f"  mAP50: {metrics.box.map50:.3f}")
    print(f"\nУлучшение: {(metrics.box.map50 - 0.245):.3f}")
    
    print(f"\nТеперь можно экспортировать модель:")
    print(f"  python export_finetuned_onnx.py")


if __name__ == '__main__':
    main()

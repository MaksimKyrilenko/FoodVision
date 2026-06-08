"""
Дообучение YOLOv8 detection модели v2 с данными Open Images.
Стартуем с дообученной модели v1 (fruits_detection_finetuned).
"""
from ultralytics import YOLO
import torch
from pathlib import Path

def main():
    print("="*60)
    print("ДООБУЧЕНИЕ YOLO DETECTION МОДЕЛИ V2")
    print("="*60)
    
    # Проверяем CUDA
    device = 'cuda' if torch.cuda.is_available() else 'cpu'
    print(f"Устройство: {device}")
    if device == 'cuda':
        print(f"GPU: {torch.cuda.get_device_name(0)}")
    
    # Пути - стартуем с дообученной модели v1
    weights_path = Path('runs/detect/runs/detect/fruits_detection_finetuned/weights/best.pt')
    data_yaml = Path('combined_dataset/data.yaml')
    
    # Проверяем наличие весов
    if not weights_path.exists():
        # Пробуем альтернативный путь
        alt_weights_path = Path('runs/detect/fruits_detection_finetuned/weights/best.pt')
        if alt_weights_path.exists():
            weights_path = alt_weights_path
        else:
            print(f"\n❌ Веса v1 не найдены:")
            print(f"  {weights_path}")
            print(f"  {alt_weights_path}")
            print(f"Сначала обучите v1: python finetune_detection.py")
            return
    
    # Проверяем наличие датасета
    if not data_yaml.exists():
        print(f"\n❌ Датасет не найден: {data_yaml}")
        print(f"Сначала добавьте Open Images: python add_openimages.py")
        return
    
    print(f"\n✓ Веса v1 найдены: {weights_path}")
    print(f"✓ Датасет найден: {data_yaml}")
    
    # Загружаем модель с существующими весами
    print(f"\nЗагрузка модели v1...")
    model = YOLO(str(weights_path))
    print("✓ Модель загружена")
    
    # Дообучаем модель с защитой от катастрофического забывания
    print("\nНачинаем дообучение v2...")
    print("Параметры:")
    print("  Эпохи: 30 (меньше для предотвращения переобучения)")
    print("  Размер: 640x640")
    print("  Batch: 8 (меньше для стабильности)")
    print("  Learning rate: 0.001 (низкий для сохранения старых знаний)")
    print("  Freeze: 10 слоёв (заморозка backbone)")
    print("  Patience: 10 (early stopping)")
    print("  Данные: LVIS + Kaggle + Open Images")
    
    results = model.train(
        data=str(data_yaml),
        epochs=30,          # Меньше эпох
        imgsz=640,
        batch=8,            # Меньше batch для стабильности
        device=device,
        project='runs/detect',
        name='fruits_detection_v3',
        patience=10,        # Early stopping
        lr0=0.001,          # КЛЮЧЕВОЕ: низкий learning rate
        lrf=0.01,           # Финальный LR
        freeze=10,          # КЛЮЧЕВОЕ: заморозка первых 10 слоёв
        resume=False,
        save=True,
        plots=True,
        verbose=True
    )
    
    print("\n" + "="*60)
    print("✓✓✓ ДООБУЧЕНИЕ V2 ЗАВЕРШЕНО ✓✓✓")
    print("="*60)
    print(f"Модель сохранена: runs/detect/fruits_detection_v2/weights/best.pt")
    
    # Валидация
    print("\nВалидация модели v2...")
    metrics = model.val()
    print(f"mAP50: {metrics.box.map50:.3f}")
    print(f"mAP50-95: {metrics.box.map:.3f}")
    
    # Сравнение с предыдущими версиями
    print(f"\n{'='*60}")
    print(f"СРАВНЕНИЕ ВЕРСИЙ")
    print(f"{'='*60}")
    print(f"Базовая модель (LVIS only):")
    print(f"  mAP50: ~0.245")
    print(f"\nМодель v1 (LVIS + Kaggle):")
    print(f"  mAP50: ~0.449")
    print(f"\nМодель v2 (LVIS + Kaggle + Open Images):")
    print(f"  mAP50: {metrics.box.map50:.3f}")
    print(f"\nУлучшение v2 vs v1: {(metrics.box.map50 - 0.449):.3f}")
    print(f"Улучшение v2 vs base: {(metrics.box.map50 - 0.245):.3f}")
    
    print(f"\nТеперь можно экспортировать модель:")
    print(f"  python export_finetuned_onnx.py")


if __name__ == '__main__':
    main()

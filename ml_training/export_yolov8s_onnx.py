"""
Экспорт обученной YOLOv8s модели в ONNX формат для Android.
"""
from ultralytics import YOLO
from pathlib import Path
import shutil

def main():
    print("="*60)
    print("ЭКСПОРТ YOLOV8S МОДЕЛИ В ONNX")
    print("="*60)
    
    # Путь к обученной модели
    model_path = Path('runs/detect/fruits_detection_yolov8s/weights/best.pt')
    
    # Проверяем наличие модели
    if not model_path.exists():
        # Пробуем альтернативный путь
        alt_path = Path('runs/detect/runs/detect/fruits_detection_yolov8s/weights/best.pt')
        if alt_path.exists():
            model_path = alt_path
        else:
            print(f"\n❌ Модель не найдена:")
            print(f"  {model_path}")
            print(f"  {alt_path}")
            print(f"Сначала обучите модель: python train_yolov8s.py")
            return
    
    print(f"\n✓ Модель найдена: {model_path}")
    
    # Загружаем модель
    print(f"\nЗагрузка модели...")
    model = YOLO(str(model_path))
    print("✓ Модель загружена")
    
    # Экспортируем в ONNX
    print(f"\nЭкспорт в ONNX формат...")
    print("Параметры:")
    print("  Формат: ONNX")
    print("  Размер: 640x640")
    print("  Динамический batch: Нет")
    print("  Оптимизация: Да")
    
    onnx_path = model.export(
        format='onnx',
        imgsz=640,
        dynamic=False,
        simplify=True,
        opset=12
    )
    
    print(f"\n✓ Модель экспортирована: {onnx_path}")
    
    # Копируем в assets Android приложения
    android_assets = Path('../app/src/main/assets')
    if android_assets.exists():
        dest_path = android_assets / 'yolo_fruits_detection_s.onnx'
        shutil.copy2(onnx_path, dest_path)
        
        # Проверяем размер
        size_mb = dest_path.stat().st_size / (1024 * 1024)
        print(f"\n✓ Модель скопирована в Android assets:")
        print(f"  {dest_path}")
        print(f"  Размер: {size_mb:.1f} MB")
    else:
        print(f"\n⚠ Папка Android assets не найдена: {android_assets}")
        print(f"Скопируйте модель вручную:")
        print(f"  {onnx_path} → app/src/main/assets/yolo_fruits_detection_s.onnx")
    
    print("\n" + "="*60)
    print("✓✓✓ ЭКСПОРТ ЗАВЕРШЁН ✓✓✓")
    print("="*60)
    
    print("\nСледующие шаги:")
    print("1. В Android коде обновите путь к модели:")
    print("   val modelPath = \"yolo_fruits_detection_s.onnx\"")
    print("2. Пересоберите приложение:")
    print("   gradlew assembleDebug")
    print("3. Протестируйте улучшенную детекцию")
    
    print("\nСравнение моделей:")
    print("  YOLOv8n: ~6 MB, mAP50 = 0.449, быстрая")
    print("  YOLOv8s: ~22 MB, mAP50 = 0.50-0.55, точнее")


if __name__ == '__main__':
    main()

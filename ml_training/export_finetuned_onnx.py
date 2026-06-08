"""
Экспорт дообученной detection модели в ONNX формат для Android.
"""
from ultralytics import YOLO
import os
from pathlib import Path

def main():
    print("="*60)
    print("ЭКСПОРТ ДООБУЧЕННОЙ МОДЕЛИ В ONNX")
    print("="*60)
    
    # Путь к дообученной модели (двойная вложенность из-за конфигурации YOLO)
    # Попробуем найти v2, если нет - используем v1
    model_path_v2 = Path('runs/detect/runs/detect/fruits_detection_v2/weights/best.pt')
    model_path_v2_alt = Path('runs/detect/fruits_detection_v2/weights/best.pt')
    model_path_v1 = Path('runs/detect/runs/detect/fruits_detection_finetuned/weights/best.pt')
    model_path_v1_alt = Path('runs/detect/fruits_detection_finetuned/weights/best.pt')
    
    model_path = None
    version = None
    
    if model_path_v2.exists():
        model_path = model_path_v2
        version = "v2"
    elif model_path_v2_alt.exists():
        model_path = model_path_v2_alt
        version = "v2"
    elif model_path_v1.exists():
        model_path = model_path_v1
        version = "v1"
    elif model_path_v1_alt.exists():
        model_path = model_path_v1_alt
        version = "v1"
    else:
        print(f"❌ Модель не найдена:")
        print(f"  {model_path_v2}")
        print(f"  {model_path_v2_alt}")
        print(f"  {model_path_v1}")
        print(f"  {model_path_v1_alt}")
        print("Сначала запустите дообучение:")
        print("  python finetune_detection.py  (для v1)")
        print("  python finetune_detection_v2.py  (для v2)")
        return
    
    print(f"✓ Найдена модель {version}: {model_path}")
    
    # Загружаем модель
    model = YOLO(str(model_path))
    print(f"✓ Модель {version} загружена: {model_path}")
    
    # Экспортируем в ONNX
    print("\nЭкспорт в ONNX...")
    print("Параметры:")
    print("  Формат: ONNX")
    print("  Размер: 640x640")
    print("  Simplify: True")
    print("  Opset: 12")
    
    export_path = model.export(
        format='onnx',
        imgsz=640,
        simplify=True,  # Упрощаем граф для мобильных устройств
        opset=12,  # ONNX opset версия
        dynamic=False  # Фиксированный размер входа
    )
    
    print(f"\n✓ ONNX модель экспортирована: {export_path}")
    
    # Копируем в Android assets
    android_path = Path('../app/src/main/assets/yolo_fruits_detection.onnx')
    
    if export_path and Path(export_path).exists():
        import shutil
        android_path.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(export_path, android_path)
        print(f"✓ ONNX модель скопирована в: {android_path}")
    
    # Метки уже есть в assets (detection_labels.txt)
    labels_path = Path('../app/src/main/assets/detection_labels.txt')
    if labels_path.exists():
        print(f"✓ Метки уже существуют: {labels_path}")
    
    print("\n" + "="*60)
    print("✓✓✓ ЭКСПОРТ ЗАВЕРШЁН ✓✓✓")
    print("="*60)
    print("\nТеперь можно использовать модель в Android:")
    print("  - yolo_fruits_detection.onnx (дообученная)")
    print("  - detection_labels.txt (63 класса)")
    print("\nСборка Android:")
    print("  cd ..")
    print("  ./gradlew assembleDebug")
    print("  ./gradlew installDebug")


if __name__ == '__main__':
    main()

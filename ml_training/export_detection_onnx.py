"""
Экспорт обученной detection модели в ONNX формат для Android
"""
from ultralytics import YOLO
import os

def main():
    print("=" * 60)
    print("ЭКСПОРТ DETECTION МОДЕЛИ В ONNX")
    print("=" * 60)
    
    # Путь к обученной модели
    model_path = 'runs/detect/fruits_detection/weights/best.pt'
    
    if not os.path.exists(model_path):
        print(f"❌ Модель не найдена: {model_path}")
        print("Сначала запустите train_detection.py")
        return
    
    # Загружаем модель
    model = YOLO(model_path)
    print(f"✓ Модель загружена: {model_path}")
    
    # Экспортируем в ONNX
    print("\nЭкспорт в ONNX...")
    model.export(
        format='onnx',
        imgsz=640,
        simplify=True,  # Упрощаем граф для мобильных устройств
        opset=12,  # ONNX opset версия
        dynamic=False  # Фиксированный размер входа
    )
    
    # Копируем в Android assets
    onnx_path = model_path.replace('.pt', '.onnx')
    android_path = '../app/src/main/assets/yolo_fruits_detection.onnx'
    
    if os.path.exists(onnx_path):
        import shutil
        os.makedirs(os.path.dirname(android_path), exist_ok=True)
        shutil.copy(onnx_path, android_path)
        print(f"\n✓ ONNX модель скопирована в: {android_path}")
    
    # Создаём файл с метками
    labels_path = '../app/src/main/assets/detection_labels.txt'
    with open('LVIS_Fruits_And_Vegetables/data.yaml', 'r') as f:
        import yaml
        data = yaml.safe_load(f)
        labels = [data['names'][i] for i in range(len(data['names']))]
    
    with open(labels_path, 'w', encoding='utf-8') as f:
        f.write('\n'.join(labels))
    
    print(f"✓ Метки сохранены: {labels_path}")
    print(f"  Классов: {len(labels)}")
    
    print("\n" + "=" * 60)
    print("✓✓✓ ЭКСПОРТ ЗАВЕРШЁН ✓✓✓")
    print("=" * 60)
    print("\nТеперь можно использовать модель в Android:")
    print("  - yolo_fruits_detection.onnx")
    print("  - detection_labels.txt")

if __name__ == '__main__':
    main()

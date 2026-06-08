"""
Обучение YOLOv8s на датасете Roboflow локально
Датасет: combined-vegetables-fruits (версия 8)
Ожидаемый результат: mAP50 = 0.75-0.85
"""

from ultralytics import YOLO
from roboflow import Roboflow
import torch
from pathlib import Path
import shutil
import yaml

def main():
    # Проверка GPU
    device = 'cuda' if torch.cuda.is_available() else 'cpu'
    print("="*60)
    print("ОБУЧЕНИЕ YOLOv8s НА ДАТАСЕТЕ ROBOFLOW")
    print("="*60)
    print(f"Устройство: {device}")
    if device == 'cuda':
        print(f"GPU: {torch.cuda.get_device_name(0)}")
        print(f"CUDA версия: {torch.version.cuda}")
        print(f"Память GPU: {torch.cuda.get_device_properties(0).total_memory / 1024**3:.1f} GB")
    else:
        print("⚠️ GPU не найден! Обучение будет ОЧЕНЬ медленным.")

    # API ключ Roboflow
    ROBOFLOW_API_KEY = "2wfzP73pgOLU7NHIb7WZ"

    # Скачивание датасета
    print("\n" + "="*60)
    print("СКАЧИВАНИЕ ДАТАСЕТА")
    print("="*60)

    # Ищем существующий data.yaml
    existing_yaml = list(Path(".").glob("**/data.yaml"))
    dataset_path = None

    for yaml_file in existing_yaml:
        if "roboflow" in str(yaml_file).lower() or "combined-vegetables" in str(yaml_file).lower():
            dataset_path = yaml_file.parent
            print(f"✅ Найден существующий датасет: {dataset_path}")
            break

    if dataset_path is None:
        print("📥 Скачивание датасета с Roboflow...")
        print("⏱️ Это займёт 5-10 минут...")
        
        rf = Roboflow(api_key=ROBOFLOW_API_KEY)
        project = rf.workspace("yolo-jpkho").project("combined-vegetables-fruits")
        dataset = project.version(8).download("yolov8")
        
        print("✅ Датасет скачан!")
        print(f"📁 Расположение: {dataset.location}")
        
        # Найдём data.yaml
        yaml_files = list(Path(dataset.location).rglob("data.yaml"))
        if yaml_files:
            dataset_path = yaml_files[0].parent
            print(f"📄 data.yaml найден: {yaml_files[0]}")
        else:
            print(f"❌ data.yaml не найден!")
            return

    # Путь к data.yaml
    data_yaml = dataset_path / "data.yaml"

    if not data_yaml.exists():
        print(f"❌ Файл data.yaml не найден: {data_yaml}")
        return

    # Проверка датасета
    print("\n" + "="*60)
    print("ПРОВЕРКА ДАТАСЕТА")
    print("="*60)

    with open(data_yaml, 'r') as f:
        data_info = yaml.safe_load(f)

    train_images = len(list((dataset_path / data_info['train']).glob('*.jpg')))
    val_images = len(list((dataset_path / data_info['val']).glob('*.jpg')))

    print(f"📊 Статистика:")
    print(f"   Train: {train_images} изображений")
    print(f"   Val:   {val_images} изображений")
    print(f"   Всего: {train_images + val_images} изображений")
    print(f"   Классов: {data_info['nc']}")
    print(f"   Среднее на класс: {(train_images + val_images) / data_info['nc']:.0f}")

    # Загрузка модели
    print("\n" + "="*60)
    print("ЗАГРУЗКА МОДЕЛИ")
    print("="*60)

    model = YOLO('yolov8s.pt')
    print("✅ YOLOv8s загружена (11.2M параметров)")

    # Параметры обучения
    print("\n" + "="*60)
    print("ПАРАМЕТРЫ ОБУЧЕНИЯ")
    print("="*60)
    print("Эпох: 100")
    print("Batch size: 16 (максимум для 8GB VRAM)")
    print("Image size: 640")
    print("Patience: 20 (early stopping)")
    print("Workers: 4 (ускорение загрузки данных)")

    # Запуск обучения
    print("\n" + "="*60)
    print("СТАРТ ОБУЧЕНИЯ")
    print("="*60)
    print("⏱️ Ожидаемое время: ~25 часов (можно запустить на ночь)")
    print("💾 Модель сохраняется каждые 10 эпох")
    print()

    try:
        results = model.train(
            data=str(data_yaml),
            epochs=100,
            imgsz=640,
            batch=16,  # Увеличено с 8 до 16 для лучшей загрузки GPU
            device=device,
            project='runs/detect',
            name='roboflow_fruits_yolov8s',
            patience=20,
            save=True,
            save_period=10,
            plots=True,
            verbose=True,
            workers=4,  # Включены workers для ускорения
            cache=True,  # Кэширование датасета в RAM — ускорение в 2-3 раза!
            
            # Оптимизация
            lr0=0.01,
            lrf=0.01,
            momentum=0.937,
            weight_decay=0.0005,
            warmup_epochs=3,
            
            # Аугментация
            hsv_h=0.015,
            hsv_s=0.7,
            hsv_v=0.4,
            degrees=10,
            translate=0.1,
            scale=0.5,
            mosaic=1.0,
            mixup=0.1,
            copy_paste=0.1,
        )
        
        print("\n" + "="*60)
        print("ОБУЧЕНИЕ ЗАВЕРШЕНО!")
        print("="*60)
        
        # Валидация
        metrics = model.val()
        
        print(f"\n📊 ФИНАЛЬНЫЕ МЕТРИКИ:")
        print(f"   mAP50:    {metrics.box.map50:.3f}")
        print(f"   mAP50-95: {metrics.box.map:.3f}")
        print(f"   Precision: {metrics.box.mp:.3f}")
        print(f"   Recall:    {metrics.box.mr:.3f}")
        
        if metrics.box.map50 >= 0.8:
            print("\n🎉 ЦЕЛЬ ДОСТИГНУТА! mAP50 >= 0.8")
        elif metrics.box.map50 >= 0.7:
            print("\n✅ Отличный результат!")
        
        print(f"\n📁 Модель: runs/detect/roboflow_fruits_yolov8s/weights/best.pt")
        print("\n🔄 Следующий шаг: python export_roboflow_onnx.py")
        
    except KeyboardInterrupt:
        print("\n\n⚠️ Обучение прервано")
        print("Продолжить: python resume_training.py")
    except Exception as e:
        print(f"\n\n❌ Ошибка: {e}")
        import traceback
        traceback.print_exc()

if __name__ == '__main__':
    main()

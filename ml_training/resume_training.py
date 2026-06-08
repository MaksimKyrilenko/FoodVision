"""
Продолжение обучения с последнего чекпоинта
Используй если обучение прервалось
"""

from ultralytics import YOLO
from pathlib import Path

# Путь к последнему чекпоинту
checkpoint_path = Path('runs/detect/roboflow_fruits_yolov8s/weights/last.pt')

if not checkpoint_path.exists():
    print("❌ Чекпоинт не найден!")
    print(f"Ожидается: {checkpoint_path}")
    print("\nВозможно обучение ещё не запускалось.")
    print("Запусти: python train_roboflow_dataset.py")
    exit(1)

print("="*60)
print("ПРОДОЛЖЕНИЕ ОБУЧЕНИЯ")
print("="*60)
print(f"📂 Чекпоинт: {checkpoint_path}")

# Загружаем модель с чекпоинта
model = YOLO(str(checkpoint_path))

print("\n🔄 Продолжение обучения...")
print("⏱️ Обучение продолжится с того места где остановилось")

try:
    results = model.train(resume=True)
    
    print("\n" + "="*60)
    print("ОБУЧЕНИЕ ЗАВЕРШЕНО!")
    print("="*60)
    
    # Валидация
    metrics = model.val()
    
    print(f"\n📊 ФИНАЛЬНЫЕ МЕТРИКИ:")
    print(f"   mAP50:    {metrics.box.map50:.3f}")
    print(f"   mAP50-95: {metrics.box.map:.3f}")
    
    print("\n🔄 Следующий шаг:")
    print("   python export_roboflow_onnx.py")
    
except KeyboardInterrupt:
    print("\n\n⚠️ Обучение снова прервано")
    print("Запусти этот скрипт ещё раз чтобы продолжить")
except Exception as e:
    print(f"\n\n❌ Ошибка: {e}")
    import traceback
    traceback.print_exc()

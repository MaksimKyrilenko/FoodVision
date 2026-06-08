"""
Скачивание данных из Open Images v7 для слабых классов
"""
import fiftyone.zoo as foz
import fiftyone as fo
from pathlib import Path

# Классы которые плохо работают — названия как в Open Images
CLASSES = [
    "Zucchini",      # mAP50=0.097
    "Bell pepper",   # mAP50=0.311
    "Cucumber",      # mAP50=0.388
    "Common fig",    # mAP50=0.0 (было "Fig")
    "Strawberry",    # mAP50=0.356
    "Peach",         # mAP50=0.456
    "Lemon",         # mAP50=0.781
    "Orange",        # mAP50=0.654
    # Дополнительные классы для улучшения датасета:
    "Mango",         # вместо Avocado (не существует в OI)
    "Tomato",        # дополнительно
    "Grape",         # дополнительно
    "Watermelon",    # вместо Melon
    "Broccoli",      # дополнительно
]

MAX_SAMPLES = 2000  # на класс для train

print("="*60)
print("СКАЧИВАНИЕ ДАННЫХ ИЗ OPEN IMAGES V7")
print("="*60)
print(f"Классы: {', '.join(CLASSES)}")
print(f"Максимум изображений: train=2000, val=300 на класс")
print()

for split in ["train", "validation"]:
    max_s = 2000 if split == "train" else 300  # val нужно меньше
    
    print(f"\n{'='*60}")
    print(f"Скачивание {split} (max_samples={max_s})...")
    print("="*60)
    
    dataset = foz.load_zoo_dataset(
        "open-images-v7",
        split=split,
        label_types=["detections"],
        classes=CLASSES,
        max_samples=max_s,
        dataset_name=f"openimages_{split}",
        overwrite=True,
    )
    
    print(f"Загружено изображений: {len(dataset)}")
    
    # Экспортируем в YOLO формат
    output_dir = f"openimages_yolo/{split}"
    dataset.export(
        export_dir=output_dir,
        dataset_type=fo.types.YOLOv5Dataset,
        label_field="ground_truth",
        classes=CLASSES,
    )
    
    print(f"✓ {split}: {len(dataset)} изображений экспортировано в {output_dir}")

print("\n" + "="*60)
print("✓✓✓ СКАЧИВАНИЕ ЗАВЕРШЕНО ✓✓✓")
print("="*60)
print("\nСледующий шаг:")
print("  python add_openimages.py")

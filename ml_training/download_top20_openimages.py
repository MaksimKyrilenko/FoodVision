"""
Скачивание 10,000 изображений из Open Images v7 для топ-20 классов
500 изображений на класс (400 train + 100 val)
"""

import fiftyone as fo
import fiftyone.zoo as foz
from pathlib import Path
import shutil

# Топ-20 классов - названия в Open Images
OPEN_IMAGES_CLASSES = [
    # Овощи (10)
    "Tomato",
    "Cucumber", 
    "Bell pepper",
    "Carrot",
    "Onion",
    "Potato",
    "Broccoli",
    "Garlic",
    "Eggplant",
    "Zucchini",
    
    # Фрукты (10)
    "Apple",
    "Banana",
    "Orange",
    "Lemon",
    "Strawberry",
    "Grape",
    "Watermelon",
    "Pear",
    "Peach",
    "Kiwi",
]

# Маппинг Open Images → LVIS названия (для совместимости)
CLASS_MAPPING = {
    "Tomato": "tomato",
    "Cucumber": "cucumber/cuke",
    "Bell pepper": "bell pepper/capsicum",
    "Carrot": "carrot",
    "Onion": "onion",
    "Potato": "potato",
    "Broccoli": "broccoli",
    "Garlic": "garlic/ail",
    "Eggplant": "eggplant/aubergine",
    "Zucchini": "zucchini/courgette",
    "Apple": "apple",
    "Banana": "banana",
    "Orange": "orange/orange fruit",
    "Lemon": "lemon",
    "Strawberry": "strawberry",
    "Grape": "grape",
    "Watermelon": "watermelon",
    "Pear": "pear",
    "Peach": "peach",
    "Kiwi": "kiwi fruit",
}

# Русские названия
RUSSIAN_NAMES = {
    "tomato": "помидор",
    "cucumber/cuke": "огурец",
    "bell pepper/capsicum": "болгарский перец",
    "carrot": "морковь",
    "onion": "лук",
    "potato": "картофель",
    "broccoli": "брокколи",
    "garlic/ail": "чеснок",
    "eggplant/aubergine": "баклажан",
    "zucchini/courgette": "кабачок",
    "apple": "яблоко",
    "banana": "банан",
    "orange/orange fruit": "апельсин",
    "lemon": "лимон",
    "strawberry": "клубника",
    "grape": "виноград",
    "watermelon": "арбуз",
    "pear": "груша",
    "peach": "персик",
    "kiwi fruit": "киви",
}

OUTPUT_DIR = Path("openimages_top20")
MAX_SAMPLES_PER_CLASS = 500  # 500 на класс = 10,000 всего

def download_openimages():
    """Скачивание данных из Open Images v7"""
    
    print("="*60)
    print("СКАЧИВАНИЕ OPEN IMAGES V7 - ТОП-20 КЛАССОВ")
    print("="*60)
    print(f"Классов: {len(OPEN_IMAGES_CLASSES)}")
    print(f"Изображений на класс: {MAX_SAMPLES_PER_CLASS}")
    print(f"Всего изображений: ~{len(OPEN_IMAGES_CLASSES) * MAX_SAMPLES_PER_CLASS}")
    print()
    
    # Создаём папки
    OUTPUT_DIR.mkdir(exist_ok=True)
    
    all_samples = []
    
    for split in ["train", "validation"]:
        # Для train берём 400, для val - 100
        max_per_split = 400 if split == "train" else 100
        
        print(f"\n{'='*60}")
        print(f"SPLIT: {split.upper()} (по {max_per_split} на класс)")
        print(f"{'='*60}")
        
        try:
            # Скачиваем датасет
            dataset = foz.load_zoo_dataset(
                "open-images-v7",
                split=split,
                label_types=["detections"],
                classes=OPEN_IMAGES_CLASSES,
                max_samples=max_per_split * len(OPEN_IMAGES_CLASSES),
                shuffle=True,
                seed=42,
                dataset_name=f"openimages_top20_{split}"
            )
            
            print(f"\n✓ Скачано: {len(dataset)} изображений")
            
            # Экспорт в YOLO формат
            export_dir = OUTPUT_DIR / split
            export_dir.mkdir(exist_ok=True)
            
            print(f"Экспорт в YOLO формат: {export_dir}")
            
            dataset.export(
                export_dir=str(export_dir),
                dataset_type=fo.types.YOLOv5Dataset,
                label_field="detections",
                classes=OPEN_IMAGES_CLASSES,
                split="val"  # FiftyOne экспортирует в подпапку val/
            )
            
            print(f"✓ Экспорт завершён")
            
            all_samples.append(len(dataset))
            
            # Удаляем датасет из FiftyOne чтобы освободить память
            fo.delete_dataset(f"openimages_top20_{split}")
            
        except Exception as e:
            print(f"❌ Ошибка при скачивании {split}: {e}")
            continue
    
    print("\n" + "="*60)
    print("СКАЧИВАНИЕ ЗАВЕРШЕНО")
    print("="*60)
    print(f"Train: ~{all_samples[0] if len(all_samples) > 0 else 0} изображений")
    print(f"Val: ~{all_samples[1] if len(all_samples) > 1 else 0} изображений")
    print(f"Всего: ~{sum(all_samples)} изображений")
    print(f"\nДанные сохранены в: {OUTPUT_DIR}")
    
    # Создаём маппинг классов
    class_list = [CLASS_MAPPING[cls] for cls in OPEN_IMAGES_CLASSES]
    
    # Сохраняем список классов
    classes_file = OUTPUT_DIR / "classes.txt"
    with open(classes_file, 'w', encoding='utf-8') as f:
        for cls in class_list:
            f.write(f"{cls}\n")
    
    print(f"✓ Список классов: {classes_file}")
    
    # Сохраняем русские названия
    labels_file = OUTPUT_DIR / "detection_labels_top20.txt"
    with open(labels_file, 'w', encoding='utf-8') as f:
        for cls in class_list:
            russian = RUSSIAN_NAMES.get(cls, cls)
            f.write(f"{russian}\n")
    
    print(f"✓ Русские названия: {labels_file}")
    
    print("\nТеперь запустите:")
    print("1. python filter_top_classes.py  # Фильтрация старого датасета")
    print("2. python combine_top20_datasets.py  # Объединение старого + нового")
    print("3. python train_yolov8s_top20.py  # Обучение YOLOv8s")

if __name__ == '__main__':
    download_openimages()

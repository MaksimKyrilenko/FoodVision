"""
Конвертация классификационного датасета Kaggle в формат YOLO detection.
Для каждого изображения создаётся .txt файл с одним bounding box на весь кадр.
"""
import os
import shutil
from pathlib import Path
from PIL import Image

def convert_kaggle_to_yolo(kaggle_root, output_root, class_mapping):
    """
    Конвертирует классификационный датасет в YOLO detection формат.
    
    Args:
        kaggle_root: Путь к Kaggle датасету (fruit-and-vegetable-image-recognition)
        output_root: Путь для сохранения YOLO датасета
        class_mapping: Словарь {kaggle_class_name: yolo_class_id}
    """
    kaggle_root = Path(kaggle_root)
    output_root = Path(output_root)
    
    # Создаём структуру папок
    for split in ['train', 'validation']:
        (output_root / 'images' / split).mkdir(parents=True, exist_ok=True)
        (output_root / 'labels' / split).mkdir(parents=True, exist_ok=True)
    
    stats = {'train': 0, 'validation': 0, 'skipped': 0}
    
    # Обрабатываем train и validation
    for split in ['train', 'validation']:
        split_path = kaggle_root / split
        
        if not split_path.exists():
            print(f"⚠ Папка не найдена: {split_path}")
            continue
        
        print(f"\n{'='*60}")
        print(f"Обработка: {split}")
        print(f"{'='*60}")
        
        # Проходим по папкам классов
        for class_folder in sorted(split_path.iterdir()):
            if not class_folder.is_dir():
                continue
            
            class_name = class_folder.name.lower()
            
            # Проверяем, есть ли класс в маппинге
            if class_name not in class_mapping:
                print(f"⚠ Пропускаем класс: {class_name} (нет в маппинге)")
                continue
            
            class_id = class_mapping[class_name]
            
            # Обрабатываем изображения в классе
            image_files = list(class_folder.glob('*.jpg')) + \
                         list(class_folder.glob('*.jpeg')) + \
                         list(class_folder.glob('*.png'))
            
            print(f"  {class_name} (id={class_id}): {len(image_files)} изображений")
            
            for img_path in image_files:
                try:
                    # Проверяем, что изображение валидное
                    img = Image.open(img_path)
                    img.verify()
                    
                    # Копируем изображение
                    new_img_name = f"{class_name}_{img_path.name}"
                    new_img_path = output_root / 'images' / split / new_img_name
                    shutil.copy2(img_path, new_img_path)
                    
                    # Создаём .txt файл с bounding box на весь кадр
                    # Формат YOLO: class_id center_x center_y width height (нормализованные 0-1)
                    # Весь кадр = центр (0.5, 0.5), размер (1.0, 1.0)
                    label_path = output_root / 'labels' / split / f"{new_img_name.rsplit('.', 1)[0]}.txt"
                    with open(label_path, 'w') as f:
                        f.write(f"{class_id} 0.5 0.5 1.0 1.0\n")
                    
                    stats[split] += 1
                    
                except Exception as e:
                    print(f"    ❌ Ошибка обработки {img_path.name}: {e}")
                    stats['skipped'] += 1
    
    print(f"\n{'='*60}")
    print(f"СТАТИСТИКА КОНВЕРТАЦИИ")
    print(f"{'='*60}")
    print(f"Train: {stats['train']} изображений")
    print(f"Validation: {stats['validation']} изображений")
    print(f"Пропущено: {stats['skipped']}")
    print(f"Всего: {stats['train'] + stats['validation']}")
    
    return stats


def create_class_mapping(lvis_yaml_path):
    """
    Создаёт точный маппинг классов Kaggle → LVIS class_id.
    
    Args:
        lvis_yaml_path: Путь к data.yaml LVIS датасета
    
    Returns:
        dict: {kaggle_class_name: lvis_class_id}
    """
    import yaml
    
    # Загружаем классы LVIS
    with open(lvis_yaml_path, 'r') as f:
        lvis_data = yaml.safe_load(f)
    
    lvis_classes = lvis_data['names']
    
    # ТОЧНЫЙ МАППИНГ на основе реальных папок Kaggle
    # Kaggle папка → LVIS class_id
    MANUAL_MAPPING = {
        # Прямые совпадения (есть в обоих датасетах)
        'apple': 1,
        'banana': 6,
        'carrot': 14,
        'cauliflower': 15,
        'cucumber': 24,  # cucumber/cuke в LVIS
        'eggplant': 26,
        'garlic': 28,
        'ginger': 29,
        'kiwi': 36,  # kiwi fruit в LVIS
        'lemon': 37,
        'lettuce': 38,
        'onion': 43,
        'orange': 44,  # orange/orange fruit в LVIS
        'pear': 48,
        'pineapple': 51,
        'potato': 52,
        'tomato': 59,
        'turnip': 60,
        'watermelon': 61,
        
        # Специальные маппинги (разные названия)
        'bell pepper': 8,  # bell pepper/capsicum в LVIS
        'capsicum': 8,     # то же самое
        'chilli pepper': 20,  # chili/chili pepper в LVIS
        'jalepeno': 20,    # тоже chili
        'paprika': 8,      # это тоже bell pepper
        'corn': 23,        # edible corn/corn/maize в LVIS
        'sweetcorn': 23,   # то же самое
        'grapes': 32,      # grape в LVIS (единственное число)
        'peas': 46,        # pea/pea food в LVIS
        'raddish': 55,     # radish/daikon в LVIS (опечатка в Kaggle)
        'sweetpotato': 58, # sweet potato в LVIS
        
        # ПРОПУСКАЕМ (нет в LVIS):
        # 'beetroot' - нет в LVIS (radish это редис, не свёкла!)
        # 'cabbage' - нет в LVIS (brussels sprouts это брюссельская, не белокочанная!)
        # 'mango' - нет в LVIS
        # 'pomegranate' - нет в LVIS
        # 'soy beans' - нет в LVIS
        # 'spinach' - нет в LVIS (lettuce это салат, не шпинат!)
    }
    
    # Проверяем валидность маппинга
    print("\nПроверка маппинга:")
    for kaggle_name, class_id in MANUAL_MAPPING.items():
        if class_id in lvis_classes:
            lvis_name = lvis_classes[class_id]
            print(f"  ✓ {kaggle_name:20s} → class_id {class_id:2d} ({lvis_name})")
        else:
            print(f"  ❌ {kaggle_name:20s} → class_id {class_id:2d} (НЕ НАЙДЕН В LVIS!)")
    
    return MANUAL_MAPPING


def main():
    print("="*60)
    print("КОНВЕРТАЦИЯ KAGGLE ДАТАСЕТА В YOLO ФОРМАТ")
    print("="*60)
    
    # Пути
    kaggle_root = Path('kaggle_fruits_vegetables')
    lvis_yaml = Path('LVIS_Fruits_And_Vegetables/data.yaml')
    output_root = Path('kaggle_yolo_format')
    
    # Проверяем наличие Kaggle датасета
    if not kaggle_root.exists():
        print(f"❌ Kaggle датасет не найден: {kaggle_root}")
        print(f"Скачайте датасет и распакуйте в папку: {kaggle_root}")
        return
    
    # Проверяем наличие LVIS data.yaml
    if not lvis_yaml.exists():
        print(f"❌ LVIS data.yaml не найден: {lvis_yaml}")
        return
    
    # Создаём маппинг классов
    print("\nСоздание маппинга классов...")
    class_mapping = create_class_mapping(lvis_yaml)
    
    print(f"\nНайдено совпадений: {len(class_mapping)}")
    print("Маппинг классов:")
    for kaggle_name, class_id in sorted(class_mapping.items()):
        print(f"  {kaggle_name} → class_id {class_id}")
    
    # Конвертируем датасет
    stats = convert_kaggle_to_yolo(kaggle_root, output_root, class_mapping)
    
    print(f"\n{'='*60}")
    print(f"✓ КОНВЕРТАЦИЯ ЗАВЕРШЕНА")
    print(f"{'='*60}")
    print(f"Результат сохранён в: {output_root}")
    print(f"\nСтруктура:")
    print(f"  {output_root}/images/train/")
    print(f"  {output_root}/images/validation/")
    print(f"  {output_root}/labels/train/")
    print(f"  {output_root}/labels/validation/")


if __name__ == '__main__':
    main()

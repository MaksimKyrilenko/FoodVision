"""
Фильтрация датасета - оставляем только топ-N классов
Это увеличит количество изображений на класс и повысит точность модели
"""

import os
import shutil
import yaml
from pathlib import Path
from collections import Counter

# Топ-20 самых популярных продуктов
TOP_CLASSES = {
    # Овощи
    'tomato': 59,
    'cucumber/cuke': 24,
    'bell pepper/capsicum': 8,
    'carrot': 14,
    'onion': 43,
    'potato': 52,
    'broccoli': 11,
    'garlic/ail': 28,
    'eggplant/aubergine': 26,
    'zucchini/courgette': 62,
    
    # Фрукты
    'apple': 1,
    'banana': 6,
    'orange/orange fruit': 44,
    'lemon': 37,
    'strawberry': 57,
    'grape': 32,
    'watermelon': 61,
    'pear': 48,
    'peach': 47,
    'kiwi fruit': 36,
}

# Русские названия для labels.txt
RUSSIAN_NAMES = {
    59: 'помидор',
    24: 'огурец',
    8: 'болгарский перец',
    14: 'морковь',
    43: 'лук',
    52: 'картофель',
    11: 'брокколи',
    28: 'чеснок',
    26: 'баклажан',
    62: 'кабачок',
    1: 'яблоко',
    6: 'банан',
    44: 'апельсин',
    37: 'лимон',
    57: 'клубника',
    32: 'виноград',
    61: 'арбуз',
    48: 'груша',
    47: 'персик',
    36: 'киви',
}

def load_class_names(yaml_path):
    """Загрузка названий классов из data.yaml"""
    with open(yaml_path, 'r', encoding='utf-8') as f:
        data = yaml.safe_load(f)
    return data['names']

def filter_labels_file(label_path, old_to_new_mapping):
    """
    Фильтрация файла разметки - оставляем только нужные классы
    и переназначаем ID классов (0, 1, 2, ...)
    """
    if not os.path.exists(label_path):
        return False
    
    filtered_lines = []
    with open(label_path, 'r') as f:
        for line in f:
            parts = line.strip().split()
            if len(parts) >= 5:
                old_class_id = int(parts[0])
                if old_class_id in old_to_new_mapping:
                    # Заменяем старый ID на новый
                    new_class_id = old_to_new_mapping[old_class_id]
                    parts[0] = str(new_class_id)
                    filtered_lines.append(' '.join(parts))
    
    # Если остались объекты, сохраняем файл
    if filtered_lines:
        with open(label_path, 'w') as f:
            f.write('\n'.join(filtered_lines) + '\n')
        return True
    else:
        # Если все объекты отфильтрованы, удаляем файл
        os.remove(label_path)
        return False

def filter_dataset(source_dir, output_dir, top_classes):
    """Фильтрация датасета - копируем только изображения с нужными классами"""
    
    source_path = Path(source_dir)
    output_path = Path(output_dir)
    
    # Загружаем старые названия классов
    yaml_path = source_path / 'data.yaml'
    old_class_names = load_class_names(yaml_path)
    
    # Создаём маппинг старых ID → новых ID
    old_to_new = {}
    new_class_names = {}
    new_id = 0
    
    for class_name, old_id in top_classes.items():
        old_to_new[old_id] = new_id
        new_class_names[new_id] = class_name
        new_id += 1
    
    print(f"Фильтруем {len(old_class_names)} классов → {len(new_class_names)} классов")
    print(f"Старые ID: {sorted(old_to_new.keys())}")
    print(f"Новые ID: {sorted(new_class_names.keys())}")
    
    # Создаём структуру папок
    for split in ['train', 'val']:
        (output_path / 'images' / split).mkdir(parents=True, exist_ok=True)
        (output_path / 'labels' / split).mkdir(parents=True, exist_ok=True)
    
    stats = {'train': 0, 'val': 0}
    
    # Обрабатываем train и val
    for split in ['train', 'val']:
        print(f"\nОбработка {split}...")
        
        images_dir = source_path / 'images' / split
        labels_dir = source_path / 'labels' / split
        
        if not images_dir.exists():
            print(f"  Папка {images_dir} не найдена, пропускаем")
            continue
        
        image_files = list(images_dir.glob('*.jpg')) + list(images_dir.glob('*.png'))
        print(f"  Найдено изображений: {len(image_files)}")
        
        kept = 0
        for img_path in image_files:
            label_path = labels_dir / (img_path.stem + '.txt')
            
            if not label_path.exists():
                continue
            
            # Копируем label файл во временную папку
            temp_label = output_path / 'labels' / split / label_path.name
            shutil.copy2(label_path, temp_label)
            
            # Фильтруем и переназначаем классы
            if filter_labels_file(temp_label, old_to_new):
                # Если остались объекты, копируем изображение
                shutil.copy2(img_path, output_path / 'images' / split / img_path.name)
                kept += 1
            else:
                # Если все объекты отфильтрованы, не копируем изображение
                pass
        
        stats[split] = kept
        print(f"  Сохранено: {kept} изображений")
    
    # Создаём новый data.yaml
    new_yaml = {
        'path': str(output_path.absolute()),
        'train': 'images/train',
        'val': 'images/val',
        'nc': len(new_class_names),
        'names': new_class_names
    }
    
    with open(output_path / 'data.yaml', 'w', encoding='utf-8') as f:
        yaml.dump(new_yaml, f, allow_unicode=True, sort_keys=False)
    
    print(f"\n{'='*60}")
    print(f"ГОТОВО!")
    print(f"{'='*60}")
    print(f"Train: {stats['train']} изображений")
    print(f"Val: {stats['val']} изображений")
    print(f"Классов: {len(new_class_names)}")
    print(f"Среднее на класс: {(stats['train'] + stats['val']) / len(new_class_names):.0f}")
    print(f"\nДатасет сохранён в: {output_path}")
    
    # Создаём labels.txt для Android
    labels_txt_path = output_path / 'detection_labels_top20.txt'
    with open(labels_txt_path, 'w', encoding='utf-8') as f:
        for i in range(len(new_class_names)):
            russian_name = RUSSIAN_NAMES.get(list(old_to_new.keys())[i], new_class_names[i])
            f.write(f"{russian_name}\n")
    
    print(f"Labels для Android: {labels_txt_path}")
    
    return stats

if __name__ == '__main__':
    source = 'combined_dataset'
    output = 'combined_dataset_top20'
    
    print("Фильтрация датасета - оставляем топ-20 классов")
    print("="*60)
    
    stats = filter_dataset(source, output, TOP_CLASSES)
    
    print("\nТеперь запустите обучение:")
    print("python train_yolov8n_top20.py")

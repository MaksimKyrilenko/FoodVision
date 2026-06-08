"""
Объединение отфильтрованного LVIS+Kaggle датасета с новыми данными Open Images
Итого: ~15,000-20,000 изображений на 20 классов
"""

import os
import shutil
import yaml
from pathlib import Path
from collections import Counter

def combine_datasets():
    """Объединение датасетов"""
    
    # Источники
    filtered_dataset = Path("combined_dataset_top20")  # Отфильтрованный старый датасет
    openimages_dataset = Path("openimages_top20")      # Новые данные Open Images
    
    # Выход
    output_dataset = Path("final_top20_dataset")
    
    print("="*60)
    print("ОБЪЕДИНЕНИЕ ДАТАСЕТОВ")
    print("="*60)
    
    # Проверка существования
    if not filtered_dataset.exists():
        print(f"❌ Не найден: {filtered_dataset}")
        print("Сначала запустите: python filter_top_classes.py")
        return
    
    if not openimages_dataset.exists():
        print(f"❌ Не найден: {openimages_dataset}")
        print("Сначала запустите: python download_top20_openimages.py")
        return
    
    # Создаём структуру
    for split in ['train', 'val']:
        (output_dataset / 'images' / split).mkdir(parents=True, exist_ok=True)
        (output_dataset / 'labels' / split).mkdir(parents=True, exist_ok=True)
    
    stats = {'train': {'filtered': 0, 'openimages': 0}, 
             'val': {'filtered': 0, 'openimages': 0}}
    
    # Копируем отфильтрованный датасет
    print("\n1. Копирование отфильтрованного датасета...")
    for split in ['train', 'val']:
        src_images = filtered_dataset / 'images' / split
        src_labels = filtered_dataset / 'labels' / split
        
        if not src_images.exists():
            print(f"  ⚠ Пропуск {split} - папка не найдена")
            continue
        
        dst_images = output_dataset / 'images' / split
        dst_labels = output_dataset / 'labels' / split
        
        # Копируем изображения
        for img_file in src_images.glob('*'):
            if img_file.suffix.lower() in ['.jpg', '.png', '.jpeg']:
                shutil.copy2(img_file, dst_images / img_file.name)
                stats[split]['filtered'] += 1
        
        # Копируем labels
        for label_file in src_labels.glob('*.txt'):
            shutil.copy2(label_file, dst_labels / label_file.name)
        
        print(f"  ✓ {split}: {stats[split]['filtered']} изображений")
    
    # Копируем Open Images данные
    print("\n2. Копирование Open Images данных...")
    for split in ['train', 'validation']:
        # Open Images экспортирует в подпапку val/
        src_base = openimages_dataset / split / 'val'
        
        if not src_base.exists():
            print(f"  ⚠ Пропуск {split} - папка не найдена")
            continue
        
        src_images = src_base / 'images'
        src_labels = src_base / 'labels'
        
        # Определяем куда копировать (train → train, validation → val)
        dst_split = 'train' if split == 'train' else 'val'
        dst_images = output_dataset / 'images' / dst_split
        dst_labels = output_dataset / 'labels' / dst_split
        
        count = 0
        
        # Копируем с префиксом oi_ чтобы избежать конфликтов имён
        if src_images.exists():
            for img_file in src_images.glob('*'):
                if img_file.suffix.lower() in ['.jpg', '.png', '.jpeg']:
                    new_name = f"oi_{img_file.name}"
                    shutil.copy2(img_file, dst_images / new_name)
                    count += 1
        
        if src_labels.exists():
            for label_file in src_labels.glob('*.txt'):
                new_name = f"oi_{label_file.name}"
                shutil.copy2(label_file, dst_labels / new_name)
        
        stats[dst_split]['openimages'] = count
        print(f"  ✓ {split} → {dst_split}: {count} изображений")
    
    # Создаём data.yaml
    print("\n3. Создание data.yaml...")
    
    # Загружаем список классов из отфильтрованного датасета
    with open(filtered_dataset / 'data.yaml', 'r', encoding='utf-8') as f:
        filtered_yaml = yaml.safe_load(f)
    
    new_yaml = {
        'path': str(output_dataset.absolute()),
        'train': 'images/train',
        'val': 'images/val',
        'nc': filtered_yaml['nc'],
        'names': filtered_yaml['names']
    }
    
    with open(output_dataset / 'data.yaml', 'w', encoding='utf-8') as f:
        yaml.dump(new_yaml, f, allow_unicode=True, sort_keys=False)
    
    print(f"  ✓ data.yaml создан")
    
    # Копируем labels для Android
    labels_src = filtered_dataset / 'detection_labels_top20.txt'
    if labels_src.exists():
        shutil.copy2(labels_src, output_dataset / 'detection_labels_top20.txt')
        print(f"  ✓ Labels скопированы")
    
    # Итоговая статистика
    total_train = stats['train']['filtered'] + stats['train']['openimages']
    total_val = stats['val']['filtered'] + stats['val']['openimages']
    total = total_train + total_val
    
    print("\n" + "="*60)
    print("ОБЪЕДИНЕНИЕ ЗАВЕРШЕНО")
    print("="*60)
    print(f"\nTrain:")
    print(f"  - Отфильтрованный датасет: {stats['train']['filtered']}")
    print(f"  - Open Images: {stats['train']['openimages']}")
    print(f"  - Всего: {total_train}")
    
    print(f"\nVal:")
    print(f"  - Отфильтрованный датасет: {stats['val']['filtered']}")
    print(f"  - Open Images: {stats['val']['openimages']}")
    print(f"  - Всего: {total_val}")
    
    print(f"\nИтого: {total} изображений")
    print(f"Классов: {new_yaml['nc']}")
    print(f"Среднее на класс: {total / new_yaml['nc']:.0f}")
    
    print(f"\nДатасет сохранён в: {output_dataset}")
    
    print("\nТеперь запустите обучение:")
    print("python train_yolov8s_top20.py")

if __name__ == '__main__':
    combine_datasets()

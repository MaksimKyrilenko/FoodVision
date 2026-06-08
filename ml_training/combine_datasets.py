"""
Объединение LVIS и Kaggle датасетов в один combined_dataset.
"""
import os
import shutil
import yaml
from pathlib import Path
from collections import defaultdict

def combine_datasets(lvis_root, kaggle_yolo_root, output_root):
    """
    Объединяет два YOLO датасета в один.
    
    Args:
        lvis_root: Путь к LVIS датасету
        kaggle_yolo_root: Путь к конвертированному Kaggle датасету
        output_root: Путь для объединённого датасета
    """
    lvis_root = Path(lvis_root)
    kaggle_yolo_root = Path(kaggle_yolo_root)
    output_root = Path(output_root)
    
    # Создаём структуру папок
    for split in ['train', 'val']:
        (output_root / 'images' / split).mkdir(parents=True, exist_ok=True)
        (output_root / 'labels' / split).mkdir(parents=True, exist_ok=True)
    
    stats = defaultdict(int)
    
    print("="*60)
    print("ОБЪЕДИНЕНИЕ ДАТАСЕТОВ")
    print("="*60)
    
    # 1. Копируем LVIS датасет
    print("\n1. Копирование LVIS датасета...")
    
    # LVIS train (вложенная папка train/train/)
    lvis_train_images = lvis_root / 'images' / 'train' / 'train'
    lvis_train_labels = lvis_root / 'labels' / 'train' / 'train'
    
    if lvis_train_images.exists():
        for img_file in lvis_train_images.glob('*'):
            if img_file.suffix.lower() in ['.jpg', '.jpeg', '.png']:
                # Копируем изображение
                shutil.copy2(img_file, output_root / 'images' / 'train' / f"lvis_{img_file.name}")
                
                # Копируем метку
                label_file = lvis_train_labels / f"{img_file.stem}.txt"
                if label_file.exists():
                    shutil.copy2(label_file, output_root / 'labels' / 'train' / f"lvis_{img_file.stem}.txt")
                    stats['lvis_train'] += 1
    else:
        print(f"  ⚠ Папка не найдена: {lvis_train_images}")
    
    # LVIS val (test в LVIS → val в combined, БЕЗ вложенности)
    lvis_val_images = lvis_root / 'images' / 'test'
    lvis_val_labels = lvis_root / 'labels' / 'test'
    
    if lvis_val_images.exists():
        for img_file in lvis_val_images.glob('*'):
            if img_file.suffix.lower() in ['.jpg', '.jpeg', '.png']:
                shutil.copy2(img_file, output_root / 'images' / 'val' / f"lvis_{img_file.name}")
                
                label_file = lvis_val_labels / f"{img_file.stem}.txt"
                if label_file.exists():
                    shutil.copy2(label_file, output_root / 'labels' / 'val' / f"lvis_{img_file.stem}.txt")
                    stats['lvis_val'] += 1
    
    print(f"  ✓ LVIS train: {stats['lvis_train']} изображений")
    print(f"  ✓ LVIS val: {stats['lvis_val']} изображений")
    
    # 2. Копируем Kaggle датасет
    print("\n2. Копирование Kaggle датасета...")
    
    # Kaggle train
    kaggle_train_images = kaggle_yolo_root / 'images' / 'train'
    kaggle_train_labels = kaggle_yolo_root / 'labels' / 'train'
    
    if kaggle_train_images.exists():
        for img_file in kaggle_train_images.glob('*'):
            if img_file.suffix.lower() in ['.jpg', '.jpeg', '.png']:
                shutil.copy2(img_file, output_root / 'images' / 'train' / f"kaggle_{img_file.name}")
                
                label_file = kaggle_train_labels / f"{img_file.stem}.txt"
                if label_file.exists():
                    shutil.copy2(label_file, output_root / 'labels' / 'train' / f"kaggle_{img_file.stem}.txt")
                    stats['kaggle_train'] += 1
    
    # Kaggle validation
    kaggle_val_images = kaggle_yolo_root / 'images' / 'validation'
    kaggle_val_labels = kaggle_yolo_root / 'labels' / 'validation'
    
    if kaggle_val_images.exists():
        for img_file in kaggle_val_images.glob('*'):
            if img_file.suffix.lower() in ['.jpg', '.jpeg', '.png']:
                shutil.copy2(img_file, output_root / 'images' / 'val' / f"kaggle_{img_file.name}")
                
                label_file = kaggle_val_labels / f"{img_file.stem}.txt"
                if label_file.exists():
                    shutil.copy2(label_file, output_root / 'labels' / 'val' / f"kaggle_{img_file.stem}.txt")
                    stats['kaggle_val'] += 1
    
    print(f"  ✓ Kaggle train: {stats['kaggle_train']} изображений")
    print(f"  ✓ Kaggle val: {stats['kaggle_val']} изображений")
    
    # 3. Создаём data.yaml
    print("\n3. Создание data.yaml...")
    
    # Загружаем классы из LVIS
    lvis_yaml_path = lvis_root / 'data.yaml'
    with open(lvis_yaml_path, 'r') as f:
        lvis_data = yaml.safe_load(f)
    
    # Создаём data.yaml для объединённого датасета
    combined_data = {
        'path': str(output_root.absolute()),
        'train': 'images/train',
        'val': 'images/val',
        'nc': len(lvis_data['names']),
        'names': lvis_data['names']
    }
    
    yaml_path = output_root / 'data.yaml'
    with open(yaml_path, 'w') as f:
        yaml.dump(combined_data, f, default_flow_style=False, sort_keys=False)
    
    print(f"  ✓ data.yaml создан: {yaml_path}")
    print(f"  Классов: {combined_data['nc']}")
    
    # Статистика
    print(f"\n{'='*60}")
    print(f"СТАТИСТИКА ОБЪЕДИНЕНИЯ")
    print(f"{'='*60}")
    print(f"Train:")
    print(f"  LVIS: {stats['lvis_train']}")
    print(f"  Kaggle: {stats['kaggle_train']}")
    print(f"  Всего: {stats['lvis_train'] + stats['kaggle_train']}")
    print(f"\nValidation:")
    print(f"  LVIS: {stats['lvis_val']}")
    print(f"  Kaggle: {stats['kaggle_val']}")
    print(f"  Всего: {stats['lvis_val'] + stats['kaggle_val']}")
    print(f"\nИтого: {sum(stats.values())} изображений")
    
    return stats


def main():
    print("="*60)
    print("ОБЪЕДИНЕНИЕ LVIS И KAGGLE ДАТАСЕТОВ")
    print("="*60)
    
    # Пути
    lvis_root = Path('LVIS_Fruits_And_Vegetables')
    kaggle_yolo_root = Path('kaggle_yolo_format')
    output_root = Path('combined_dataset')
    
    # Проверяем наличие датасетов
    if not lvis_root.exists():
        print(f"❌ LVIS датасет не найден: {lvis_root}")
        return
    
    if not kaggle_yolo_root.exists():
        print(f"❌ Kaggle YOLO датасет не найден: {kaggle_yolo_root}")
        print(f"Сначала запустите: python convert_kaggle_to_yolo.py")
        return
    
    # Объединяем датасеты
    stats = combine_datasets(lvis_root, kaggle_yolo_root, output_root)
    
    print(f"\n{'='*60}")
    print(f"✓ ОБЪЕДИНЕНИЕ ЗАВЕРШЕНО")
    print(f"{'='*60}")
    print(f"Результат: {output_root}")
    print(f"\nСтруктура:")
    print(f"  {output_root}/images/train/  ({stats['lvis_train'] + stats['kaggle_train']} изображений)")
    print(f"  {output_root}/images/val/    ({stats['lvis_val'] + stats['kaggle_val']} изображений)")
    print(f"  {output_root}/labels/train/")
    print(f"  {output_root}/labels/val/")
    print(f"  {output_root}/data.yaml")
    print(f"\nТеперь можно запустить дообучение:")
    print(f"  python finetune_detection.py")


if __name__ == '__main__':
    main()

"""
Добавление данных Open Images в combined_dataset с переиндексацией классов
"""
import shutil
import yaml
from pathlib import Path

print("="*60)
print("ДОБАВЛЕНИЕ OPEN IMAGES В COMBINED DATASET")
print("="*60)

openimages_train = Path("openimages_yolo/train")
openimages_val   = Path("openimages_yolo/validation")
combined         = Path("combined_dataset")

# Проверяем наличие данных
if not openimages_train.exists():
    print("❌ Папка openimages_yolo/train не найдена")
    print("Сначала запустите: python download_openimages.py")
    exit(1)

# Читаем классы из Open Images yaml
oi_yaml = list(openimages_train.glob("*.yaml"))[0]
print(f"\nЧтение Open Images классов из: {oi_yaml}")
with open(oi_yaml) as f:
    oi_data = yaml.safe_load(f)
oi_classes = oi_data["names"]  # список классов Open Images

print(f"Open Images классы ({len(oi_classes)}): {oi_classes}")

# Читаем классы combined_dataset
combined_yaml = combined / "data.yaml"
print(f"\nЧтение combined классов из: {combined_yaml}")
with open(combined_yaml) as f:
    combined_data = yaml.safe_load(f)
combined_classes = combined_data["names"]  # dict {id: name}

print(f"Combined классы: {len(combined_classes)}")

# Строим маппинг Open Images class_id → combined class_id
print("\n" + "="*60)
print("МАППИНГ КЛАССОВ")
print("="*60)

oi_to_combined = {}

# oi_classes это dict {id: name}, нужно итерировать по items()
for oi_id, oi_name in oi_classes.items():
    oi_lower = oi_name.lower()
    
    for c_id, c_name in combined_classes.items():
        c_lower = c_name.lower()
        c_first = c_lower.split("/")[0]
        
        # Проверяем совпадения
        if (oi_lower in c_lower or 
            c_first in oi_lower or
            oi_lower == c_first or
            (oi_lower == "bell pepper" and "bell pepper" in c_lower) or
            (oi_lower == "eggplant" and "eggplant" in c_lower)):
            oi_to_combined[oi_id] = c_id
            print(f"  ✓ OI '{oi_name}' (id={oi_id}) → combined '{c_name}' (id={c_id})")
            break

print(f"\nСопоставлено классов: {len(oi_to_combined)} из {len(oi_classes)}")

# Ручные исправления автоматического маппинга
MANUAL_OVERRIDES = {
    5: 47,   # Peach (id=5) → peach (id=47), не pea (id=46)
    7: 44,   # Orange (id=7) → orange/orange fruit (id=44), не mandarin (id=40)
    4: 57,   # Strawberry (id=4) → strawberry строчный (id=57), не Strawberry (id=30)
    9: 59,   # Tomato (id=9) → tomato строчный (id=59), не Tomato (id=35)
    11: 61,  # Watermelon (id=11) → watermelon (id=61), не melon (id=41)
    # Mango (id=8) — нет точного соответствия в LVIS, пропускаем (автомаппинг не найдет)
}

oi_to_combined.update(MANUAL_OVERRIDES)

print("\nПрименены ручные исправления:")
for oi_id, c_id in MANUAL_OVERRIDES.items():
    oi_name = oi_classes[oi_id]
    c_name = combined_classes[c_id]
    print(f"  ✓ OI '{oi_name}' (id={oi_id}) → combined '{c_name}' (id={c_id})")

print(f"\nИтого сопоставлено: {len(oi_to_combined)} классов")

if len(oi_to_combined) == 0:
    print("❌ Не удалось сопоставить ни одного класса!")
    exit(1)

def copy_with_remap(src_images, src_labels, dst_images, dst_labels, prefix):
    """Копирует изображения и переиндексирует метки"""
    count = 0
    skipped = 0
    
    for img in src_images.glob("*"):
        if img.suffix.lower() not in [".jpg", ".jpeg", ".png"]:
            continue
        
        label = src_labels / f"{img.stem}.txt"
        if not label.exists():
            skipped += 1
            continue
        
        # Переписываем label с новыми class_id
        new_lines = []
        with open(label) as f:
            for line in f:
                parts = line.strip().split()
                if not parts:
                    continue
                oi_id = int(parts[0])
                if oi_id not in oi_to_combined:
                    continue
                new_id = oi_to_combined[oi_id]
                new_lines.append(f"{new_id} {' '.join(parts[1:])}")
        
        if not new_lines:
            skipped += 1
            continue
        
        # Копируем изображение
        new_name = f"{prefix}_{img.name}"
        shutil.copy2(img, dst_images / new_name)
        
        # Сохраняем label
        with open(dst_labels / f"{prefix}_{img.stem}.txt", "w") as f:
            f.write("\n".join(new_lines))
        
        count += 1
    
    return count, skipped

# Train
print("\n" + "="*60)
print("КОПИРОВАНИЕ TRAIN")
print("="*60)
n_train, skip_train = copy_with_remap(
    openimages_train / "images" / "val",  # FiftyOne экспортирует в val подпапку
    openimages_train / "labels" / "val",
    combined / "images" / "train",
    combined / "labels" / "train",
    prefix="oi"
)
print(f"✓ Train добавлено: {n_train} изображений")
print(f"  Пропущено: {skip_train}")

# Val
print("\n" + "="*60)
print("КОПИРОВАНИЕ VAL")
print("="*60)
n_val, skip_val = copy_with_remap(
    openimages_val / "images" / "val",  # FiftyOne экспортирует в val подпапку
    openimages_val / "labels" / "val",
    combined / "images" / "val",
    combined / "labels" / "val",
    prefix="oi"
)
print(f"✓ Val добавлено: {n_val} изображений")
print(f"  Пропущено: {skip_val}")

print("\n" + "="*60)
print("✓✓✓ ГОТОВО ✓✓✓")
print("="*60)
print(f"\nДобавлено всего: {n_train + n_val} изображений")
print(f"  Train: {n_train}")
print(f"  Val: {n_val}")
print("\nСледующий шаг:")
print("  python finetune_detection.py")

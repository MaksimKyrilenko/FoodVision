package com.example.diplom.utils

/**
 * Переводы названий ингредиентов с английского на русский
 * 50 классов: 25 овощей + 25 фруктов
 */
object FoodTranslations {
    
    private val translations = mapOf(
        // Овощи (25)
        "potato" to "Картофель",
        "carrot" to "Морковь",
        "onion" to "Лук репчатый",
        "garlic" to "Чеснок",
        "tomato" to "Помидор",
        "cucumber" to "Огурец",
        "cabbage" to "Капуста белокочанная",
        "broccoli" to "Капуста брокколи",
        "cauliflower" to "Капуста цветная",
        "bell_pepper" to "Перец болгарский",
        "bell pepper" to "Перец болгарский",
        "chili_pepper" to "Перец острый",
        "chili pepper" to "Перец острый",
        "eggplant" to "Баклажан",
        "zucchini" to "Кабачок",
        "pumpkin" to "Тыква",
        "beet" to "Свёкла",
        "beetroot" to "Свёкла",
        "radish" to "Редис",
        "turnip" to "Репа",
        "spinach" to "Шпинат",
        "lettuce" to "Салат",
        "parsley" to "Петрушка",
        "dill" to "Укроп",
        "celery" to "Сельдерей",
        "corn" to "Кукуруза",
        "green_bean" to "Фасоль стручковая",
        "green bean" to "Фасоль стручковая",
        "peas" to "Горох",
        "pea" to "Горох",
        
        // Фрукты (25)
        "apple" to "Яблоко",
        "banana" to "Банан",
        "orange" to "Апельсин",
        "tangerine" to "Мандарин",
        "mandarine" to "Мандарин",
        "clementine" to "Мандарин",
        "lemon" to "Лимон",
        "lime" to "Лайм",
        "pear" to "Груша",
        "peach" to "Персик",
        "nectarine" to "Нектарин",
        "apricot" to "Абрикос",
        "plum" to "Слива",
        "cherry" to "Вишня",
        "sweet_cherry" to "Черешня",
        "sweet cherry" to "Черешня",
        "strawberry" to "Клубника",
        "raspberry" to "Малина",
        "blueberry" to "Черника",
        "grape" to "Виноград",
        "watermelon" to "Арбуз",
        "melon" to "Дыня",
        "cantaloupe" to "Дыня",
        "pineapple" to "Ананас",
        "kiwi" to "Киви",
        "kiwifruit" to "Киви",
        "mango" to "Манго",
        "pomegranate" to "Гранат",
        "coconut" to "Кокос",
        "avocado" to "Авокадо",
        "papaya" to "Папайя",
        "fig" to "Инжир",
        "date" to "Финик",
        "persimmon" to "Хурма",
        "blackberry" to "Ежевика",
        "prune" to "Чернослив",
        
        // Орехи и бобовые
        "almond" to "Миндаль",
        "chickpea" to "Нут",
        "garbanzo" to "Нут",
        
        // Овощи LVIS
        "artichoke" to "Артишок",
        "asparagus" to "Спаржа",
        "bean curd" to "Тофу",
        "tofu" to "Тофу",
        "bell pepper/capsicum" to "Перец болгарский",
        "capsicum" to "Перец болгарский",
        "brussels sprouts" to "Брюссельская капуста",
        "cantaloup" to "Дыня",
        "cantaloupe" to "Дыня",
        "cayenne" to "Кайенский перец",
        "cayenne pepper" to "Кайенский перец",
        "red pepper" to "Красный перец",
        "chili" to "Перец чили",
        "chili pepper" to "Перец чили",
        "chilli" to "Перец чили",
        "chilly" to "Перец чили",
        "cucumber/cuke" to "Огурец",
        "cuke" to "Огурец",
        "date fruit" to "Финик",
        "eggplant/aubergine" to "Баклажан",
        "fig fruit" to "Инжир",
        "garlic/ail" to "Чеснок",
        "ail" to "Чеснок",
        "ginger" to "Имбирь",
        "gingerroot" to "Имбирь",
        "gourd" to "Тыква",
        "green onion" to "Зелёный лук",
        "spring onion" to "Зелёный лук",
        "scallion" to "Зелёный лук",
        "green onion/spring onion/scallion" to "Зелёный лук",
        "kiwi fruit" to "Киви",
        "mandarin orange" to "Мандарин",
        "orange fruit" to "Апельсин",
        "orange/orange fruit" to "Апельсин",
        "pea food" to "Горох",
        "pea/pea food" to "Горох",
        "pickle" to "Маринованный огурец",
        "radish/daikon" to "Редис",
        "daikon" to "Дайкон",
        "sweet potato" to "Батат",
        "edible corn" to "Кукуруза",
        "maize" to "Кукуруза",
        "edible corn/corn/maize" to "Кукуруза",
        "zucchini/courgette" to "Кабачок",
        "Strawberry" to "Клубника",
        "Tomato" to "Помидор",
        
        // Дополнительные варианты написания
        "red_pepper" to "Перец болгарский",
        "green_pepper" to "Перец болгарский",
        "yellow_pepper" to "Перец болгарский",
        "sweet_pepper" to "Перец болгарский",
        "hot_pepper" to "Перец острый",
        "courgette" to "Кабачок",
        "aubergine" to "Баклажан",
        "scallion" to "Лук",
        "spring_onion" to "Лук",
        
        // ML Kit метки (игнорируем общие категории)
        "food" to "",
        "dish" to "",
        "vegetable" to "",
        "fruit" to "",
        "produce" to "",
        "plant" to "",
        "ingredient" to ""
    )
    
    /**
     * Перевод метки на русский язык
     * @param label английское название ингредиента
     * @return русское название или форматированное английское, если перевод не найден
     */
    fun translate(label: String): String {
        // Очищаем метку
        val cleanLabel = label.lowercase().trim()
            .replace("-", "_")
            .replace(" ", "_")
        
        // Проверяем прямое совпадение
        val translation = translations[cleanLabel]
        if (translation != null) {
            // Если перевод пустой (общая категория), возвращаем пустую строку
            return translation
        }
        
        // Проверяем без подчеркиваний
        val withoutUnderscore = cleanLabel.replace("_", " ")
        translations[withoutUnderscore]?.let { return it }
        
        // Проверяем частичное совпадение
        for ((key, value) in translations) {
            if (value.isNotEmpty() && (cleanLabel.contains(key) || key.contains(cleanLabel))) {
                return value
            }
        }
        
        // Если перевод не найден, форматируем оригинальную метку
        return label
            .replace("_", " ")
            .replace("-", " ")
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { 
                    if (it.isLowerCase()) it.titlecase() 
                    else it.toString() 
                }
            }
    }
    
    /**
     * Проверка, является ли метка общей категорией (которую нужно игнорировать)
     */
    fun isGenericCategory(label: String): Boolean {
        val cleanLabel = label.lowercase().trim()
        val translation = translations[cleanLabel]
        return translation != null && translation.isEmpty()
    }
}

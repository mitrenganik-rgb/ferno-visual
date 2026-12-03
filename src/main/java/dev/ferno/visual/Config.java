package dev.ferno.visual;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import static dev.ferno.visual.Setting.*;

/** Функции мода и сохранение настроек в config/fernovisual.properties */
public final class Config {
    private static final String[] TINTS = {"Клиента", "Красный", "Белый", "Чёрный", "Голубой", "Зелёный", "Розовый", "Жёлтый"};

    public enum Module {
        // Visual
        HIT("Attack effect", Tab.VISUAL, true, "Частицы при твоём ударе",
                choice("style", "Эффект", 0, "Огонь", "Синий огонь", "Криты", "Сердца", "Звёзды"),
                slider("amount", "Количество", 18, 5, 40, "")),
        FIRE("Огненные частицы", Tab.VISUAL, true, "Угли вокруг тебя",
                slider("density", "Густота", 3, 1, 10, "")),
        CROSSHAIR("Crosshair", Tab.VISUAL, true, "Твой собственный прицел",
                action("draw", "Нарисовать прицел"),
                choice("color", "Цвет", 0, TINTS),
                slider("size", "Размер точки", 1, 1, 3, "")),
        LOWHP("Low HP", Tab.VISUAL, true, "Свечение по краям, когда мало здоровья",
                slider("bright", "Яркость", 55, 10, 100, "%"),
                slider("hearts", "При сердцах", 4, 1, 10, ""),
                toggle("pulse", "Пульсация", true),
                choice("color", "Цвет", 1, TINTS)),
        PITBIKE("Pit bike", Tab.VISUAL, false, "Питбайк под тобой. Виден только тебе, скорость не меняет",
                choice("color", "Цвет", 0, TINTS)),
        CHINAHAT("China Hat", Tab.VISUAL, false, "Шляпа над головой (вид от 3-го лица: F5)",
                choice("color", "Цвет", 0, TINTS),
                slider("size", "Размер", 100, 60, 160, "%"),
                slider("alpha", "Плотность", 45, 10, 90, "%")),
        HAND("Custom hand", Tab.VISUAL, false, "Положение и размер рук от 1-го лица",
                slider("x", "Влево / вправо", 0, -50, 50, ""),
                slider("y", "Вниз / вверх", 0, -50, 50, ""),
                slider("z", "Ближе / дальше", 0, -50, 50, ""),
                slider("size", "Размер", 100, 40, 160, "%"),
                action("reset", "Сбросить")),
        FULLBRIGHT("Full bright", Tab.VISUAL, false, "Ровный белый свет в темноте, без синевы"),
        HITCOLOR("Hit color", Tab.VISUAL, false, "Цвет, которым мигают при уроне",
                choice("color", "Цвет", 0, TINTS),
                slider("power", "Насыщенность", 30, 10, 90, "%")),
        KILL("Kill effect", Tab.VISUAL, false, "Эффект, когда побеждаешь цель",
                choice("style", "Эффект", 0, "Огненный столб", "Души", "Тотем", "Сердца"),
                toggle("sound", "Звук", true)),
        TARGETESP("Target ESP", Tab.VISUAL, false, "Метка на цели, по которой ты бьёшь. Не видно сквозь стены",
                choice("style", "Вид", 6, "Кольцо", "Призраки", "Кристаллы", "Прицел", "Спираль", "Корона", "Волна", "Орбиты"),
                choice("color", "Цвет", 0, TINTS),
                slider("time", "Держится", 4, 1, 10, " с")),
        CAMERA("Camera tweaks", Tab.VISUAL, false, "Соотношение сторон, свободный обзор, туман",
                choice("aspect", "Соотношение", 0, "Обычное", "4:3", "5:4", "16:10", "1:1", "21:9"),
                key("freelook", "Свободный обзор (держать)", 342),
                toggle("nofog", "Убрать туман", false)),
        NORENDER("NoRender", Tab.VISUAL, false, "Убирает то, что мешает смотреть",
                toggle("weather", "Дождь и снег", true),
                toggle("wall", "Темнота внутри блоков", true),
                toggle("fire", "Огонь на экране", true),
                toggle("grass", "Верх высокой травы", false),
                toggle("warden", "Затемнение вардена", false),
                toggle("effects", "Плохие эффекты (не на FunTime)", true),
                toggle("glow", "Свечение (явная пыль)", true)),

        ENTITYESP("Entity ESP", Tab.VISUAL, false,
                "Друзья зелёные, остальные белые. Сквозь стены только в одиночной игре. На FunTime выключен",
                choice("style", "Вид", 0, "Уголки", "Коробка", "Круг под ногами"),
                choice("color", "Цвет мобов и вещей", 0, TINTS),
                toggle("players", "Игроки", true),
                toggle("mobs", "Мобы", true),
                toggle("items", "Вещи на земле", false),
                slider("range", "Дальность", 32, 8, 48, " бл.")),
        NAMETAGS("Nametags", Tab.VISUAL, false,
                "Ник, здоровье, пинг и броня плашкой. Видно сквозь стены, если игрок не на шифте",
                toggle("health", "Здоровье", true),
                toggle("ping", "Пинг", true),
                toggle("armor", "Броня и предмет в руке", true),
                slider("range", "Дальность", 48, 16, 96, " бл."),
                slider("size", "Размер", 100, 60, 160, "%")),
        GRAFFITI("Graffiti", Tab.VISUAL, false,
                "Баллончик краски: держи кнопку и рисуй на стенах и полу. Краску видишь только ты",
                key("draw", "Рисовать (держать)", 71),
                key("next", "Следующий цвет", 82),
                choice("color", "Цвет", 0, Graffiti.NAMES),
                slider("size", "Размер пятна", 60, 20, 140, "%"),
                toggle("hud", "Баллончик и палитра на экране", true),
                action("clear", "Стереть всё нарисованное")),
        XRAY("X-Ray", Tab.VISUAL, false, "Скелет поверх тех, кого ты и так видишь. За стенами не показывает",
                choice("style", "Вид", 0, "Кости", "Неон", "Голограмма"),
                choice("color", "Цвет", 0, TINTS),
                toggle("self", "На себе (F5)", true),
                toggle("mobs", "На зомби и скелетах", true),
                slider("range", "Дальность", 32, 8, 48, " бл.")),
        GLASS("Glass", Tab.VISUAL, false, "Стеклянная оболочка на тебе (вид от 3-го лица: F5)",
                choice("color", "Цвет", 2, TINTS),
                slider("alpha", "Плотность", 25, 10, 70, "%")),
        CYBER("Cyberspace", Tab.VISUAL, false, "Купол из сетки, кометы и линии на земле",
                choice("color", "Цвет", 0, TINTS),
                toggle("dome", "Купол", true),
                toggle("comets", "Кометы", true),
                toggle("ground", "Сетка на земле", true)),
        SHOCKWAVE("Shockwave", Tab.VISUAL, false, "Волна по земле, когда приземляешься",
                choice("color", "Цвет", 0, TINTS),
                slider("radius", "Радиус", 6, 3, 10, " бл.")),
        SPLASH("Hit Splash", Tab.VISUAL, false, "Светящаяся клякса под тем, кого бьёшь",
                choice("color", "Цвет", 0, TINTS),
                slider("size", "Размер", 100, 50, 180, "%")),
        AFTERGLOW("Afterglow", Tab.VISUAL, false, "Побеждённая цель растворяется в свете",
                choice("color", "Цвет", 0, TINTS)),
        TOTEMFX("Totem effect", Tab.VISUAL, false, "Эффект, когда у игрока срабатывает тотем",
                choice("style", "Эффект", 0, "Крылья феникса", "Ангел", "Призраки", "Молния"),
                toggle("self", "И на тебе", true),
                action("test", "Проверить на себе")),
        KNIVES("Knives", Tab.VISUAL, false, "Ножи вместо мечей в руке. Видишь только ты",
                choice("knife", "Нож", 0, "Керамбит", "Бабочка", "Штык-нож", "Кукри", "M9", "Тычки", "Скелет", "Кунай"),
                key("inspect", "Осмотреть нож", 86),
                choice("hands", "Рука на ноже", 0, "Как в Minecraft", "Перчатка", "Кожа", "Без руки"),
                toggle("equip", "Анимация, когда достаёшь", true)),
        HANDANIM("Hand animation", Tab.VISUAL, false, "Своё движение руки при ударе",
                choice("style", "Вид", 0, "Свайп", "Выпад", "Оборот", "Рубящий", "Спокойный"),
                slider("power", "Сила", 100, 40, 150, "%")),
        PARTICLES("Particles", Tab.VISUAL, false, "Частицы вокруг тебя. Вплотную к лицу не появляются",
                choice("style", "Вид", 0, "Светлячки", "Сердца", "Звёзды", "Снежинки", "Листья"),
                choice("color", "Цвет", 0, "Свой", "Красный", "Белый", "Чёрный", "Голубой", "Зелёный", "Розовый", "Жёлтый"),
                slider("amount", "Количество", 80, 20, 200, ""),
                slider("size", "Размер", 100, 50, 180, "%")),
        BLOOD("Blood", Tab.VISUAL, false, "Маленькие капельки, когда ты бьёшь",
                slider("amount", "Сколько капель", 14, 5, 30, "")),
        ANIMATIONS("Animations", Tab.VISUAL, false, "Плавные чат, таб и хотбар",
                toggle("tab", "Таб выезжает сверху", true),
                toggle("chat", "Новые сообщения всплывают", true),
                toggle("hotbar", "Рамка в хотбаре едет", true)),
        ENCHANT("Enchant glint", Tab.VISUAL, false, "Цвет блеска зачарованных вещей",
                choice("color", "Цвет", 0, "Клиента", "Красный", "Белый", "Голубой", "Зелёный", "Розовый",
                        "Жёлтый", "Радуга")),

        ARMORCOLOR("Armor color", Tab.VISUAL, false, "Цвет брони на тебе и других игроках. Видишь только ты",
                choice("color", "Цвет", 0, "Клиента", "Красный", "Белый", "Чёрный", "Голубой", "Зелёный", "Розовый",
                        "Жёлтый", "Радуга", "Своя"),
                action("palette", "Открыть палитру"),
                toggle("others", "И на других (не на FunTime)", true)),
        JUMPCIRCLE("Jump circles", Tab.VISUAL, false, "Круг под ногами, когда прыгаешь",
                choice("style", "Вид", 1, "Круг", "Лотос", "Иней"),
                choice("color", "Цвет", 0, TINTS),
                slider("size", "Размер", 100, 60, 180, "%")),
        WEATHER("Weather", Tab.VISUAL, false, "Своя погода на твоём экране. На сервере она не меняется",
                choice("type", "Погода", 3, "Ясно", "Дождь", "Гроза", "Снег"),
                slider("amount", "Сколько осадков", 70, 20, 100, "%"),
                toggle("ground", "Снег на земле", true),
                toggle("glass", "Мокрый пол, как стекло", true),
                slider("gloss", "Сила блеска", 60, 20, 100, "%")),
        SEEINVIS("See invisible", Tab.VISUAL, false, "Невидимые видны полупрозрачными. Только в одиночной игре"),

        ITEMPHYSICS("Item Physics", Tab.VISUAL, false,
                "Выброшенные вещи не крутятся в воздухе, а падают и лежат на земле. Мечи и инструменты лежат плашмя",
                toggle("flat", "Класть предметы плашмя", true),
                toggle("spin", "Не вращать в воздухе", true)),

        // HUD
        NOTICES("Кулдауны на плашке", Tab.HUD, true,
                "Сообщения сервера про кд и ожидание показываются плашкой сверху с таймером"),
        WATERMARK("Watermark", Tab.HUD, true, "Плашка: логотип, ник, пинг и FPS",
                toggle("nick", "Ник и лицо", true),
                toggle("ping", "Пинг", true),
                toggle("showfps", "FPS", true)),
        TNT("TNT Timer", Tab.HUD, false, "Сколько осталось до взрыва ближайшего TNT, который ты видишь"),
        USEPROGRESS("Use Progress", Tab.HUD, false, "Круг: сколько ещё есть яблоко или натягивать лук"),
        HOTKEYS("HotKeys", Tab.HUD, false, "Список функций, у которых есть bind"),
        TARGETHUD("Target HUD", Tab.HUD, false, "Лицо, ник и здоровье того, кого ты бьёшь. На FunTime выключен"),
        INFO("FPS и CPS", Tab.HUD, true, "Счётчики кадров и кликов"),
        KEYS("Клавиши", Tab.HUD, true, "WASD и кнопки мыши"),
        LIST("Список функций", Tab.HUD, true, "Что сейчас включено"),
        CLOCK("Часы", Tab.HUD, true, "Время на компьютере"),
        ARMOR("Armor HUD", Tab.HUD, false, "Броня и её прочность",
                toggle("percent", "Прочность в процентах", true),
                toggle("vertical", "Столбиком", false)),
        HOTBAR("Hotbar", Tab.HUD, false, "Красивый хотбар вместо обычного"),
        ENEMYARMOR("Armor durability", Tab.VISUAL, false,
                "Красит броню противника: целая обычная, потом жёлтая, оранжевая, сломанная красная. На FunTime выключен"),
        TOTEMS("Totem bar", Tab.HUD, false, "Сколько тотемов в инвентаре",
                toggle("zero", "Показывать, когда 0", true)),
        COOLDOWNS("Cooldowns HUD", Tab.HUD, false, "Перезарядка предметов из твоего инвентаря"),
        PLAYERNEAR("Player near", Tab.HUD, false, "Игроки рядом и стрелка, где они. На FunTime выключен",
                slider("range", "Дальность", 40, 10, 64, " бл."),
                toggle("walls", "Видеть через стены", true)),

        // Movement
        AUTOSPRINT("AutoSprint", Tab.MOVEMENT, false, "Сам включает бег вперёд"),
        SHIFTTAP("Shift tap", Tab.MOVEMENT, false, "После крита на миг приседает. Только в одиночной игре",
                slider("ticks", "Сидеть, тиков", 2, 1, 6, "")),

        // Utilities
        AUTOSWAP("Auto swap", Tab.UTILITIES, false, "Кнопка из bind меняет тотем и сферу в левой руке"),
        FAKEPLAYER("Fake Player", Tab.UTILITIES, false, "Тренировочный бот. Видишь его только ты",
                choice("gear", "Броня", 0, "Незерит", "Как у тебя", "Без брони"),
                slider("prot", "Защита на броне", 4, 0, 4, ""),
                toggle("totem", "Тотем в левой руке", true),
                action("move", "Переставить ко мне")),
        SORTING("Сортировка", Tab.UTILITIES, true,
                "Кнопка «Сортировка» над инвентарём и сундуком. В меню выбери сохранённую сортировку или нажми «+» и сделай свою"),
        FRAMESYNC("FrameSync", Tab.UTILITIES, false,
                "Ровные кадры: когда окно игры не в фокусе или открыто меню, FPS режется, видеокарта не греется. Вернёшься в игру и FPS как был",
                toggle("unfocus", "Когда окно не в фокусе", true),
                toggle("menus", "В меню и на паузе", false),
                slider("limit", "Лимит FPS", 30, 10, 120, " fps")),
        SCROLLER("Item scroller", Tab.UTILITIES, false, "Быстро перекладывает предметы. На FunTime выключен",
                toggle("wheel", "Shift + колесо мыши", true),
                toggle("drag", "Shift + провести ЛКМ", true)),
        SLOTLOCK("Lock slot", Tab.UTILITIES, false, "Из закрытого слота нельзя выкинуть вещь на Q. Переносить можно. Замок: наведи в инвентаре и нажми клавишу",
                action("choose", "Выбрать слоты"),
                key("key", "Клавиша замка", 76),
                choice("when", "Когда работает", 0, "Всегда", "Только в бою")),
        MACE("Mace Helper", Tab.UTILITIES, false,
                "Булава в руке светится: красная не готова, оранжевая почти, зелёная готова",
                toggle("glint", "Блеск, когда готова", true)),
        PICKUP("Pickup Logger", Tab.UTILITIES, false, "Пишет, что ты подобрал, и на 5 секунд подсвечивает слот",
                toggle("chat", "Писать в чат (видишь только ты)", true)),
        FALL("Fall Damage", Tab.UTILITIES, false, "Круг там, куда падаешь: зелёный цел, оранжевый урон, красный смерть",
                toggle("circle", "Круг на земле", true),
                toggle("panel", "Панель на экране", true)),
        AUTOLEAVE("Auto leave", Tab.UTILITIES, false,
                "Выходит с сервера, когда вне боя опасно. В бою и 40 секунд после него не выходит. На FunTime выключен",
                toggle("lowhp", "Если мало здоровья", true),
                slider("hearts", "При сердцах", 3, 1, 10, ""),
                toggle("stranger", "Если рядом не друг", false),
                slider("range", "Дальность", 16, 4, 48, " бл.")),
        EMOTES("Emotes", Tab.UTILITIES, false,
                "Нажми + внизу, выбери клавишу и Enter: она открывает колесо танцев. Видишь танцы только ты",
                toggle("camera", "Вид спереди", true),
                toggle("notes", "Ноты вокруг", true),
                slider("speed", "Скорость", 100, 50, 160, "%"),
                slider("time", "Время (0 = пока стоишь)", 0, 0, 30, " с")),
        AUCHELPER("Auc Helper", Tab.UTILITIES, false, "Отмечает дешёвые лоты на странице аукциона. На FunTime выключен",
                choice("compare", "Сравнивать цену", 0, "За 1 штуку", "За весь лот"),
                toggle("top", "Отмечать 3 места", true),
                toggle("titles", "Только в окне аукциона", true)),
        SHULKER("Shulker preview", Tab.UTILITIES, false, "Наведи мышку на шалкер и увидишь, что внутри"),
        FTHELPER("FT Helper", Tab.UTILITIES, false, "Зоны предметов FunTime. Размеры примерные: проверь в игре и подстрой. Сам ничего не нажимает",
                toggle("ring", "Показывать зону предмета", true),
                slider("trap", "Трапка: сторона куба", 5, 3, 11, " бл."),
                slider("plastw", "Пласт: ширина (примерно)", 5, 1, 11, " бл."),
                slider("plasth", "Пласт: высота (примерно)", 5, 1, 11, " бл."),
                slider("plastt", "Пласт: толщина (примерно)", 1, 1, 4, " бл."),
                slider("plastd", "Пласт: как далеко (примерно)", 3, 1, 12, " бл."),
                slider("disor", "Дезориентация (примерно)", 10, 2, 30, " бл."),
                slider("dust", "Явная пыль (примерно)", 10, 2, 30, " бл."),
                slider("aura", "Божья аура (примерно)", 3, 1, 20, " бл."),
                slider("snow", "Снежок заморозка (примерно)", 5, 1, 20, " бл."),
                slider("tornado", "Огненный смерч (примерно)", 10, 2, 30, " бл.")),
        AUTOACCEPT("AutoAccept", Tab.UTILITIES, false,
                "Сам пишет /tpaccept Ник, когда просят телепорт. В бою не принимает. На FunTime выключен",
                toggle("friends", "Только от друзей", true)),
        SERVERHELPER("ServerHelper", Tab.UTILITIES, false,
                "Нажми на строку и выбери клавишу (Backspace убирает). Клавиша достаёт предмет в руку. На FunTime выключен",
                key("trap", "Трапка", 0),
                key("pearl", "Перл", 0),
                key("plast", "Пласт", 0),
                key("snow", "Снежок", 0),
                key("tornado", "Огненный смерч", 0),
                key("dust", "Явная пыль", 0),
                key("disor", "Дезориентация", 0),
                key("wind", "Заряд ветра", 0)),
        FASTEXP("Fast Exp", Tab.UTILITIES, false,
                "Держи ПКМ с пузырьком опыта: кидает быстрее. Только в одиночной игре",
                slider("pause", "Пауза между бросками, тиков", 1, 0, 3, "")),
        HEALING("Healing Helper", Tab.UTILITIES, false, "Подсказывает, где лечилка. Сам не ест",
                slider("hearts", "При сердцах", 6, 1, 10, "")),
        PREDICT("Predictions", Tab.UTILITIES, false, "Линия полёта и круг в точке падения",
                toggle("players", "Красная на игроке (не на FunTime)", true),
                choice("color", "Цвет", 0, TINTS),
                slider("width", "Толщина линии", 3, 1, 6, ""),
                choice("trail", "След за брошенным", 0, "Нет", "Мороз", "Искры", "Радиация")),
        OPTIMIZE("Оптимизация", Tab.UTILITIES, false, "Больше FPS. Выключишь, и настройки графики вернутся",
                choice("level", "Режим", 0, "Баланс", "Максимум FPS"),
                toggle("particles", "Меньше частиц", true),
                toggle("effects", "Без теней и облаков", true),
                toggle("world", "Проще графика мира", true),
                toggle("distance", "Меньше дальность", true),
                toggle("vsync", "Без VSync и лимита FPS", true),
                toggle("cull", "Прятать далёкие мелочи", true),
                slider("range", "Мелочи дальше", 32, 12, 64, " бл.")),

        NOFRIENDHIT("No friend damage", Tab.UTILITIES, false,
                "Твой удар по другу из .friend add не проходит. Взмах мечом по толпе всё равно может задеть"),

        // Cosmetic
        PHOENIX("Крылья феникса", Tab.COSMETIC, false, "Огненные крылья. Видны только тебе (F5)",
                slider("size", "Размер", 100, 60, 160, "%"),
                slider("speed", "Скорость взмаха", 100, 30, 220, "%"),
                toggle("embers", "Искры", true)),
        WINGS("Крылья", Tab.COSMETIC, false, "Видны только тебе (F5)",
                choice("style", "Вид", 0, "Огненные", "Ангел", "Дракон"),
                choice("color", "Цвет", 0, TINTS),
                slider("size", "Размер", 100, 60, 160, "%")),
        CAPE("Плащ FERNO", Tab.COSMETIC, false, "Плащ с нашим логотипом. Видишь только ты (F5)",
                choice("style", "Вид", 0, "Тёмный", "Огненный", "Светлый"),
                toggle("elytra", "И на элитрах", true)),
        HAT("Шапки", Tab.COSMETIC, false, "Шапка на голове. Видишь только ты (F5)",
                choice("style", "Шапка", 0, CosmeticArt.HATS)),
        BOOTS("Сапоги", Tab.COSMETIC, false, "Сапоги на ногах. Видишь только ты (F5)",
                choice("style", "Сапоги", 0, CosmeticArt.BOOTS)),
        MODELS("Модели", Tab.COSMETIC, false, "Ты в костюме: блочный парень или боевая курица. Видишь только ты (F5)",
                choice("style", "Модель", 0, CosmeticArt.MODELS)),
        NEWYEAR("Новый год", Tab.COSMETIC, false, "Новогодний набор. Видишь только ты (F5)",
                toggle("scarf", "Шарф", true),
                toggle("garland", "Гирлянда", true),
                toggle("gifts", "Подарки вокруг", true),
                toggle("flakes", "Снежинки вокруг", true)),
        PATRIK("Питомцы", Tab.COSMETIC, false, "Идёт или летит за тобой. Виден только тебе, бить не мешает",
                choice("kind", "Кто", 0, Pets.NAMES),
                toggle("name", "Имя над головой", true),
                toggle("combat", "Прятать во время боя", true));

        public final String title;
        public final Tab tab;
        public final boolean byDefault;
        public final String note;
        public final List<Setting> settings;
        public boolean enabled;
        /** Клавиша: 0 нет, больше 0 клавиатура, меньше 0 кнопка мыши */
        public int bind;

        Module(String title, Tab tab, boolean byDefault, String note, Setting... settings) {
            this.title = title;
            this.tab = tab;
            this.byDefault = byDefault;
            this.note = note;
            this.settings = List.of(settings);
            this.enabled = byDefault;
        }

        public Setting get(String id) {
            for (Setting s : settings) if (s.id.equals(id)) return s;
            throw new IllegalArgumentException(name() + "." + id);
        }

        public int value(String id) {
            return get(id).value;
        }

        public boolean flag(String id) {
            return get(id).value != 0;
        }

        /** Эти функции есть в списке запретов FunTime, поэтому там они не работают */
        public boolean blockedOnFuntime() {
            return this == AUTOSWAP || this == COOLDOWNS || this == TARGETESP || this == XRAY || this == ENTITYESP
                    || this == PLAYERNEAR || this == SHULKER || this == AUCHELPER || this == SCROLLER
                    || this == AUTOLEAVE || this == USEPROGRESS || this == TARGETHUD || this == ENEMYARMOR
                    || this == AUTOACCEPT || this == SERVERHELPER;
        }

        /** Это было бы читом против других игроков, поэтому работает только в твоём одиночном мире */
        public boolean singleplayerOnly() {
            return this == SEEINVIS || this == SHIFTTAP || this == FASTEXP;
        }

        /** Почему функция сейчас не работает, или null */
        public String blockedReason() {
            if (blockedOnFuntime() && onFuntime()) return "на FunTime выключено";
            if (singleplayerOnly() && onServer()) return "только одиночная игра";
            return null;
        }

        /** Включена и разрешена там, где ты сейчас играешь */
        public boolean active() {
            return enabled && blockedReason() == null;
        }
    }

    public enum Tab {
        VISUAL("Visual"), HUD("HUD"), MOVEMENT("Movement"), UTILITIES("Utilities"),
        COSMETIC("Cosmetic"), CONFIG("Config"), SETTINGS("Настройки");

        public final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    /** Перетаскиваемые части HUD. Позиция хранится долей экрана; -1 значит место по умолчанию */
    public enum Element {
        WATERMARK, INFO, LIST, KEYS, CLOCK, ARMOR, TOTEMS, COOLDOWNS, HEALING, FTHELPER, PLAYERNEAR,
        TNT, USEPROGRESS, FALL, HOTKEYS, TARGET, ENEMYARMOR;

        public float x = -1;
        public float y = -1;
        /** Размер элемента: 1 значит обычный */
        public float scale = 1;
    }

    public static final int[] COLORS = {
            0xFFE4E7EF, 0xFF9AA1B2, 0xFFFF2D75, 0xFFF48FB1, 0xFFD946EF, 0xFFA66BFF,
            0xFF6366F1, 0xFF3B82F6, 0xFF38D5FF, 0xFF2DD4BF, 0xFF4ADE80, 0xFFFFC23D};

    public static int color = 0;
    public static int menuScale = 100;     // 70..130 %
    public static int menuOpacity = 82;    // 30..100 %
    public static int wallpaper = 0;
    /** Часы главного меню: шрифт, непрозрачность %, размер %, цвет */
    public static int clockFont = 0, clockAlpha = 100, clockSize = 100, clockColor = 0;
    public static final int[] CLOCK_COLORS = {0xFFFFFF, 0x101216, 0xBFDCFF, 0x8FD0FF, 0x7CFFB2, 0xFFE27A,
            0xFF9D4D, 0xFF6B6B, 0xFF8FD0, 0xC59BFF};
    public static boolean customMenu = true;
    /** Клавиша, которая открывает меню визуалов. 344 это правый Shift */
    public static int menuKey = 344;
    /** Звуки включения и выключения функций и их громкость, % */
    public static boolean sounds = true;
    public static int soundVolume = 50;
    /** Нарисованный прицел: 15x15 клеток, 1 значит закрашено */
    public static final boolean[] crosshair = new boolean[15 * 15];

    /** Слоты с замком: бит с номером слота */
    public static long lockedSlots;

    /** Свой цвет брони из палитры, 0xRRGGBB */
    public static int armorRgb = 0x8A5CFF;

    /** Настройки графики до включения оптимизации, чтобы вернуть их обратно */
    public static String savedVideo = "";

    static {
        defaultCrosshair();
    }

    public static void defaultCrosshair() {
        java.util.Arrays.fill(crosshair, false);
        for (int i = 2; i <= 5; i++) {
            crosshair[7 * 15 + i] = crosshair[7 * 15 + 14 - i] = true;
            crosshair[i * 15 + 7] = crosshair[(14 - i) * 15 + 7] = true;
        }
    }

    public static int accent() {
        return COLORS[color];
    }

    /** Цвет из списка TINTS */
    public static int tint(int index) {
        int[] fixed = {0, 0xFFFF1A1A, 0xFFFFFFFF, 0xFF101014, 0xFF38D5FF, 0xFF4ADE80, 0xFFFF5FB0, 0xFFFFD23D};
        return index <= 0 || index >= fixed.length ? accent() : fixed[index];
    }

    private static boolean onServer() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc != null && mc.world != null && !mc.isInSingleplayer();
    }

    public static boolean onFuntime() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.isInSingleplayer()) return false;
        var server = mc.getCurrentServerEntry();
        return server != null && server.address.toLowerCase(Locale.ROOT).contains("funtime");
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual.properties");
    }

    private static int number(Properties p, String key, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(key, String.valueOf(def)))));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static float fraction(Properties p, String key) {
        try {
            float v = Float.parseFloat(p.getProperty(key, "-1"));
            return v >= 0 && v <= 1 ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Настройки для кода другу: только то, что отличается от обычного. Клавиши, обои, замки слотов
     * и размер меню у каждого свои, они в код не входят
     */
    public static String export() {
        java.util.Map<String, String> v = new java.util.LinkedHashMap<>();
        v.put("ferno", "1");
        for (Module m : Module.values()) {
            if (m.enabled != m.byDefault) v.put(m.name(), String.valueOf(m.enabled));
            for (Setting s : m.settings) {
                if (s.kind != Setting.Kind.KEY && s.value != s.def) v.put(m.name() + "." + s.id, String.valueOf(s.value));
            }
        }
        for (Element e : Element.values()) {
            if (e.x >= 0 && e.y >= 0) {
                v.put("hud." + e.name() + ".x", String.valueOf(e.x));
                v.put("hud." + e.name() + ".y", String.valueOf(e.y));
            }
            if (e.scale != 1) v.put("hud." + e.name() + ".scale", String.valueOf(Math.round(e.scale * 100)));
        }
        if (color != 0) v.put("color", String.valueOf(color));
        if (armorRgb != 0x8A5CFF) v.put("armorRgb", String.valueOf(armorRgb));
        // прицел кладём в код, только если ты его перерисовал
        boolean[] mine = crosshair.clone();
        defaultCrosshair();
        boolean changed = !java.util.Arrays.equals(mine, crosshair);
        System.arraycopy(mine, 0, crosshair, 0, mine.length);
        if (changed) {
            StringBuilder cells = new StringBuilder();
            for (boolean b : crosshair) cells.append(b ? '1' : '0');
            v.put("crosshair", cells.toString());
        }
        return ConfigCode.encode(v);
    }

    /** Все названия, которые могут быть в коде конфига */
    private static java.util.List<String> codeKeys() {
        java.util.List<String> keys = new java.util.ArrayList<>(java.util.List.of("color", "armorRgb", "crosshair"));
        for (Module m : Module.values()) {
            keys.add(m.name());
            for (Setting s : m.settings) keys.add(m.name() + "." + s.id);
        }
        for (Element e : Element.values()) {
            for (String part : new String[]{".x", ".y", ".scale"}) keys.add("hud." + e.name() + part);
        }
        return keys;
    }

    /** Применяет код. false, если код не наш: тогда ничего не меняется */
    public static boolean apply(String code) {
        java.util.Map<String, String> decoded = ConfigCode.decode(code, codeKeys());
        if (decoded == null) return false;
        Properties p = new Properties();
        p.putAll(decoded);
        for (Module m : Module.values()) {
            m.enabled = Boolean.parseBoolean(p.getProperty(m.name(), String.valueOf(m.byDefault)));
            // чужие числа проверяются так же, как из файла: за пределы настройки не выйти
            for (Setting s : m.settings) {
                if (s.kind != Setting.Kind.KEY) s.value = number(p, m.name() + "." + s.id, s.def, s.min, s.max);
            }
        }
        for (Element e : Element.values()) {
            e.x = fraction(p, "hud." + e.name() + ".x");
            e.y = fraction(p, "hud." + e.name() + ".y");
            e.scale = number(p, "hud." + e.name() + ".scale", 100, 50, 250) / 100f;
        }
        color = number(p, "color", 0, 0, COLORS.length - 1);
        armorRgb = number(p, "armorRgb", 0x8A5CFF, 0, 0xFFFFFF);
        // если прицела в коде нет, значит у друга обычный
        defaultCrosshair();
        String cells = p.getProperty("crosshair", "");
        if (cells.length() == crosshair.length) {
            for (int i = 0; i < crosshair.length; i++) crosshair[i] = cells.charAt(i) == '1';
        }
        save();
        return true;
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file())) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return;
        }
        for (Module m : Module.values()) {
            m.enabled = Boolean.parseBoolean(p.getProperty(m.name(), String.valueOf(m.byDefault)));
            m.bind = number(p, m.name() + ".bind", 0, -16, 400);
            for (Setting s : m.settings) {
                s.value = number(p, m.name() + "." + s.id, s.def, s.min, s.max);
            }
        }
        // Настройки Low HP из версии 1.2.0
        if (!p.containsKey("LOWHP.bright") && p.containsKey("lowHpOpacity")) {
            Module.LOWHP.get("bright").value = number(p, "lowHpOpacity", 55, 10, 100);
            Module.LOWHP.get("hearts").value = number(p, "lowHpHearts", 4, 1, 10);
            Module.LOWHP.get("pulse").value = Boolean.parseBoolean(p.getProperty("lowHpPulse", "true")) ? 1 : 0;
            Module.LOWHP.get("color").value = Boolean.parseBoolean(p.getProperty("lowHpAccent", "false")) ? 0 : 1;
        }
        for (Element e : Element.values()) {
            e.x = fraction(p, "hud." + e.name() + ".x");
            e.y = fraction(p, "hud." + e.name() + ".y");
            e.scale = number(p, "hud." + e.name() + ".scale", 100, 50, 250) / 100f;
        }
        color = number(p, "color", 0, 0, COLORS.length - 1);
        // В версии 1.0.0 было 5 цветов в другом порядке
        if (!p.containsKey("menuScale")) {
            int[] old = {0, 3, 8, 5, 11};
            color = old[Math.min(color, 4)];
        }
        menuScale = number(p, "menuScale", 100, 70, 130);
        menuOpacity = number(p, "menuOpacity", 82, 30, 100);
        // с 1.8.0 список обоев новый, поэтому ключ другой: сначала стоит «Озеро»
        wallpaper = number(p, "wallpaper2", 0, 0, FernoMenu.OWN);
        customMenu = Boolean.parseBoolean(p.getProperty("customMenu", "true"));
        menuKey = number(p, "menuKey", 344, 32, 348);
        clockFont = number(p, "clockFont", 0, 0, 4);
        clockAlpha = number(p, "clockAlpha", 100, 20, 100);
        clockSize = number(p, "clockSize", 100, 60, 150);
        clockColor = number(p, "clockColor", 0, 0, CLOCK_COLORS.length - 1);
        sounds = Boolean.parseBoolean(p.getProperty("sounds", "true"));
        soundVolume = number(p, "soundVolume", 50, 10, 100);
        String cells = p.getProperty("crosshair", "");
        if (cells.length() == crosshair.length) {
            for (int i = 0; i < crosshair.length; i++) crosshair[i] = cells.charAt(i) == '1';
        }
        savedVideo = p.getProperty("savedVideo", "");
        armorRgb = number(p, "armorRgb", 0x8A5CFF, 0, 0xFFFFFF);
        try {
            lockedSlots = Long.parseLong(p.getProperty("lockedSlots", "0"));
        } catch (NumberFormatException e) {
            lockedSlots = 0;
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (Module m : Module.values()) {
            p.setProperty(m.name(), String.valueOf(m.enabled));
            p.setProperty(m.name() + ".bind", String.valueOf(m.bind));
            for (Setting s : m.settings) p.setProperty(m.name() + "." + s.id, String.valueOf(s.value));
        }
        for (Element e : Element.values()) {
            p.setProperty("hud." + e.name() + ".x", String.valueOf(e.x));
            p.setProperty("hud." + e.name() + ".y", String.valueOf(e.y));
            p.setProperty("hud." + e.name() + ".scale", String.valueOf(Math.round(e.scale * 100)));
        }
        p.setProperty("color", String.valueOf(color));
        p.setProperty("menuScale", String.valueOf(menuScale));
        p.setProperty("menuOpacity", String.valueOf(menuOpacity));
        p.setProperty("wallpaper2", String.valueOf(wallpaper));
        p.setProperty("customMenu", String.valueOf(customMenu));
        p.setProperty("menuKey", String.valueOf(menuKey));
        p.setProperty("clockFont", String.valueOf(clockFont));
        p.setProperty("clockAlpha", String.valueOf(clockAlpha));
        p.setProperty("clockSize", String.valueOf(clockSize));
        p.setProperty("clockColor", String.valueOf(clockColor));
        p.setProperty("sounds", String.valueOf(sounds));
        p.setProperty("soundVolume", String.valueOf(soundVolume));
        StringBuilder cells = new StringBuilder();
        for (boolean b : crosshair) cells.append(b ? '1' : '0');
        p.setProperty("crosshair", cells.toString());
        p.setProperty("savedVideo", savedVideo);
        p.setProperty("armorRgb", String.valueOf(armorRgb));
        p.setProperty("lockedSlots", String.valueOf(lockedSlots));
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "FERNO VISUAL");
        } catch (IOException e) {
            System.err.println("[FERNO] Не удалось сохранить настройки: " + e.getMessage());
        }
    }
}

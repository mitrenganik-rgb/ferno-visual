FERNO VISUAL 1.2.0 — Fabric, Minecraft Java 1.21.11
Меню: правый Shift (закрыть: правый Shift или Esc)

СБОРКА В БРАУЗЕРЕ (GitHub)
1. Распакуй ZIP. Создай новый репозиторий на github.com.
2. Add file -> Upload files: перетащи СОДЕРЖИМОЕ папки ferno-visual-mod.
3. Проверь, что есть файл .github/workflows/build.yml. Если нет (скрытая папка могла не загрузиться):
   Add file -> Create new file, имя .github/workflows/build.yml, вставь текст из этого файла.
4. Вкладка Actions -> build -> Run workflow (или дождись автозапуска).
5. После зелёной галочки открой запуск и скачай Artifacts: ferno-visual-jar. Распакуй.
   Нужен ferno-visual-1.2.0.jar (без -sources).

СБОРКА НА КОМПЬЮТЕРЕ
Нужны JDK 21 и Gradle 9.2.1. В папке проекта: gradle build. Результат в build/libs.

УСТАНОВКА
1. Установи Fabric Loader (0.18.1 или новее) для 1.21.11 с fabricmc.net.
2. Скачай Fabric API для 1.21.11 (modrinth.com/mod/fabric-api).
3. Положи Fabric API и ferno-visual-1.2.0.jar в .minecraft/mods.

Чат: T. Пока чат открыт, HUD можно перетаскивать мышкой.
Шрифт Fira Sans, лицензия OFL: assets/fernovisual/font/OFL.txt
Версия 1.2.0 ещё не компилировалась и не запускалась в игре.

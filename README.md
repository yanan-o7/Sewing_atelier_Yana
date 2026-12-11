# Baby Gyaru — швейное ателье

Информационно-справочная система швейного ателье

## Запуск через Docker

   ```sh
   docker compose up --build -d
   docker compose logs -f app
   ```

Сайт **http://localhost:8080**.

Остановка: `docker compose down`. Данные сохраняются в именованном томе `postgres_data`

Команда `docker compose down -v` удалит базу

## Вход и роли
| Роль | Почта |
|---|---|
| Администратор | `atelier@admin.ru` |
| Менеджер | `atelier_manager_nastya@mail.ru` |
| Менеджер | `atelier_manager_stepan@mail.ru` |
| Мастер | `atelier_sewer_maria@mail.ru` |
| Мастер | `atelier_sewer_fedor@mail.ru` |
| Мастер | `atelier_sewer_angela@mail.ru` |
| Мастер | `atelier_sewer_lisa@mail.ru` |

Пароль `BOOTSTRAP_PASSWORD` в .env

## Запуск без Docker

JDK 17, Maven 3.9 и PostgreSQL

```sql
CREATE ROLE atelier LOGIN PASSWORD 'ваш-пароль-базы';
CREATE DATABASE atelier_db OWNER atelier;
```

PowerShell:

```powershell
$env:DB_URL='jdbc:postgresql://localhost:5432/atelier_db'
$env:DB_USER='atelier'
$env:DB_PASSWORD='ваш-пароль-базы'
$env:BOOTSTRAP_PASSWORD='ваш-начальный-пароль-сотрудников'
mvn clean verify
java -jar target/atelier-0.0.1-SNAPSHOT.jar
```

## Каталог и расчёты

- 25 выкроек
- 6 тканей
- 15 цветов, 4 принта, размеры XXS–XXL
- Цена = цена ткани × коэффициент выкройки × (1,25 с принтом)
- Цвет и размер цену не меняют
- Срок = дата оформления клиентом + длительность работы

## Изображения

Исходные изображения сохранены в `src/main/resources/static/img`. Для выкроек добавлены оптимизированные WebP-превью до 600×600 в `img/catalog`

## Ограничения

- Оплата и доставка не реализуются. Нет восстановления пароля по email, подтверждения адреса и тд
- Предназначено для локального запуска
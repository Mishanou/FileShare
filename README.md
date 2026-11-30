# FileShare

Веб-приложение для хранения и обмена файлами. Пользователи загружают файлы размером до 10 МБ и делятся ими по ссылкам. Администратор управляет учётными записями и загруженными файлами.

## Настройки

При первом запуске скопируйте [`.env.example`](.env.example) в `.env` в корне проекта (`Copy-Item .env.example .env` в PowerShell). Заполните пароль PostgreSQL. Spring Boot читает `.env` из рабочей папки, поэтому при запуске из IDE укажите корень проекта. Значения записываются без кавычек, например `APP_STORAGE_PATH=C:/FileShare/uploads`. Переменные окружения переопределяют значения из файла.

| Переменная | Назначение |
| --- | --- |
| `FILESHARE_DB_URL` | JDBC-адрес для локального запуска. По умолчанию `jdbc:postgresql://localhost:5432/fileshare`. |
| `FILESHARE_DB_USERNAME` | Роль PostgreSQL. По умолчанию `fileshare`. |
| `FILESHARE_DB_PASSWORD` | Пароль этой роли. |
| `FILESHARE_ADMIN_USERNAME`, `FILESHARE_ADMIN_PASSWORD` | Логин и пароль администратора при инициализации базы. |
| `APP_STORAGE_PATH` | Путь к файлам для локального запуска. Соответствует свойству Spring `app.storage.path`. По умолчанию `./uploads`. |
| `FILESHARE_HTTP_PORT` | Порт на хосте при запуске через Compose. По умолчанию `8080`. |

Лимит одного файла задаётся свойством `spring.servlet.multipart.max-file-size` (по умолчанию `10MB`). Размер всего запроса рассчитывается автоматически с запасом 1 МБ для служебных данных формы. Форма и страница ошибки показывают установленный лимит.

**Демонстрационный администратор** из `.env.example` имеет логин `admin` и пароль `FileShareDemo`. Эти данные предназначены для локальной демонстрации. Перед развёртыванием задайте собственный пароль. Для базы без администратора нужны обе настройки. При последующих запусках с тем же логином пароль существующего администратора сохраняется, а если администратор уже есть, обе настройки можно оставить пустыми.

## Локальный запуск

1. Установите JDK 25 и PostgreSQL. Подключитесь через `psql -h localhost -U postgres -d postgres` и создайте роль и базу, если их ещё нет. Команда `\password` запросит новый пароль роли `fileshare`.

   ```sql
   CREATE ROLE fileshare LOGIN;
   \password fileshare
   CREATE DATABASE fileshare OWNER fileshare;
   ```

2. Укажите этот пароль в `FILESHARE_DB_PASSWORD` в `.env`.
3. Запустите `./mvnw.cmd spring-boot:run` в Windows или `./mvnw spring-boot:run` в Linux и macOS. Подойдёт и `mvn spring-boot:run`, если Maven установлен отдельно. При старте приложение создаёт таблицы.
4. Откройте [вход](http://localhost:8080/login) или [регистрацию](http://localhost:8080/register).

## Запуск через Docker Compose

Укажите пароль базы и параметры администратора в `.env`. Compose запустит PostgreSQL и приложение, собранное из [Dockerfile](Dockerfile):

```shell
docker compose up -d --build
docker compose logs -f app
```

Откройте [страницу входа](http://localhost:8080/login). Приложение ждёт готовности PostgreSQL и подключается к `db:5432` по внутренней сети. Если порт `8080` на хосте уже занят, задайте `FILESHARE_HTTP_PORT=8081` в `.env`.

В [compose.yaml](compose.yaml) база хранится в томе `postgres_data`, файлы — в томе `uploads`. Оба тома сохраняются при `docker compose down` и пересоздании контейнеров. Команда `docker compose down -v` удаляет эти тома вместе с данными.

## Пользовательские сценарии

- В «Моих файлах» (`/files`) можно загрузить, скачать или удалить свой файл и открыть список его ссылок.
- Для персональной ссылки выберите получателя из списка. Если оставить вариант «Любой вошедший пользователь со ссылкой», скачать файл сможет любой авторизованный пользователь с URL. Срок действия задаётся в часах. Активные персональные ссылки появляются у получателя в разделе «Доступные мне» (`/shared`).
- В панели администратора (`/admin`) доступны списки пользователей и файлов. Администратор может удалить любой файл, заблокировать или разблокировать другую учётную запись. Блокировка запрещает вход и завершает сессию при следующем запросе. Учётная запись, файлы и ссылки сохраняются, а разблокировка восстанавливает доступ.
- Пользователь может удалить свою учётную запись в разделе «Аккаунт», подтвердив действие текущим паролем. Администратор может удалить другую учётную запись после подтверждения. При удалении исчезают её файлы, ссылки на них и входящие персональные ссылки. Последнего активного администратора удалить нельзя. Администратор из конфигурации создаётся только при отсутствии администраторов в базе.

## Архитектура

Код сгруппирован по функциям: `auth`, `users`, `files`, `sharing` и `admin`. Контроллеры рендерят страницы Thymeleaf с общим шаблоном и Bootstrap. PostgreSQL хранит учётные записи, метаданные и ссылки. Содержимое файлов хранится по UUID в каталоге `app.storage.path`.

```mermaid
flowchart LR
    browser["Браузер"] --> security["Spring Security"]
    security --> mvc["Spring MVC: auth, users, files, sharing, admin"]
    mvc --> views["Thymeleaf и Bootstrap"]
    views --> browser
    mvc --> services["Сервисы пользователей, файлов и ссылок"]
    services --> jpa["Spring Data JPA"]
    jpa --> db[("PostgreSQL")]
    services --> storage["FileStorage: файлы по UUID"]
```

## ER-диаграмма

```mermaid
erDiagram
    USERS ||..o{ STORED_FILES : owns
    USERS o|..o{ SHARE_LINKS : receives
    STORED_FILES ||..o{ SHARE_LINKS : has
    USERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar role
        boolean enabled
        timestamptz created_at
    }
    STORED_FILES {
        uuid id PK
        bigint owner_id FK
        varchar original_name
        bigint size_bytes
        timestamptz created_at
    }
    SHARE_LINKS {
        uuid token PK
        uuid file_id FK
        bigint recipient_id FK "nullable"
        timestamptz expires_at "nullable"
        timestamptz created_at
        boolean revoked
        bigint download_count
    }
```

## Проверка и Javadoc

```powershell
./mvnw.cmd test
./mvnw.cmd javadoc:javadoc
```

Для теста запуска нужна доступная база с параметрами из `.env` или из окружения. В Linux и macOS используйте `./mvnw`. Готовый Javadoc открывается из `target/reports/apidocs/index.html`.

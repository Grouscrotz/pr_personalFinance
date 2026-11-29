# Personal Finance Manager

Консольное backend-приложение для управления личными финансами. Поддерживает несколько пользователей, учет доходов и расходов, категории, бюджеты, статистику, переводы между пользователями, экспорт/импорт CSV и систему оповещений.

## Возможности

- Регистрация и авторизация пользователей, хранение паролей в виде SHA-256 хеша.
- Мультипользовательский режим: у каждого пользователя отдельный кошелёк.
- Автоматическое сохранение кошелька при `logout` и при завершении программы.
- Учет доходов и расходов по категориям.
- Управление категориями: создание, переименование, удаление.
- Бюджеты по категориям расходов и расчет остатка.
- Оповещения при достижении 80% бюджета, превышении 100%, нулевом/отрицательном балансе и превышении расходов над доходами.
- Статистика общая, по выбранным категориям и за период дат.
- Сохранение отчёта в текстовый файл.
- Экспорт и импорт операций в CSV.
- Переводы между пользователями.
- Поддержка кавычек в названиях категорий из нескольких слов.

## Архитектура

Проект построен по слоистой архитектуре:

```text
ru.promoit.finance
├── Main.java
├── model/          # доменные модели: User, Wallet, Transaction, TransactionType
├── repository/     # интерфейсы и реализации хранения: UserRepository, WalletStorage
├── service/        # бизнес-логика: AuthService, FinanceService, ReportService
├── cli/            # консольный интерфейс: ConsoleInterface
└── exception/      # FinanceException
```

Слои:

- `model` — данные и базовые сущности.
- `repository` — абстракции и реализации персистентного хранения.
- `service` — бизнес-правила, расчёты, авторизация, отчёты, CSV.
- `cli` — разбор команд, валидация ввода, вывод результатов.
- `exception` — единое бизнес-исключение.


## Требования

- JDK 17 или выше.
- Maven 3.8 или выше.

## Сборка

```bash
mvn clean test
```

Сборка JAR:

```bash
mvn clean package
```

## Запуск

Из собранного JAR:

```bash
java -jar target/personal-finance-manager-1.0.0.jar
```


## Справочник CLI-команд

### Авторизация

```text
register <login> <password>
login <login> <password>
logout
exit
```

Примеры:

```text
register alice secret
login alice secret
logout
exit
```

### Доходы и расходы

```text
income <category> <amount> [description]
expense <category> <amount> [description]
```

Примеры:

```text
income "Зарплата" 60000
expense "Еда" 300 "обед"
expense Коммунальные 3000
```

### Категории

```text
category add <name>
category rename <oldName> <newName>
category delete <name>
```

Примеры:

```text
category add Отпуск
category rename Еда Питание
category delete Такси
```

### Бюджеты

```text
budget set <category> <limit>
budget remove <category>
```

Примеры:

```text
budget set Еда 4000
budget remove Еда
```

### Статистика

```text
stats
stats categories <cat1> <cat2> ...
stats period <yyyy-MM-dd> <yyyy-MM-dd>
```

Примеры:

```text
stats
stats categories Еда Транспорт
stats period 2026-01-01 2026-12-31
```

### Экспорт и импорт

```text
export csv [filepath]
export file [filepath]
import csv <filepath>
```

Примеры:

```text
export csv data/wallet
export file report
export csv
export file
import csv data/wallet
```

- `export csv` создаёт CSV-таблицу с расширением `.csv`.
- `export file` сохраняет текстовый отчёт с расширением `.txt`.
- Расширение добавляется автоматически (или заменяет другое расширение), поэтому файл всегда
  соответствует выбранному формату.
- Если путь не указан, файл создаётся в корне проекта: `wallet.csv` или `report.txt`.

### Переводы

```text
transfer <recipientLogin> <amount> [comment]
```

Пример:

```text
transfer bob 500 "подарок"
```

### Справка

```text
help
```

## Формат CSV

Экспорт содержит заголовок:

```text
id,type,category,amount,timestamp,description
```


## Оповещения

После расходной операции или перевода система может выводить:

- предупреждение о достижении 80% бюджета категории;
- оповещение о превышении бюджета и сумме перерасхода;
- оповещение о нулевом или отрицательном балансе;
- оповещение о превышении общих расходов над общими доходами.

## Тестирование

В проекте есть 28 тестов JUnit 5:

- `FinanceServiceTest` — расчёты, бюджеты, оповещения, категории, переводы, валидация.
- `AuthAndStorageTest` — авторизация, сохранение/восстановление кошелька, CSV, хранение пароля.
- `IntegrationScenarioTest` — контрольный сквозной сценарий из ТЗ.
- `ReportServiceTest` — расширения файлов, формат CSV-таблицы и импорт.

Запуск тестов:

```bash
mvn test
```

## Хранение данных

По умолчанию данные сохраняются в каталог `data/`:

- `data/users.json` — список пользователей.
- `data/wallet_<login>.json` — кошелёк пользователя.

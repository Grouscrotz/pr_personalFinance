package ru.promoit.finance.cli;

import java.io.Console;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import ru.promoit.finance.exception.FinanceException;
import ru.promoit.finance.model.Wallet;
import ru.promoit.finance.service.AuthService;
import ru.promoit.finance.service.FinanceService;
import ru.promoit.finance.service.ReportService;

public class ConsoleInterface {
  private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

  private final AuthService authService;
  private final FinanceService financeService;
  private final ReportService reportService;
  private final Scanner scanner;
  private boolean running = true;

  private static Scanner defaultScanner() {
    Console console = System.console();
    Charset charset = console == null ? StandardCharsets.UTF_8 : console.charset();
    return new Scanner(System.in, charset);
  }

  public ConsoleInterface(
      AuthService authService, FinanceService financeService, ReportService reportService) {
    this(authService, financeService, reportService, defaultScanner());
  }

  public ConsoleInterface(
      AuthService authService,
      FinanceService financeService,
      ReportService reportService,
      Scanner scanner) {
    this.authService = authService;
    this.financeService = financeService;
    this.reportService = reportService;
    this.scanner = scanner;
  }

  public void run() {
    printWelcome();
    while (running) {
      System.out.print("> ");
      if (!scanner.hasNextLine()) {
        break;
      }
      String line = scanner.nextLine();
      if (line.trim().isEmpty()) {
        continue;
      }
      List<String> tokens = tokenize(line);
      if (tokens.isEmpty()) {
        continue;
      }
      try {
        dispatch(tokens);
      } catch (FinanceException e) {
        System.out.println("Ошибка: " + e.getMessage());
      } catch (Exception e) {
        System.out.println("Непредвиденная ошибка: " + e.getMessage());
      }
    }
  }

  private void dispatch(List<String> tokens) {
    String command = tokens.get(0).toLowerCase(Locale.ROOT);
    switch (command) {
      case "help":
        printHelp();
        break;
      case "register":
        requireArgs(tokens, 3, "register <login> <password>");
        authService.register(tokens.get(1), tokens.get(2));
        System.out.println("Пользователь '" + tokens.get(1) + "' успешно зарегистрирован");
        break;
      case "login":
        requireArgs(tokens, 3, "login <login> <password>");
        authService.login(tokens.get(1), tokens.get(2));
        System.out.println("Вход выполнен: " + tokens.get(1));
        break;
      case "logout":
        authService.logout();
        System.out.println("Выход из аккаунта выполнен, данные сохранены");
        break;
      case "exit":
        if (authService.isLoggedIn()) {
          authService.logout();
        }
        running = false;
        System.out.println("Завершение работы");
        break;
      case "income":
        requireArgs(tokens, 3, "income <category> <amount> [description]");
        financeService.addIncome(tokens.get(1), parseAmount(tokens.get(2)), join(tokens, 3));
        System.out.println("Доход добавлен");
        break;
      case "expense":
        requireArgs(tokens, 3, "expense <category> <amount> [description]");
        List<String> alerts =
            financeService.addExpense(tokens.get(1), parseAmount(tokens.get(2)), join(tokens, 3));
        System.out.println("Расход добавлен");
        printAlerts(alerts);
        break;
      case "category":
        handleCategory(tokens);
        break;
      case "budget":
        handleBudget(tokens);
        break;
      case "stats":
        handleStats(tokens);
        break;
      case "export":
        handleExport(tokens);
        break;
      case "import":
        handleImport(tokens);
        break;
      case "transfer":
        handleTransfer(tokens);
        break;
      default:
        System.out.println("Неизвестная команда. Введите 'help' для списка команд");
    }
  }

  private void handleCategory(List<String> tokens) {
    if (tokens.size() < 2) {
      throw new FinanceException("Использование: category add/rename/delete ...");
    }
    String sub = tokens.get(1).toLowerCase(Locale.ROOT);
    switch (sub) {
      case "add":
        requireArgs(tokens, 3, "category add <name>");
        financeService.addCategory(tokens.get(2));
        System.out.println("Категория добавлена");
        break;
      case "rename":
        requireArgs(tokens, 4, "category rename <oldName> <newName>");
        financeService.renameCategory(tokens.get(2), tokens.get(3));
        System.out.println("Категория переименована");
        break;
      case "delete":
        requireArgs(tokens, 3, "category delete <name>");
        financeService.deleteCategory(tokens.get(2));
        System.out.println("Категория удалена");
        break;
      default:
        throw new FinanceException("Неизвестная подкоманда category");
    }
  }

  private void handleBudget(List<String> tokens) {
    if (tokens.size() < 2) {
      throw new FinanceException("Использование: budget set/remove ...");
    }
    String sub = tokens.get(1).toLowerCase(Locale.ROOT);
    switch (sub) {
      case "set":
        requireArgs(tokens, 4, "budget set <category> <limit>");
        financeService.setBudget(tokens.get(2), parseAmount(tokens.get(3)));
        System.out.println("Бюджет установлен");
        break;
      case "remove":
        requireArgs(tokens, 3, "budget remove <category>");
        financeService.removeBudget(tokens.get(2));
        System.out.println("Бюджет удалён");
        break;
      default:
        throw new FinanceException("Неизвестная подкоманда budget");
    }
  }

  private void handleStats(List<String> tokens) {
    Wallet wallet = authService.getCurrentWallet();
    if (tokens.size() == 1) {
      System.out.print(reportService.buildSummary(wallet));
      return;
    }
    String sub = tokens.get(1).toLowerCase(Locale.ROOT);
    if (sub.equals("categories")) {
      if (tokens.size() < 3) {
        throw new FinanceException("Использование: stats categories <cat1> <cat2> ...");
      }
      List<String> requested = new ArrayList<>(tokens.subList(2, tokens.size()));
      FinanceService.CategorySummary summary = financeService.summarizeCategories(requested);
      System.out.print(reportService.formatCategorySummary(summary));
    } else if (sub.equals("period")) {
      requireArgs(tokens, 4, "stats period <yyyy-MM-dd> <yyyy-MM-dd>");
      LocalDate from = parseDate(tokens.get(2));
      LocalDate to = parseDate(tokens.get(3));
      FinanceService.PeriodSummary summary = financeService.summarizePeriod(from, to);
      System.out.print(reportService.formatPeriodSummary(summary));
    } else {
      throw new FinanceException(
          "Неизвестная подкоманда stats. Для сохранения отчёта используйте export file");
    }
  }

  private void handleExport(List<String> tokens) {
    if (tokens.size() < 2) {
      throw new FinanceException("Использование: export csv|file [filepath]");
    }
    String format = tokens.get(1).toLowerCase(Locale.ROOT);
    Wallet wallet = authService.getCurrentWallet();
    if (format.equals("csv")) {
      Path exported =
          tokens.size() >= 3
              ? reportService.exportCsv(wallet, tokens.get(2))
              : reportService.exportCsv(wallet);
      System.out.println("Данные экспортированы в CSV: " + exported);
    } else if (format.equals("file")) {
      String content = reportService.buildSummary(wallet);
      Path saved =
          tokens.size() >= 3
              ? reportService.saveToFile(content, tokens.get(2))
              : reportService.saveToFile(content);
      System.out.println("Отчёт сохранён в файл: " + saved);
    } else {
      throw new FinanceException(
          "Неизвестный формат экспорта. Использование: export csv|file [filepath]");
    }
  }

  private void handleImport(List<String> tokens) {
    if (tokens.size() < 3 || !tokens.get(1).equalsIgnoreCase("csv")) {
      throw new FinanceException("Использование: import csv <filepath>");
    }
    Wallet wallet = authService.getCurrentWallet();
    reportService.importCsv(wallet, tokens.get(2));
    System.out.println("Данные импортированы из CSV: " + tokens.get(2));
  }

  private void handleTransfer(List<String> tokens) {
    requireArgs(tokens, 3, "transfer <recipientLogin> <amount> [comment]");
    List<String> alerts =
        financeService.transfer(tokens.get(1), parseAmount(tokens.get(2)), join(tokens, 3));
    System.out.println("Перевод выполнен");
    printAlerts(alerts);
  }

  private void printAlerts(List<String> alerts) {
    for (String alert : alerts) {
      System.out.println(alert);
    }
  }

  private static List<String> tokenize(String line) {
    List<String> tokens = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean inQuotes = false;
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      if (c == '"') {
        inQuotes = !inQuotes;
      } else if (Character.isWhitespace(c) && !inQuotes) {
        if (current.length() > 0) {
          tokens.add(current.toString());
          current.setLength(0);
        }
      } else {
        current.append(c);
      }
    }
    if (inQuotes) {
      throw new FinanceException("Незакрытая кавычка в команде");
    }
    if (current.length() > 0) {
      tokens.add(current.toString());
    }
    return tokens;
  }

  private static void requireArgs(List<String> tokens, int expected, String usage) {
    if (tokens.size() < expected) {
      throw new FinanceException("Недостаточно аргументов. Использование: " + usage);
    }
  }

  private static double parseAmount(String value) {
    try {
      double amount = Double.parseDouble(value);
      if (!(amount > 0)) {
        throw new FinanceException("Сумма должна быть положительным числом");
      }
      return amount;
    } catch (NumberFormatException e) {
      throw new FinanceException("Сумма должна быть положительным числом");
    }
  }

  private static LocalDate parseDate(String value) {
    try {
      return LocalDate.parse(value, DATE_FORMATTER);
    } catch (Exception e) {
      throw new FinanceException("Дата должна быть в формате yyyy-MM-dd");
    }
  }

  private static String join(List<String> tokens, int from) {
    if (from >= tokens.size()) {
      return "";
    }
    StringBuilder builder = new StringBuilder();
    for (int i = from; i < tokens.size(); i++) {
      if (i > from) {
        builder.append(' ');
      }
      builder.append(tokens.get(i));
    }
    return builder.toString();
  }

  private void printWelcome() {
    System.out.println("Сервис управления личными финансами");
    System.out.println("Введите 'help' для просмотра команд");
  }

  private void printHelp() {
    System.out.println("Команды:");
    System.out.println("  register <login> <password> - регистрация");
    System.out.println("  login <login> <password> - вход");
    System.out.println("  logout - выход из аккаунта");
    System.out.println("  exit - завершение программы");
    System.out.println("  income <category> <amount> [description] - добавить доход");
    System.out.println("  expense <category> <amount> [description] - добавить расход");
    System.out.println("  category add <name> - создать категорию");
    System.out.println("  category rename <oldName> <newName> - переименовать категорию");
    System.out.println("  category delete <name> - удалить категорию");
    System.out.println("  budget set <category> <limit> - установить бюджет");
    System.out.println("  budget remove <category> - удалить бюджет");
    System.out.println("  stats - общая статистика");
    System.out.println("  stats categories <cat1> <cat2> ... - статистика по категориям");
    System.out.println("  stats period <yyyy-MM-dd> <yyyy-MM-dd> - статистика за период");
    System.out.println("  export csv [filepath] - экспорт в CSV (.csv)");
    System.out.println("  export file [filepath] - сохранить отчёт в txt-файл (.txt)");
    System.out.println("  import csv <filepath> - импорт из CSV (.csv)");
    System.out.println("  transfer <recipientLogin> <amount> [comment] - перевод пользователю");
    System.out.println("-------------------------------------------------------------------------");
    System.out.println(" "); System.out.println(" ");
    System.out.println("* Без filepath файл создаётся в корне проекта (wallet.csv / report.txt)");
    System.out.println("  help - эта справка");
  }
}

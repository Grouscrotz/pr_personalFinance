package ru.promoit.finance.service;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import ru.promoit.finance.exception.FinanceException;
import ru.promoit.finance.model.Transaction;
import ru.promoit.finance.model.TransactionType;
import ru.promoit.finance.model.Wallet;

public class ReportService {
  private static final DateTimeFormatter DATE_TIME_FORMATTER =
      DateTimeFormatter.ISO_LOCAL_DATE_TIME;
  private static final String UTF8_BOM = "\uFEFF";
  private static final Path DEFAULT_CSV_PATH = Paths.get("wallet.csv");
  private static final Path DEFAULT_TEXT_PATH = Paths.get("report.txt");

  public String buildSummary(Wallet wallet) {
    if (wallet == null) {
      throw new FinanceException("Кошелёк не может быть null");
    }
    StringBuilder builder = new StringBuilder();
    double totalIncome = sumByType(wallet, TransactionType.INCOME);
    double totalExpense = sumByType(wallet, TransactionType.EXPENSE);

    builder.append("Общий доход: ").append(format(totalIncome)).append(System.lineSeparator());
    builder.append("Доходы по категориям:").append(System.lineSeparator());
    for (Map.Entry<String, Double> entry :
        sorted(getByType(wallet, TransactionType.INCOME)).entrySet()) {
      builder
          .append("  ")
          .append(entry.getKey())
          .append(": ")
          .append(format(entry.getValue()))
          .append(System.lineSeparator());
    }
    builder.append("Общие расходы: ").append(format(totalExpense)).append(System.lineSeparator());
    builder.append("Расходы по категориям:").append(System.lineSeparator());
    for (Map.Entry<String, Double> entry :
        sorted(getByType(wallet, TransactionType.EXPENSE)).entrySet()) {
      builder
          .append("  ")
          .append(entry.getKey())
          .append(": ")
          .append(format(entry.getValue()))
          .append(System.lineSeparator());
    }
    builder.append("Бюджеты:").append(System.lineSeparator());
    Map<String, Double> expenses = getByType(wallet, TransactionType.EXPENSE);
    for (Map.Entry<String, Double> entry : new TreeMap<>(wallet.getBudgets()).entrySet()) {
      String category = entry.getKey();
      double budget = entry.getValue();
      double spent = expenses.getOrDefault(category, 0.0);
      double remaining = budget - spent;
      builder
          .append("  ")
          .append(category)
          .append(": лимит ")
          .append(format(budget))
          .append(", остаток ")
          .append(format(remaining))
          .append(System.lineSeparator());
    }
    return builder.toString();
  }

  public String formatCategorySummary(FinanceService.CategorySummary summary) {
    StringBuilder builder = new StringBuilder();
    if (!summary.missingCategories.isEmpty()) {
      builder
          .append("Не найдены категории: ")
          .append(String.join(", ", summary.missingCategories))
          .append(System.lineSeparator());
    }
    builder
        .append("Сумма доходов по выбранным категориям: ")
        .append(format(summary.totalIncome))
        .append(System.lineSeparator());
    builder
        .append("Сумма расходов по выбранным категориям: ")
        .append(format(summary.totalExpense))
        .append(System.lineSeparator());
    return builder.toString();
  }

  public String formatPeriodSummary(FinanceService.PeriodSummary summary) {
    StringBuilder builder = new StringBuilder();
    builder
        .append("Период: ")
        .append(summary.from)
        .append(" - ")
        .append(summary.to)
        .append(System.lineSeparator());
    builder.append("Доходы: ").append(format(summary.totalIncome)).append(System.lineSeparator());
    builder.append("Расходы: ").append(format(summary.totalExpense)).append(System.lineSeparator());
    return builder.toString();
  }

  public Path saveToFile(String content) {
    return saveToFile(content, DEFAULT_TEXT_PATH);
  }

  public Path saveToFile(String content, String filePath) {
    return saveToFile(content, Paths.get(filePath));
  }

  public Path saveToFile(String content, Path filePath) {
    Path target = withExtension(filePath, "txt");
    try {
      if (target.getParent() != null) {
        Files.createDirectories(target.getParent());
      }
      try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
        writer.write(content);
      }
      return target;
    } catch (Exception e) {
      throw new FinanceException("Не удалось сохранить отчёт в файл: " + e.getMessage(), e);
    }
  }

  public Path exportCsv(Wallet wallet) {
    return exportCsv(wallet, DEFAULT_CSV_PATH);
  }

  public Path exportCsv(Wallet wallet, String filePath) {
    return exportCsv(wallet, Paths.get(filePath));
  }

  public Path exportCsv(Wallet wallet, Path filePath) {
    if (wallet == null) {
      throw new FinanceException("Кошелёк не может быть null");
    }
    Path target = withExtension(filePath, "csv");
    try {
      if (target.getParent() != null) {
        Files.createDirectories(target.getParent());
      }
      try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
        writer.write(UTF8_BOM);
        writer.write("id,type,category,amount,timestamp,description");
        writer.newLine();
        for (Transaction transaction : wallet.getTransactions()) {
          writer.write(toCsvField(transaction.getId()));
          writer.write(",");
          writer.write(toCsvField(transaction.getType().name()));
          writer.write(",");
          writer.write(toCsvField(transaction.getCategory()));
          writer.write(",");
          writer.write(toCsvField(String.valueOf(transaction.getAmount())));
          writer.write(",");
          writer.write(toCsvField(transaction.getTimestamp().format(DATE_TIME_FORMATTER)));
          writer.write(",");
          writer.write(toCsvField(transaction.getDescription()));
          writer.newLine();
        }
      }
      return target;
    } catch (Exception e) {
      throw new FinanceException("Не удалось экспортировать CSV: " + e.getMessage(), e);
    }
  }

  public void importCsv(Wallet wallet, String filePath) {
    importCsv(wallet, Paths.get(filePath));
  }

  public void importCsv(Wallet wallet, Path filePath) {
    if (wallet == null) {
      throw new FinanceException("Кошелёк не может быть null");
    }
    Path source = withExtension(filePath, "csv");
    if (!Files.exists(source)) {
      throw new FinanceException("Файл не найден: " + source);
    }
    try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
      String header = reader.readLine();
      if (header != null && header.startsWith(UTF8_BOM)) {
        header = header.substring(UTF8_BOM.length());
      }
      if (header == null
          || !header.trim().equalsIgnoreCase("id,type,category,amount,timestamp,description")) {
        throw new FinanceException("Некорректный заголовок CSV");
      }
      String line;
      int lineNumber = 1;
      while ((line = reader.readLine()) != null) {
        lineNumber++;
        if (line.trim().isEmpty()) {
          continue;
        }
        List<String> fields = parseCsvLine(line);
        if (fields.size() != 6) {
          throw new FinanceException("Некорректное количество полей в строке " + lineNumber);
        }
        String id = fields.get(0).trim();
        String typeValue = fields.get(1).trim().toUpperCase(Locale.ROOT);
        String category = fields.get(2).trim();
        String amountValue = fields.get(3).trim();
        String timestampValue = fields.get(4).trim();
        String description = fields.get(5);

        if (category.isEmpty()) {
          throw new FinanceException("Пустая категория в строке " + lineNumber);
        }
        TransactionType type;
        try {
          type = TransactionType.valueOf(typeValue);
        } catch (IllegalArgumentException e) {
          throw new FinanceException("Некорректный тип операции в строке " + lineNumber);
        }
        double amount;
        try {
          amount = Double.parseDouble(amountValue);
        } catch (NumberFormatException e) {
          throw new FinanceException("Некорректная сумма в строке " + lineNumber);
        }
        if (!(amount > 0)) {
          throw new FinanceException("Сумма должна быть положительной в строке " + lineNumber);
        }
        LocalDateTime timestamp;
        try {
          timestamp = LocalDateTime.parse(timestampValue, DATE_TIME_FORMATTER);
        } catch (Exception e) {
          throw new FinanceException("Некорректная дата/время в строке " + lineNumber);
        }

        Transaction transaction =
            new Transaction(
                id.isEmpty() ? null : id, type, category, amount, timestamp, description);
        wallet.getTransactions().add(transaction);
        wallet.getCategories().add(category);
        if (type == TransactionType.INCOME) {
          wallet.setBalance(wallet.getBalance() + amount);
        } else {
          wallet.setBalance(wallet.getBalance() - amount);
        }
      }
    } catch (FinanceException e) {
      throw e;
    } catch (Exception e) {
      throw new FinanceException("Не удалось импортировать CSV: " + e.getMessage(), e);
    }
  }

  private static double sumByType(Wallet wallet, TransactionType type) {
    double sum = 0.0;
    for (Transaction transaction : wallet.getTransactions()) {
      if (transaction.getType() == type) {
        sum += transaction.getAmount();
      }
    }
    return sum;
  }

  private static Map<String, Double> getByType(Wallet wallet, TransactionType type) {
    Map<String, Double> result = new TreeMap<>();
    for (Transaction transaction : wallet.getTransactions()) {
      if (transaction.getType() == type) {
        result.merge(transaction.getCategory(), transaction.getAmount(), Double::sum);
      }
    }
    return result;
  }

  private static Map<String, Double> sorted(Map<String, Double> source) {
    return new TreeMap<>(source);
  }

  private static String format(double value) {
    return String.format(Locale.US, "%.1f", value);
  }

  /**
   * Ensures the file has the requested extension. An existing extension is replaced so that the
   * chosen format always matches the file name.
   */
  public static Path withExtension(Path path, String extension) {
    if (path == null || path.getFileName() == null) {
      throw new FinanceException("Не указан путь к файлу");
    }
    String fileName = path.getFileName().toString();
    String dotExtension = "." + extension.toLowerCase(Locale.ROOT);
    if (fileName.toLowerCase(Locale.ROOT).endsWith(dotExtension)) {
      return path;
    }
    int lastDot = fileName.lastIndexOf('.');
    String nameWithoutExtension = lastDot > 0 ? fileName.substring(0, lastDot) : fileName;
    return path.resolveSibling(nameWithoutExtension + dotExtension);
  }

  private static String toCsvField(String value) {
    if (value == null) {
      return "";
    }
    if (value.contains(",")
        || value.contains("\"")
        || value.contains("\n")
        || value.contains("\r")) {
      return "\"" + value.replace("\"", "\"\"") + "\"";
    }
    return value;
  }

  private static List<String> parseCsvLine(String line) {
    List<String> fields = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean inQuotes = false;
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      if (inQuotes) {
        if (c == '"') {
          if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
            current.append('"');
            i++;
          } else {
            inQuotes = false;
          }
        } else {
          current.append(c);
        }
      } else {
        if (c == '"') {
          inQuotes = true;
        } else if (c == ',') {
          fields.add(current.toString());
          current.setLength(0);
        } else {
          current.append(c);
        }
      }
    }
    fields.add(current.toString());
    return fields;
  }
}

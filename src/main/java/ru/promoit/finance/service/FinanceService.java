package ru.promoit.finance.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import ru.promoit.finance.exception.FinanceException;
import ru.promoit.finance.model.Transaction;
import ru.promoit.finance.model.TransactionType;
import ru.promoit.finance.model.Wallet;
import ru.promoit.finance.repository.UserRepository;
import ru.promoit.finance.repository.WalletStorage;

public class FinanceService {
  private final AuthService authService;
  private final WalletStorage walletStorage;
  private final UserRepository userRepository;

  public FinanceService(AuthService authService, WalletStorage walletStorage) {
    this(authService, walletStorage, null);
  }

  public FinanceService(
      AuthService authService, WalletStorage walletStorage, UserRepository userRepository) {
    this.authService = authService;
    this.walletStorage = walletStorage;
    this.userRepository = userRepository;
  }

  private Wallet currentWallet() {
    return authService.getCurrentWallet();
  }

  private void requirePositive(double amount) {
    if (!(amount > 0) || Double.isNaN(amount) || Double.isInfinite(amount)) {
      throw new FinanceException("Сумма должна быть положительным числом");
    }
  }

  private String normalizeCategory(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new FinanceException("Название категории не может быть пустым");
    }
    return raw.trim().replaceAll("\\s+", " ");
  }

  private String resolveCategory(Wallet wallet, String raw, boolean createIfMissing) {
    String cleaned = normalizeCategory(raw);
    for (String existing : wallet.getCategories()) {
      if (existing.equalsIgnoreCase(cleaned)) {
        return existing;
      }
    }
    for (String existing : wallet.getBudgets().keySet()) {
      if (existing.equalsIgnoreCase(cleaned)) {
        wallet.getCategories().add(existing);
        return existing;
      }
    }
    if (createIfMissing) {
      wallet.getCategories().add(cleaned);
      return cleaned;
    }
    throw new FinanceException("Категория '" + raw + "' не найдена");
  }

  public void addIncome(String categoryRaw, double amount, String description) {
    requirePositive(amount);
    Wallet wallet = currentWallet();
    String category = resolveCategory(wallet, categoryRaw, true);
    wallet
        .getTransactions()
        .add(new Transaction(TransactionType.INCOME, category, amount, description));
    wallet.setBalance(wallet.getBalance() + amount);
  }

  public List<String> addExpense(String categoryRaw, double amount, String description) {
    requirePositive(amount);
    Wallet wallet = currentWallet();
    String category = resolveCategory(wallet, categoryRaw, true);
    wallet
        .getTransactions()
        .add(new Transaction(TransactionType.EXPENSE, category, amount, description));
    wallet.setBalance(wallet.getBalance() - amount);
    return analyzeAfterChange(wallet, category);
  }

  public void addCategory(String name) {
    Wallet wallet = currentWallet();
    String cleaned = normalizeCategory(name);
    for (String existing : wallet.getCategories()) {
      if (existing.equalsIgnoreCase(cleaned)) {
        throw new FinanceException("Категория '" + cleaned + "' уже существует");
      }
    }
    wallet.getCategories().add(cleaned);
  }

  public void renameCategory(String oldNameRaw, String newNameRaw) {
    Wallet wallet = currentWallet();
    String oldName = resolveCategory(wallet, oldNameRaw, false);
    String newName = normalizeCategory(newNameRaw);
    if (!oldName.equalsIgnoreCase(newName)) {
      for (String existing : wallet.getCategories()) {
        if (existing.equalsIgnoreCase(newName)) {
          throw new FinanceException("Категория '" + newName + "' уже существует");
        }
      }
    }
    if (oldName.equals(newName)) {
      return;
    }
    wallet.getCategories().remove(oldName);
    wallet.getCategories().add(newName);
    if (wallet.getBudgets().containsKey(oldName)) {
      Double budget = wallet.getBudgets().remove(oldName);
      wallet.getBudgets().put(newName, budget);
    }
    for (Transaction transaction : wallet.getTransactions()) {
      if (transaction.getCategory() != null
          && transaction.getCategory().equalsIgnoreCase(oldName)) {
        transaction.setCategory(newName);
      }
    }
  }

  public void deleteCategory(String nameRaw) {
    Wallet wallet = currentWallet();
    String name = resolveCategory(wallet, nameRaw, false);
    wallet.getCategories().remove(name);
    wallet.getBudgets().remove(name);
  }

  public void setBudget(String categoryRaw, double limit) {
    requirePositive(limit);
    Wallet wallet = currentWallet();
    String category = resolveCategory(wallet, categoryRaw, true);
    wallet.getBudgets().put(category, limit);
  }

  public void removeBudget(String categoryRaw) {
    Wallet wallet = currentWallet();
    String category = resolveCategory(wallet, categoryRaw, false);
    if (!wallet.getBudgets().containsKey(category)) {
      throw new FinanceException("Бюджет для категории '" + category + "' не установлен");
    }
    wallet.getBudgets().remove(category);
  }

  public double getBudgetRemaining(String categoryRaw) {
    Wallet wallet = currentWallet();
    String category = resolveCategory(wallet, categoryRaw, false);
    Double budget = wallet.getBudgets().get(category);
    if (budget == null) {
      throw new FinanceException("Бюджет для категории '" + category + "' не установлен");
    }
    return budget - expenseByCategory(wallet).getOrDefault(category, 0.0);
  }

  public double getTotalIncome() {
    return getTotalIncome(currentWallet());
  }

  public double getTotalExpense() {
    return getTotalExpense(currentWallet());
  }

  public Map<String, Double> getIncomeByCategory() {
    return getIncomeByCategory(currentWallet());
  }

  public Map<String, Double> getExpenseByCategory() {
    return getExpenseByCategory(currentWallet());
  }

  public static class CategorySummary {
    public final List<String> requestedCategories;
    public final List<String> foundCategories;
    public final List<String> missingCategories;
    public final double totalIncome;
    public final double totalExpense;

    public CategorySummary(
        List<String> requestedCategories,
        List<String> foundCategories,
        List<String> missingCategories,
        double totalIncome,
        double totalExpense) {
      this.requestedCategories = requestedCategories;
      this.foundCategories = foundCategories;
      this.missingCategories = missingCategories;
      this.totalIncome = totalIncome;
      this.totalExpense = totalExpense;
    }
  }

  public CategorySummary summarizeCategories(List<String> requestedCategories) {
    Wallet wallet = currentWallet();
    List<String> found = new ArrayList<>();
    List<String> missing = new ArrayList<>();
    double income = 0.0;
    double expense = 0.0;
    Map<String, Double> incomeByCategory = getIncomeByCategory(wallet);
    Map<String, Double> expenseByCategory = getExpenseByCategory(wallet);
    for (String requested : requestedCategories) {
      String category = null;
      String cleaned = normalizeCategory(requested);
      for (String existing : wallet.getCategories()) {
        if (existing.equalsIgnoreCase(cleaned)) {
          category = existing;
          break;
        }
      }
      if (category == null) {
        for (String existing : wallet.getBudgets().keySet()) {
          if (existing.equalsIgnoreCase(cleaned)) {
            category = existing;
            break;
          }
        }
      }
      if (category == null) {
        missing.add(cleaned);
      } else {
        found.add(category);
        income += incomeByCategory.getOrDefault(category, 0.0);
        expense += expenseByCategory.getOrDefault(category, 0.0);
      }
    }
    return new CategorySummary(
        new ArrayList<>(requestedCategories), found, missing, income, expense);
  }

  public static class PeriodSummary {
    public final LocalDate from;
    public final LocalDate to;
    public final double totalIncome;
    public final double totalExpense;

    public PeriodSummary(LocalDate from, LocalDate to, double totalIncome, double totalExpense) {
      this.from = from;
      this.to = to;
      this.totalIncome = totalIncome;
      this.totalExpense = totalExpense;
    }
  }

  public PeriodSummary summarizePeriod(LocalDate from, LocalDate to) {
    if (from == null || to == null) {
      throw new FinanceException("Даты периода не могут быть пустыми");
    }
    if (from.isAfter(to)) {
      throw new FinanceException("Дата начала периода не может быть позже даты окончания");
    }
    Wallet wallet = currentWallet();
    double income = 0.0;
    double expense = 0.0;
    for (Transaction transaction : wallet.getTransactions()) {
      LocalDate date = transaction.getTimestamp().toLocalDate();
      if (!date.isBefore(from) && !date.isAfter(to)) {
        if (transaction.getType() == TransactionType.INCOME) {
          income += transaction.getAmount();
        } else {
          expense += transaction.getAmount();
        }
      }
    }
    return new PeriodSummary(from, to, income, expense);
  }

  public List<String> transfer(String recipientLogin, double amount, String comment) {
    requirePositive(amount);
    if (recipientLogin == null || recipientLogin.isBlank()) {
      throw new FinanceException("Логин получателя не может быть пустым");
    }
    String senderLogin = authService.getCurrentLogin();
    if (senderLogin == null) {
      throw new FinanceException("Пользователь не авторизован");
    }
    if (recipientLogin.equals(senderLogin)) {
      throw new FinanceException("Нельзя перевести средства самому себе");
    }
    if (userRepository == null || !userRepository.exists(recipientLogin)) {
      throw new FinanceException("Получатель '" + recipientLogin + "' не найден");
    }
    Wallet senderWallet = currentWallet();
    if (senderWallet.getBalance() < amount) {
      throw new FinanceException("Недостаточно средств для перевода");
    }
    String description = "Перевод пользователю " + recipientLogin;
    if (comment != null && !comment.isBlank()) {
      description += ": " + comment.trim();
    }
    addExpense("Переводы", amount, description);

    Wallet recipientWallet = walletStorage.load(recipientLogin);
    String recipientCategory = resolveCategory(recipientWallet, "Переводы", true);
    String incomeDescription = "Перевод от " + senderLogin;
    if (comment != null && !comment.isBlank()) {
      incomeDescription += ": " + comment.trim();
    }
    recipientWallet
        .getTransactions()
        .add(new Transaction(TransactionType.INCOME, recipientCategory, amount, incomeDescription));
    recipientWallet.setBalance(recipientWallet.getBalance() + amount);
    walletStorage.save(recipientLogin, recipientWallet);

    return analyzeAfterChange(senderWallet, "Переводы");
  }

  private List<String> analyzeAfterChange(Wallet wallet, String category) {
    List<String> alerts = new ArrayList<>();
    double categoryExpense = expenseByCategory(wallet).getOrDefault(category, 0.0);
    Double budget = wallet.getBudgets().get(category);
    if (budget != null && budget > 0) {
      double ratio = categoryExpense / budget;
      if (ratio >= 0.8 && ratio < 1.0) {
        alerts.add(
            "Предупреждение: расходы по категории '"
                + category
                + "' достигли "
                + Math.round(ratio * 100)
                + "% от бюджета");
      }
      if (categoryExpense > budget) {
        alerts.add(
            "Превышен бюджет категории '"
                + category
                + "': перерасход "
                + formatNumber(categoryExpense - budget));
      }
    } else if (budget != null && budget <= 0 && categoryExpense > budget) {
      alerts.add(
          "Превышен бюджет категории '"
              + category
              + "': перерасход "
              + formatNumber(categoryExpense - budget));
    }
    double totalIncome = getTotalIncome(wallet);
    double totalExpense = getTotalExpense(wallet);
    if (wallet.getBalance() <= 0) {
      alerts.add(
          "Внимание: баланс стал "
              + formatNumber(wallet.getBalance())
              + " (нулевой или отрицательный)");
    }
    if (totalExpense > totalIncome) {
      alerts.add("Внимание: общие расходы превысили общие доходы");
    }
    return alerts;
  }

  private double getTotalIncome(Wallet wallet) {
    double sum = 0.0;
    for (Transaction transaction : wallet.getTransactions()) {
      if (transaction.getType() == TransactionType.INCOME) {
        sum += transaction.getAmount();
      }
    }
    return sum;
  }

  private double getTotalExpense(Wallet wallet) {
    double sum = 0.0;
    for (Transaction transaction : wallet.getTransactions()) {
      if (transaction.getType() == TransactionType.EXPENSE) {
        sum += transaction.getAmount();
      }
    }
    return sum;
  }

  private Map<String, Double> getIncomeByCategory(Wallet wallet) {
    Map<String, Double> result = new TreeMap<>();
    for (Transaction transaction : wallet.getTransactions()) {
      if (transaction.getType() == TransactionType.INCOME) {
        result.merge(transaction.getCategory(), transaction.getAmount(), Double::sum);
      }
    }
    return result;
  }

  private Map<String, Double> getExpenseByCategory(Wallet wallet) {
    Map<String, Double> result = new TreeMap<>();
    for (Transaction transaction : wallet.getTransactions()) {
      if (transaction.getType() == TransactionType.EXPENSE) {
        result.merge(transaction.getCategory(), transaction.getAmount(), Double::sum);
      }
    }
    return result;
  }

  private Map<String, Double> expenseByCategory(Wallet wallet) {
    return getExpenseByCategory(wallet);
  }

  private static String formatNumber(double value) {
    return String.format(java.util.Locale.US, "%.1f", value);
  }
}

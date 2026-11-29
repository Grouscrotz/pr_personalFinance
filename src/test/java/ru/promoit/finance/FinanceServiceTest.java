package ru.promoit.finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.promoit.finance.exception.FinanceException;
import ru.promoit.finance.model.Wallet;
import ru.promoit.finance.repository.FileWalletStorage;
import ru.promoit.finance.repository.InMemoryUserRepository;
import ru.promoit.finance.repository.UserRepository;
import ru.promoit.finance.repository.WalletStorage;
import ru.promoit.finance.service.AuthService;
import ru.promoit.finance.service.FinanceService;

class FinanceServiceTest {
  @TempDir Path tempDir;

  private AuthService authService;
  private FinanceService financeService;

  @BeforeEach
  void setUp() {
    UserRepository userRepository = new InMemoryUserRepository(tempDir.resolve("users.json"));
    WalletStorage walletStorage = new FileWalletStorage(tempDir);
    authService = new AuthService(userRepository, walletStorage);
    financeService = new FinanceService(authService, walletStorage, userRepository);
    authService.register("alice", "secret");
    authService.login("alice", "secret");
  }

  @Test
  void incomeAndExpenseRecalculateBalance() {
    financeService.addIncome("Зарплата", 1000.0, "оклад");
    financeService.addExpense("Еда", 300.0, "обед");

    Wallet wallet = authService.getCurrentWallet();
    assertEquals(700.0, wallet.getBalance(), 0.001);
    assertEquals(1000.0, financeService.getTotalIncome(), 0.001);
    assertEquals(300.0, financeService.getTotalExpense(), 0.001);
  }

  @Test
  void budgetRemainingPositiveZeroAndNegative() {
    financeService.setBudget("Еда", 400.0);
    financeService.addExpense("Еда", 100.0, "");
    assertEquals(300.0, financeService.getBudgetRemaining("Еда"), 0.001);

    financeService.setBudget("Транспорт", 100.0);
    financeService.addExpense("Транспорт", 100.0, "");
    assertEquals(0.0, financeService.getBudgetRemaining("Транспорт"), 0.001);

    financeService.setBudget("Коммунальные", 2500.0);
    financeService.addExpense("Коммунальные", 3000.0, "");
    assertEquals(-500.0, financeService.getBudgetRemaining("Коммунальные"), 0.001);
  }

  @Test
  void alertWhenCategoryReachesEightyPercent() {
    financeService.setBudget("Еда", 100.0);
    List<String> alerts = financeService.addExpense("Еда", 80.0, "");
    assertTrue(alerts.stream().anyMatch(a -> a.contains("80%")));
  }

  @Test
  void alertWhenCategoryExceedsBudget() {
    financeService.setBudget("Еда", 100.0);
    List<String> alerts = financeService.addExpense("Еда", 120.0, "");
    assertTrue(alerts.stream().anyMatch(a -> a.contains("Превышен бюджет")));
  }

  @Test
  void alertWhenBalanceIsZeroOrNegative() {
    financeService.addIncome("Зарплата", 100.0, "");
    List<String> alerts = financeService.addExpense("Еда", 100.0, "");
    assertTrue(alerts.stream().anyMatch(a -> a.contains("баланс стал")));
  }

  @Test
  void summarizeCategoriesWithMissingCategory() {
    financeService.addIncome("Еда", 10.0, "");
    financeService.addExpense("Транспорт", 4.0, "");
    FinanceService.CategorySummary summary =
        financeService.summarizeCategories(List.of("Еда", "Транспорт", "Отпуск"));

    assertEquals(10.0, summary.totalIncome, 0.001);
    assertEquals(4.0, summary.totalExpense, 0.001);
    assertTrue(summary.foundCategories.contains("Еда"));
    assertTrue(summary.foundCategories.contains("Транспорт"));
    assertEquals(List.of("Отпуск"), summary.missingCategories);
  }

  @Test
  void summarizePeriodFiltersTransactions() {
    financeService.addIncome("Зарплата", 500.0, "");
    financeService.addExpense("Еда", 100.0, "");
    LocalDate today = LocalDate.now();
    FinanceService.PeriodSummary summary = financeService.summarizePeriod(today, today);
    assertEquals(500.0, summary.totalIncome, 0.001);
    assertEquals(100.0, summary.totalExpense, 0.001);

    FinanceService.PeriodSummary empty =
        financeService.summarizePeriod(today.minusDays(10), today.minusDays(5));
    assertEquals(0.0, empty.totalIncome, 0.001);
    assertEquals(0.0, empty.totalExpense, 0.001);
  }

  @Test
  void renameAndDeleteCategoryUpdatesData() {
    financeService.addCategory("Еда");
    financeService.addIncome("Еда", 100.0, "");
    financeService.setBudget("Еда", 200.0);

    financeService.renameCategory("Еда", "Питание");

    Wallet wallet = authService.getCurrentWallet();
    assertTrue(wallet.getCategories().contains("Питание"));
    assertFalse(wallet.getCategories().contains("Еда"));
    assertTrue(wallet.getBudgets().containsKey("Питание"));
    assertEquals(
        1,
        wallet.getTransactions().stream().filter(t -> t.getCategory().equals("Питание")).count());

    financeService.deleteCategory("Питание");
    assertFalse(wallet.getCategories().contains("Питание"));
    assertFalse(wallet.getBudgets().containsKey("Питание"));
  }

  @Test
  void transferBetweenUsersUpdatesBothBalances() {
    AuthService recipientAuth =
        new AuthService(authService.getUserRepository(), authService.getWalletStorage());
    recipientAuth.register("bob", "secret");

    financeService.addIncome("Зарплата", 1000.0, "");
    List<String> alerts = financeService.transfer("bob", 250.0, "подарок");

    assertEquals(750.0, authService.getCurrentWallet().getBalance(), 0.001);
    Wallet bobWallet = authService.getWalletStorage().load("bob");
    assertEquals(250.0, bobWallet.getBalance(), 0.001);
    assertTrue(
        bobWallet.getTransactions().stream().anyMatch(t -> t.getCategory().equals("Переводы")));
  }

  @Test
  void transferRejectsInvalidCases() {
    financeService.addIncome("Зарплата", 100.0, "");
    assertThrows(FinanceException.class, () -> financeService.transfer("alice", 10.0, ""));
    assertThrows(FinanceException.class, () -> financeService.transfer("nobody", 10.0, ""));
    assertThrows(FinanceException.class, () -> financeService.transfer("bob", 0.0, ""));
    assertThrows(FinanceException.class, () -> financeService.transfer("bob", -5.0, ""));
  }

  @Test
  void transferRejectsInsufficientFunds() {
    AuthService helper =
        new AuthService(authService.getUserRepository(), authService.getWalletStorage());
    helper.register("bob", "secret");
    assertThrows(FinanceException.class, () -> financeService.transfer("bob", 10.0, ""));
  }

  @Test
  void expenseCreatesCategoryAutomatically() {
    financeService.addExpense("Новая категория", 5.0, "");
    assertTrue(authService.getCurrentWallet().getCategories().contains("Новая категория"));
  }
}

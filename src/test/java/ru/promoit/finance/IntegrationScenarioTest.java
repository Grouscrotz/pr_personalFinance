package ru.promoit.finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.promoit.finance.repository.FileWalletStorage;
import ru.promoit.finance.repository.InMemoryUserRepository;
import ru.promoit.finance.repository.UserRepository;
import ru.promoit.finance.repository.WalletStorage;
import ru.promoit.finance.service.AuthService;
import ru.promoit.finance.service.FinanceService;
import ru.promoit.finance.service.ReportService;

class IntegrationScenarioTest {
  @TempDir Path tempDir;

  @Test
  void controlScenarioMatchesExpectedTotals() {
    UserRepository userRepository = new InMemoryUserRepository(tempDir.resolve("users.json"));
    WalletStorage walletStorage = new FileWalletStorage(tempDir);
    AuthService authService = new AuthService(userRepository, walletStorage);
    FinanceService financeService = new FinanceService(authService, walletStorage, userRepository);
    ReportService reportService = new ReportService();

    authService.register("user", "password");
    authService.login("user", "password");

    financeService.addExpense("Еда", 300.0, "");
    financeService.addExpense("Еда", 500.0, "");
    financeService.addExpense("Развлечения", 3000.0, "");
    financeService.addExpense("Коммунальные услуги", 3000.0, "");
    financeService.addExpense("Такси", 1500.0, "");

    financeService.addIncome("Зарплата", 20000.0, "");
    financeService.addIncome("Зарплата", 40000.0, "");
    financeService.addIncome("Бонус", 3000.0, "");

    financeService.setBudget("Еда", 4000.0);
    financeService.setBudget("Развлечения", 3000.0);
    financeService.setBudget("Коммунальные услуги", 2500.0);

    assertEquals(63000.0, financeService.getTotalIncome(), 0.001);
    assertEquals(60000.0, financeService.getIncomeByCategory().get("Зарплата"), 0.001);
    assertEquals(8300.0, financeService.getTotalExpense(), 0.001);

    assertEquals(-500.0, financeService.getBudgetRemaining("Коммунальные услуги"), 0.001);
    assertEquals(3200.0, financeService.getBudgetRemaining("Еда"), 0.001);
    assertEquals(0.0, financeService.getBudgetRemaining("Развлечения"), 0.001);

    String summary = reportService.buildSummary(authService.getCurrentWallet());
    assertTrue(summary.contains("63000.0"));
    assertTrue(summary.contains("60000.0"));
    assertTrue(summary.contains("8300.0"));
    assertTrue(summary.contains("-500.0"));
    assertTrue(summary.contains("3200.0"));
  }
}

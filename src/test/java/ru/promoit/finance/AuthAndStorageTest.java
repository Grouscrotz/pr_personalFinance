package ru.promoit.finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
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
import ru.promoit.finance.service.ReportService;

class AuthAndStorageTest {
  @TempDir Path tempDir;

  private UserRepository userRepository;
  private WalletStorage walletStorage;
  private AuthService authService;
  private FinanceService financeService;
  private ReportService reportService;

  @BeforeEach
  void setUp() {
    userRepository = new InMemoryUserRepository(tempDir.resolve("users.json"));
    walletStorage = new FileWalletStorage(tempDir);
    authService = new AuthService(userRepository, walletStorage);
    financeService = new FinanceService(authService, walletStorage, userRepository);
    reportService = new ReportService();
  }

  @Test
  void registerAndLoginSuccess() {
    authService.register("alice", "secret");
    authService.login("alice", "secret");
    assertTrue(authService.isLoggedIn());
    assertEquals("alice", authService.getCurrentLogin());
  }

  @Test
  void loginFailsForWrongPassword() {
    authService.register("alice", "secret");
    assertThrows(FinanceException.class, () -> authService.login("alice", "wrong"));
  }

  @Test
  void loginFailsForUnknownUser() {
    assertThrows(FinanceException.class, () -> authService.login("ghost", "secret"));
  }

  @Test
  void walletIsSavedOnLogoutAndRestoredOnLogin() {
    authService.register("alice", "secret");
    authService.login("alice", "secret");
    financeService.addIncome("Зарплата", 1000.0, "");
    financeService.addExpense("Еда", 250.0, "");
    financeService.setBudget("Еда", 400.0);
    authService.logout();

    authService.login("alice", "secret");
    Wallet wallet = authService.getCurrentWallet();
    assertEquals(750.0, wallet.getBalance(), 0.001);
    assertEquals(2, wallet.getTransactions().size());
    assertEquals(400.0, wallet.getBudgets().get("Еда"), 0.001);
  }

  @Test
  void exportAndImportCsv() {
    authService.register("alice", "secret");
    authService.login("alice", "secret");
    financeService.addIncome("Зарплата", 1000.0, "оклад");
    financeService.addExpense("Еда", 250.0, "обед");
    Path csv = tempDir.resolve("wallet.csv");
    reportService.exportCsv(authService.getCurrentWallet(), csv);
    assertTrue(java.nio.file.Files.exists(csv));

    authService.register("bob", "secret");
    authService.login("bob", "secret");
    reportService.importCsv(authService.getCurrentWallet(), csv);
    assertEquals(750.0, authService.getCurrentWallet().getBalance(), 0.001);
    assertEquals(2, authService.getCurrentWallet().getTransactions().size());
  }

  @Test
  void transferToNotLoggedInRecipientIsStored() {
    authService.register("alice", "secret");
    authService.register("bob", "secret");
    authService.login("alice", "secret");
    financeService.addIncome("Зарплата", 500.0, "");
    financeService.transfer("bob", 120.0, "перевод");

    authService.logout();
    authService.login("bob", "secret");
    assertEquals(120.0, authService.getCurrentWallet().getBalance(), 0.001);
    assertTrue(
        authService.getCurrentWallet().getTransactions().stream()
            .anyMatch(t -> t.getCategory().equals("Переводы")));
  }

  @Test
  void passwordIsStoredAsHashNotPlainText() {
    authService.register("alice", "secret");
    assertTrue(authService.getUserRepository().findByLogin("alice").isPresent());
    String hash = authService.getUserRepository().findByLogin("alice").get().getPasswordHash();
    assertFalse(hash.equals("secret"));
    assertEquals(64, hash.length());
  }
}

package ru.promoit.finance;

import java.nio.file.Path;
import java.nio.file.Paths;
import ru.promoit.finance.cli.ConsoleInterface;
import ru.promoit.finance.repository.FileWalletStorage;
import ru.promoit.finance.repository.InMemoryUserRepository;
import ru.promoit.finance.repository.UserRepository;
import ru.promoit.finance.repository.WalletStorage;
import ru.promoit.finance.service.AuthService;
import ru.promoit.finance.service.FinanceService;
import ru.promoit.finance.service.ReportService;

public class Main {
  public static void main(String[] args) {
    Path dataDirectory = Paths.get("data");
    UserRepository userRepository = new InMemoryUserRepository(dataDirectory.resolve("users.json"));
    WalletStorage walletStorage = new FileWalletStorage(dataDirectory);
    AuthService authService = new AuthService(userRepository, walletStorage);
    FinanceService financeService = new FinanceService(authService, walletStorage, userRepository);
    ReportService reportService = new ReportService();
    ConsoleInterface consoleInterface =
        new ConsoleInterface(authService, financeService, reportService);

    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(
                () -> {
                  try {
                    authService.logout();
                  } catch (Exception ignored) {
                  }
                }));

    consoleInterface.run();
  }
}

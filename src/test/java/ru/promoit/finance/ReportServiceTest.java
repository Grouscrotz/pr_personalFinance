package ru.promoit.finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.promoit.finance.model.Transaction;
import ru.promoit.finance.model.TransactionType;
import ru.promoit.finance.model.Wallet;
import ru.promoit.finance.service.ReportService;

class ReportServiceTest {
  @TempDir Path tempDir;

  private ReportService reportService;
  private Wallet wallet;

  @BeforeEach
  void setUp() {
    reportService = new ReportService();
    wallet = new Wallet();
    wallet
        .getTransactions()
        .add(
            new Transaction(
                "t1",
                TransactionType.INCOME,
                "Зарплата",
                1000.0,
                LocalDateTime.of(2026, 1, 2, 3, 4, 5),
                "оклад"));
    wallet
        .getTransactions()
        .add(
            new Transaction(
                "t2",
                TransactionType.EXPENSE,
                "Еда",
                250.5,
                LocalDateTime.of(2026, 1, 3, 12, 0, 0),
                "обед"));
  }

  @Test
  void exportCsvAddsExtensionAndWritesTable() throws Exception {
    Path actual = reportService.exportCsv(wallet, tempDir.resolve("wallet"));

    assertEquals(tempDir.resolve("wallet.csv"), actual);
    assertTrue(Files.exists(actual));
    List<String> lines = Files.readAllLines(actual, StandardCharsets.UTF_8);
    assertEquals("\uFEFFid,type,category,amount,timestamp,description", lines.get(0));
    assertEquals(3, lines.size());
    assertEquals("t1,INCOME,Зарплата,1000.0,2026-01-02T03:04:05,оклад", lines.get(1));
    assertEquals("t2,EXPENSE,Еда,250.5,2026-01-03T12:00:00,обед", lines.get(2));
  }

  @Test
  void exportCsvReplacesWrongExtension() {
    Path actual = reportService.exportCsv(wallet, tempDir.resolve("wallet.txt"));

    assertEquals(tempDir.resolve("wallet.csv"), actual);
    assertTrue(Files.exists(actual));
  }

  @Test
  void saveToFileAddsTxtExtension() throws Exception {
    Path actual = reportService.saveToFile("Отчёт", tempDir.resolve("report"));

    assertEquals(tempDir.resolve("report.txt"), actual);
    assertEquals("Отчёт", Files.readString(actual, StandardCharsets.UTF_8));
  }

  @Test
  void csvKeepsColumnsWhenFieldsContainCommasAndQuotes() {
    wallet.getTransactions().clear();
    wallet
        .getTransactions()
        .add(
            new Transaction(
                "t3",
                TransactionType.INCOME,
                "Зарплата, аванс",
                10.0,
                LocalDateTime.of(2026, 2, 1, 9, 0, 0),
                "премия \"бонус\""));

    Path exported = reportService.exportCsv(wallet, tempDir.resolve("quoted"));
    Wallet restored = new Wallet();
    reportService.importCsv(restored, exported);

    assertEquals(1, restored.getTransactions().size());
    assertEquals("Зарплата, аванс", restored.getTransactions().get(0).getCategory());
    assertEquals("премия \"бонус\"", restored.getTransactions().get(0).getDescription());
  }

  @Test
  void importCsvFindsFileWithAddedExtension() {
    reportService.exportCsv(wallet, tempDir.resolve("backup"));
    Wallet restored = new Wallet();

    reportService.importCsv(restored, tempDir.resolve("backup"));

    assertEquals(2, restored.getTransactions().size());
  }

  @Test
  void csvHasUtf8BomForRussianText() throws Exception {
    Path actual = reportService.exportCsv(wallet, tempDir.resolve("encoded"));
    byte[] bytes = Files.readAllBytes(actual);

    assertEquals((byte) 0xEF, bytes[0]);
    assertEquals((byte) 0xBB, bytes[1]);
    assertEquals((byte) 0xBF, bytes[2]);
    assertTrue(Files.readString(actual, StandardCharsets.UTF_8).contains("Зарплата"));
  }

  @Test
  void importCsvAcceptsFileWithoutBom() throws Exception {
    Path source = tempDir.resolve("legacy.csv");
    Files.write(
        source,
        List.of(
            "id,type,category,amount,timestamp,description",
            "t4,INCOME,Зарплата,1.0,2026-03-01T10:00:00,оклад"),
        StandardCharsets.UTF_8);
    Wallet restored = new Wallet();

    reportService.importCsv(restored, source);

    assertEquals(1, restored.getTransactions().size());
    assertEquals("Зарплата", restored.getTransactions().get(0).getCategory());
  }

  @Test
  void defaultPathsAreInProjectRoot() throws Exception {
    Path csv = Paths.get("wallet.csv");
    Path txt = Paths.get("report.txt");
    boolean csvExisted = Files.exists(csv);
    boolean txtExisted = Files.exists(txt);
    try {
      assertEquals(csv, reportService.exportCsv(wallet));
      assertTrue(Files.exists(csv));
      assertEquals(txt, reportService.saveToFile("Отчёт"));
      assertTrue(Files.exists(txt));
    } finally {
      if (!csvExisted) {
        Files.deleteIfExists(csv);
      }
      if (!txtExisted) {
        Files.deleteIfExists(txt);
      }
    }
  }
}

package ru.promoit.finance.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import ru.promoit.finance.exception.FinanceException;
import ru.promoit.finance.model.Wallet;

public class FileWalletStorage implements WalletStorage {
  private final Path dataDirectory;
  private final Gson gson;

  public FileWalletStorage() {
    this(Paths.get("data"));
  }

  public FileWalletStorage(String dataDirectory) {
    this(Paths.get(dataDirectory));
  }

  public FileWalletStorage(Path dataDirectory) {
    this.dataDirectory = dataDirectory;
    this.gson = createGson();
  }

  public FileWalletStorage(java.io.File dataDirectory) {
    this(dataDirectory.toPath());
  }

  private static Gson createGson() {
    return new GsonBuilder()
        .registerTypeAdapter(
            LocalDateTime.class,
            new TypeAdapter<LocalDateTime>() {
              private static final DateTimeFormatter FORMATTER =
                  DateTimeFormatter.ISO_LOCAL_DATE_TIME;

              @Override
              public void write(JsonWriter out, LocalDateTime value) throws IOException {
                if (value == null) {
                  out.nullValue();
                } else {
                  out.value(value.format(FORMATTER));
                }
              }

              @Override
              public LocalDateTime read(JsonReader in) throws IOException {
                if (in.peek() == com.google.gson.stream.JsonToken.NULL) {
                  in.nextNull();
                  return null;
                }
                return LocalDateTime.parse(in.nextString(), FORMATTER);
              }
            })
        .setPrettyPrinting()
        .create();
  }

  private Path fileFor(String login) {
    String safe = login == null ? "unknown" : login.replaceAll("[^a-zA-Z0-9._-]", "_");
    if (safe.isBlank()) {
      safe = "unknown";
    }
    return dataDirectory.resolve("wallet_" + safe + ".json");
  }

  @Override
  public void save(String login, Wallet wallet) {
    if (login == null || login.isBlank()) {
      throw new FinanceException("Логин не может быть пустым");
    }
    if (wallet == null) {
      throw new FinanceException("Кошелёк не может быть null");
    }
    try {
      Files.createDirectories(dataDirectory);
      Path file = fileFor(login);
      try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
        gson.toJson(wallet, writer);
      }
    } catch (IOException e) {
      throw new FinanceException("Не удалось сохранить кошелёк: " + e.getMessage(), e);
    }
  }

  @Override
  public Wallet load(String login) {
    if (login == null || login.isBlank()) {
      throw new FinanceException("Логин не может быть пустым");
    }
    Path file = fileFor(login);
    if (!Files.exists(file)) {
      return new Wallet();
    }
    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      Wallet wallet = gson.fromJson(reader, Wallet.class);
      return wallet == null ? new Wallet() : wallet;
    } catch (IOException e) {
      throw new FinanceException("Не удалось загрузить кошелёк: " + e.getMessage(), e);
    }
  }

  @Override
  public boolean exists(String login) {
    return Files.exists(fileFor(login));
  }
}

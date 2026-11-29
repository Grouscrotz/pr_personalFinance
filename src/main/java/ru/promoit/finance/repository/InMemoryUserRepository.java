package ru.promoit.finance.repository;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ru.promoit.finance.exception.FinanceException;
import ru.promoit.finance.model.User;

public class InMemoryUserRepository implements UserRepository {
  private final Path storageFile;
  private final Map<String, User> users = new HashMap<>();
  private final Gson gson = new Gson();

  public InMemoryUserRepository() {
    this(Paths.get("data", "users.json"));
  }

  public InMemoryUserRepository(String storageFile) {
    this(Paths.get(storageFile));
  }

  public InMemoryUserRepository(Path storageFile) {
    this.storageFile = storageFile;
    load();
  }

  public InMemoryUserRepository(java.io.File storageFile) {
    this(storageFile.toPath());
  }

  private void load() {
    if (!Files.exists(storageFile)) {
      return;
    }
    try (Reader reader = Files.newBufferedReader(storageFile, StandardCharsets.UTF_8)) {
      Type listType = new TypeToken<List<User>>() {}.getType();
      List<User> loaded = gson.fromJson(reader, listType);
      if (loaded != null) {
        for (User user : loaded) {
          if (user != null && user.getLogin() != null) {
            users.put(user.getLogin(), user);
          }
        }
      }
    } catch (IOException e) {
      throw new FinanceException("Не удалось загрузить пользователей: " + e.getMessage(), e);
    }
  }

  private void persist() {
    try {
      if (storageFile.getParent() != null) {
        Files.createDirectories(storageFile.getParent());
      }
      try (Writer writer = Files.newBufferedWriter(storageFile, StandardCharsets.UTF_8)) {
        gson.toJson(new ArrayList<>(users.values()), writer);
      }
    } catch (IOException e) {
      throw new FinanceException("Не удалось сохранить пользователей: " + e.getMessage(), e);
    }
  }

  @Override
  public Optional<User> findByLogin(String login) {
    if (login == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(users.get(login));
  }

  @Override
  public boolean exists(String login) {
    return login != null && users.containsKey(login);
  }

  @Override
  public void save(User user) {
    if (user == null || user.getLogin() == null || user.getLogin().isBlank()) {
      throw new FinanceException("Логин пользователя не может быть пустым");
    }
    users.put(user.getLogin(), user);
    persist();
  }

  @Override
  public List<User> findAll() {
    return new ArrayList<>(users.values());
  }
}

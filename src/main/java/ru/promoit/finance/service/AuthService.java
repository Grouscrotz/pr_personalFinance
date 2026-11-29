package ru.promoit.finance.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import ru.promoit.finance.exception.FinanceException;
import ru.promoit.finance.model.User;
import ru.promoit.finance.model.Wallet;
import ru.promoit.finance.repository.UserRepository;
import ru.promoit.finance.repository.WalletStorage;

public class AuthService {
  private final UserRepository userRepository;
  private final WalletStorage walletStorage;
  private User currentUser;
  private Wallet currentWallet;

  public AuthService(UserRepository userRepository, WalletStorage walletStorage) {
    this.userRepository = userRepository;
    this.walletStorage = walletStorage;
  }

  public void register(String login, String password) {
    validateCredentials(login, password);
    if (userRepository.exists(login)) {
      throw new FinanceException("Пользователь с логином '" + login + "' уже существует");
    }
    User user = new User(login, hashPassword(password));
    userRepository.save(user);
  }

  public void login(String login, String password) {
    validateCredentials(login, password);
    User user =
        userRepository
            .findByLogin(login)
            .orElseThrow(() -> new FinanceException("Пользователь '" + login + "' не найден"));
    if (!user.getPasswordHash().equals(hashPassword(password))) {
      throw new FinanceException("Неверный пароль");
    }
    currentUser = user;
    currentWallet = walletStorage.load(login);
  }

  public void logout() {
    if (currentUser != null && currentWallet != null) {
      walletStorage.save(currentUser.getLogin(), currentWallet);
    }
    currentUser = null;
    currentWallet = null;
  }

  public boolean isLoggedIn() {
    return currentUser != null;
  }

  public User getCurrentUser() {
    if (currentUser == null) {
      throw new FinanceException("Пользователь не авторизован");
    }
    return currentUser;
  }

  public Wallet getCurrentWallet() {
    if (currentWallet == null) {
      throw new FinanceException("Пользователь не авторизован");
    }
    return currentWallet;
  }

  public String getCurrentLogin() {
    return currentUser == null ? null : currentUser.getLogin();
  }

  public UserRepository getUserRepository() {
    return userRepository;
  }

  public WalletStorage getWalletStorage() {
    return walletStorage;
  }

  private void validateCredentials(String login, String password) {
    if (login == null || login.isBlank()) {
      throw new FinanceException("Логин не может быть пустым");
    }
    if (password == null || password.isBlank()) {
      throw new FinanceException("Пароль не может быть пустым");
    }
  }

  public static String hashPassword(String password) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
      StringBuilder builder = new StringBuilder();
      for (byte b : hash) {
        builder.append(String.format("%02x", b));
      }
      return builder.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new FinanceException("Алгоритм SHA-256 недоступен", e);
    }
  }
}

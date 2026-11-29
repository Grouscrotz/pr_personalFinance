package ru.promoit.finance.repository;

import ru.promoit.finance.model.Wallet;

public interface WalletStorage {
  void save(String login, Wallet wallet);

  Wallet load(String login);

  boolean exists(String login);
}

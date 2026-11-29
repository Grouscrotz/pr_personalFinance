package ru.promoit.finance.repository;

import java.util.List;
import java.util.Optional;
import ru.promoit.finance.model.User;

public interface UserRepository {
  Optional<User> findByLogin(String login);

  boolean exists(String login);

  void save(User user);

  List<User> findAll();
}

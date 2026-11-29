package ru.promoit.finance.model;

import java.time.LocalDateTime;
import java.util.UUID;

public class Transaction {
  private String id;
  private TransactionType type;
  private String category;
  private double amount;
  private LocalDateTime timestamp;
  private String description;

  public Transaction() {}

  public Transaction(TransactionType type, String category, double amount, String description) {
    this.id = UUID.randomUUID().toString();
    this.type = type;
    this.category = category;
    this.amount = amount;
    this.timestamp = LocalDateTime.now();
    this.description = description == null ? "" : description;
  }

  public Transaction(
      String id,
      TransactionType type,
      String category,
      double amount,
      LocalDateTime timestamp,
      String description) {
    this.id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
    this.type = type;
    this.category = category;
    this.amount = amount;
    this.timestamp = timestamp == null ? LocalDateTime.now() : timestamp;
    this.description = description == null ? "" : description;
  }

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public TransactionType getType() {
    return type;
  }

  public void setType(TransactionType type) {
    this.type = type;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public double getAmount() {
    return amount;
  }

  public void setAmount(double amount) {
    this.amount = amount;
  }

  public LocalDateTime getTimestamp() {
    return timestamp;
  }

  public void setTimestamp(LocalDateTime timestamp) {
    this.timestamp = timestamp;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description == null ? "" : description;
  }
}

package ru.promoit.finance.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Wallet {
  private double balance;
  private List<Transaction> transactions;
  private Map<String, Double> budgets;
  private Set<String> categories;

  public Wallet() {
    this.balance = 0.0;
    this.transactions = new ArrayList<>();
    this.budgets = new HashMap<>();
    this.categories = new HashSet<>();
  }

  public double getBalance() {
    return balance;
  }

  public void setBalance(double balance) {
    this.balance = balance;
  }

  public List<Transaction> getTransactions() {
    if (transactions == null) {
      transactions = new ArrayList<>();
    }
    return transactions;
  }

  public void setTransactions(List<Transaction> transactions) {
    this.transactions = transactions == null ? new ArrayList<>() : transactions;
  }

  public Map<String, Double> getBudgets() {
    if (budgets == null) {
      budgets = new HashMap<>();
    }
    return budgets;
  }

  public void setBudgets(Map<String, Double> budgets) {
    this.budgets = budgets == null ? new HashMap<>() : budgets;
  }

  public Set<String> getCategories() {
    if (categories == null) {
      categories = new HashSet<>();
    }
    return categories;
  }

  public void setCategories(Set<String> categories) {
    this.categories = categories == null ? new HashSet<>() : categories;
  }
}

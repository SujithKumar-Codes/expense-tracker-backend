package com.expensetracker.backend.service;

import com.expensetracker.backend.entity.Expense;
import com.expensetracker.backend.entity.User;
import com.expensetracker.backend.repository.ExpenseRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final ExpenseTextParserService expenseTextParserService;

    public ExpenseService(ExpenseRepository expenseRepository, ExpenseTextParserService expenseTextParserService) {
        this.expenseRepository = expenseRepository;
        this.expenseTextParserService = expenseTextParserService;
    }

    public Map<String, Object> handleChatMessage(User user, String message) {
        Map<String, Object> parsed = expenseTextParserService.parse(message);
        BigDecimal amount = parsed.get("amount") == null ? null : new BigDecimal(parsed.get("amount").toString());

        if (amount == null) {
            return Map.of(
                    "success", false,
                    "message", "I could not understand the amount in that message."
            );
        }

        Expense expense = new Expense();
        expense.setUser(user);
        expense.setDescription(message.trim());
        expense.setAmount(amount);
        expense.setCategory(parsed.get("category").toString());
        expense.setExpenseDate(LocalDate.now());
        expenseRepository.save(expense);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Expense saved successfully.");
        response.put("expense", Map.of(
                "id", expense.getId(),
                "amount", expense.getAmount(),
                "category", expense.getCategory(),
                "description", expense.getDescription(),
                "date", expense.getExpenseDate().toString()
        ));
        return response;
    }

    public List<Expense> listExpenses(User user) {
        return expenseRepository.findByUserOrderByExpenseDateDescCreatedAtDesc(user);
    }

    public Expense saveExpense(User user, Map<String, Object> payload) {
        Expense expense = new Expense();
        expense.setUser(user);
        expense.setDescription(String.valueOf(payload.getOrDefault("description", "Expense")));
        expense.setAmount(new BigDecimal(payload.get("amount").toString()));
        expense.setCategory(String.valueOf(payload.getOrDefault("category", "uncategorized")));
        expense.setExpenseDate(LocalDate.parse(String.valueOf(payload.getOrDefault("date", LocalDate.now().toString()))));
        expense.setMerchant(payload.get("merchant") == null ? null : String.valueOf(payload.get("merchant")));
        expense.setPaymentMethod(payload.get("paymentMethod") == null ? null : String.valueOf(payload.get("paymentMethod")));
        expense.setNote(payload.get("note") == null ? null : String.valueOf(payload.get("note")));
        return expenseRepository.save(expense);
    }

    public Expense updateExpense(User user, Long id, Map<String, Object> payload) {
        Expense expense = expenseRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new IllegalArgumentException("Expense not found"));

        if (payload.containsKey("description")) {
            expense.setDescription(String.valueOf(payload.get("description")));
        }
        if (payload.containsKey("amount")) {
            expense.setAmount(new BigDecimal(payload.get("amount").toString()));
        }
        if (payload.containsKey("category")) {
            expense.setCategory(String.valueOf(payload.get("category")));
        }
        if (payload.containsKey("date")) {
            expense.setExpenseDate(LocalDate.parse(String.valueOf(payload.get("date"))));
        }
        if (payload.containsKey("merchant")) {
            expense.setMerchant(payload.get("merchant") == null ? null : String.valueOf(payload.get("merchant")));
        }
        if (payload.containsKey("paymentMethod")) {
            expense.setPaymentMethod(payload.get("paymentMethod") == null ? null : String.valueOf(payload.get("paymentMethod")));
        }
        if (payload.containsKey("note")) {
            expense.setNote(payload.get("note") == null ? null : String.valueOf(payload.get("note")));
        }
        return expenseRepository.save(expense);
    }

    public void deleteExpense(User user, Long id) {
        Expense expense = expenseRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new IllegalArgumentException("Expense not found"));
        expenseRepository.delete(expense);
    }
}

package com.expensetracker.backend.controller;

import com.expensetracker.backend.entity.Expense;
import com.expensetracker.backend.entity.User;
import com.expensetracker.backend.repository.UserRepository;
import com.expensetracker.backend.service.ExpenseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ExpenseController {

    private final ExpenseService expenseService;
    private final UserRepository userRepository;

    public ExpenseController(ExpenseService expenseService, UserRepository userRepository) {
        this.expenseService = expenseService;
        this.userRepository = userRepository;
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                    @RequestHeader(value = "X-Expense-Token", required = false) String expenseToken,
                                                    @RequestBody Map<String, Object> request) {
        User user = resolveUser(authorization, expenseToken);
        String message = String.valueOf(request.getOrDefault("message", ""));
        Map<String, Object> response = expenseService.handleChatMessage(user, message);
        return ResponseEntity.ok(Map.of(
                "success", response.get("success"),
                "data", Map.of(
                        "id", "chat-" + System.currentTimeMillis(),
                        "role", "assistant",
                        "content", response.get("message"),
                        "timestamp", System.currentTimeMillis(),
                        "metadata", Map.of("expenseData", response.get("expense"))
                )
        ));
    }

    @GetMapping("/expenses")
    public ResponseEntity<List<Expense>> expenses(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                  @RequestHeader(value = "X-Expense-Token", required = false) String expenseToken) {
        User user = resolveUser(authorization, expenseToken);
        return ResponseEntity.ok(expenseService.listExpenses(user));
    }

    @PostMapping("/expenses")
    public ResponseEntity<Map<String, Object>> addExpense(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                         @RequestHeader(value = "X-Expense-Token", required = false) String expenseToken,
                                                         @RequestBody Map<String, Object> payload) {
        User user = resolveUser(authorization, expenseToken);
        Expense expense = expenseService.saveExpense(user, payload);
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", Map.of(
                "id", expense.getId(),
                "amount", expense.getAmount(),
                "category", expense.getCategory(),
                "description", expense.getDescription(),
                "date", expense.getExpenseDate().toString()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PutMapping("/expenses/{id}")
    public ResponseEntity<Map<String, Object>> updateExpense(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                            @RequestHeader(value = "X-Expense-Token", required = false) String expenseToken,
                                                            @PathVariable Long id,
                                                            @RequestBody Map<String, Object> payload) {
        User user = resolveUser(authorization, expenseToken);
        Expense expense = expenseService.updateExpense(user, id, payload);
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", Map.of(
                "id", expense.getId(),
                "amount", expense.getAmount(),
                "category", expense.getCategory(),
                "description", expense.getDescription(),
                "date", expense.getExpenseDate().toString()
        ));
        return ResponseEntity.ok(body);
    }

    @DeleteMapping("/expenses/{id}")
    public ResponseEntity<Map<String, Object>> deleteExpense(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                            @RequestHeader(value = "X-Expense-Token", required = false) String expenseToken,
                                                            @PathVariable Long id) {
        User user = resolveUser(authorization, expenseToken);
        expenseService.deleteExpense(user, id);
        return ResponseEntity.ok(Map.of("success", true, "message", "Expense deleted"));
    }

    @PostMapping("/analyze")
    public ResponseEntity<Map<String, Object>> analyze(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                      @RequestHeader(value = "X-Expense-Token", required = false) String expenseToken,
                                                      @RequestBody Map<String, Object> request) {
        User user = resolveUser(authorization, expenseToken);
        List<Expense> expenses = expenseService.listExpenses(user);
        String query = String.valueOf(request.getOrDefault("query", ""));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", Map.of(
                        "analysis", "You have " + expenses.size() + " tracked expenses. " + (query.isBlank() ? "No specific query provided." : "Query: " + query),
                        "expenses", expenses
                )
        ));
    }

    private User resolveUser(String authorization, String expenseToken) {
        String token = extractToken(authorization, expenseToken);
        return userRepository.findByApiTokenHash(hashToken(token))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or missing expense token."));
    }

    private String extractToken(String authorization, String expenseToken) {
        if (expenseToken != null && !expenseToken.isBlank()) {
            return expenseToken.trim();
        }
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring("Bearer ".length()).trim();
        }
        throw new IllegalArgumentException("Missing expense token.");
    }

    private String hashToken(String rawToken) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("Unable to initialize token hashing", e);
        }
    }
}

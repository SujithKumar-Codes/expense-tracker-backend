package com.expensetracker.backend.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ExpenseTextParserService {

    private static final Pattern AMOUNT_PATTERN = Pattern.compile("\\$(\\d+(?:\\.\\d{1,2})?)|\\b(\\d+(?:\\.\\d{1,2}))\\b");

    public Map<String, Object> parse(String rawText) {
        String normalized = rawText == null ? "" : rawText.trim();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rawText", normalized);

        BigDecimal amount = extractAmount(normalized);
        if (amount != null) {
            result.put("amount", amount.setScale(2).toPlainString());
        } else {
            result.put("amount", null);
        }

        result.put("category", extractCategory(normalized));
        return result;
    }

    private BigDecimal extractAmount(String text) {
        Matcher matcher = AMOUNT_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }

        String amountText = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
        return new BigDecimal(amountText);
    }

    private String extractCategory(String text) {
        String lower = text.toLowerCase();
        if (lower.contains("coffee")) return "coffee";
        if (lower.contains("food") || lower.contains("lunch") || lower.contains("dinner") || lower.contains("breakfast")) return "food";
        if (lower.contains("travel") || lower.contains("uber") || lower.contains("taxi") || lower.contains("train") || lower.contains("bus")) return "travel";
        if (lower.contains("movie") || lower.contains("entertainment")) return "entertainment";
        if (lower.contains("grocery") || lower.contains("groceries")) return "groceries";
        if (lower.contains("fuel") || lower.contains("petrol") || lower.contains("gas")) return "fuel";
        return "uncategorized";
    }
}

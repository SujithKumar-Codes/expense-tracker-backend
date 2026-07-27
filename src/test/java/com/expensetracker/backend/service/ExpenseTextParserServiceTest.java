package com.expensetracker.backend.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ExpenseTextParserServiceTest {

    private final ExpenseTextParserService service = new ExpenseTextParserService();

    @Test
    void parsesAmountAndCategoryFromPlainTextExpense() {
        Map<String, Object> result = service.parse("I spent $12 on coffee");

        assertThat(result.get("amount")).isEqualTo("12.00");
        assertThat(result.get("category")).isEqualTo("coffee");
        assertThat(result.get("rawText")).isEqualTo("I spent $12 on coffee");
    }
}

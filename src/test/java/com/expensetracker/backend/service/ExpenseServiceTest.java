package com.expensetracker.backend.service;

import com.expensetracker.backend.entity.User;
import com.expensetracker.backend.repository.ExpenseRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ExpenseServiceTest {

    @Test
    void shouldCreateExpenseFromNaturalLanguageMessage() {
        ExpenseRepository expenseRepository = mock(ExpenseRepository.class);
        ExpenseTextParserService expenseTextParserService = new ExpenseTextParserService();
        ExpenseService expenseService = new ExpenseService(expenseRepository, expenseTextParserService);

        User user = new User();
        user.setId(7L);
        user.setEmail("tester@example.com");
        user.setTenantId("tenant-test");

        Map<String, Object> result = expenseService.handleChatMessage(user, "Add $12.50 for coffee");

        assertTrue((Boolean) result.get("success"));
        ArgumentCaptor<com.expensetracker.backend.entity.Expense> captor = ArgumentCaptor.forClass(com.expensetracker.backend.entity.Expense.class);
        verify(expenseRepository).save(captor.capture());

        com.expensetracker.backend.entity.Expense saved = captor.getValue();
        assertEquals("coffee", saved.getCategory());
        assertEquals(new BigDecimal("12.50"), saved.getAmount());
        assertEquals("Add $12.50 for coffee", saved.getDescription());
    }
}

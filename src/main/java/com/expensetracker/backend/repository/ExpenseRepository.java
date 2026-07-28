package com.expensetracker.backend.repository;

import com.expensetracker.backend.entity.Expense;
import com.expensetracker.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    List<Expense> findByUserOrderByExpenseDateDescCreatedAtDesc(User user);

    Optional<Expense> findByIdAndUser(Long id, User user);
}

package edu.ifrs.model;

import java.time.LocalDate;

public record Loan(Long id, Long bookId, String borrower, LocalDate loanDate, LocalDate returnDate, boolean returned) {
}

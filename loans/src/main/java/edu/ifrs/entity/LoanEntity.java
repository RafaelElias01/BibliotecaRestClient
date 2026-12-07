package edu.ifrs.entity;

import java.time.LocalDate;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "loans")
public class LoanEntity extends PanacheEntity {

    @Column(nullable = false)
    public Long bookId;

    @Column(nullable = false)
    public String borrower;

    public LocalDate loanDate;

    public LocalDate returnDate;

    @Column(name = "is_returned", nullable = false)
    public boolean returned;
}

package edu.ifrs.entity;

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

    @Column(name = "is_returned", nullable = false)
    public boolean returned;
}

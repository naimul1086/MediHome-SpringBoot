package com.medihome.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "medicine_id")
    private Medicine medicine;

    @Column(nullable = false, precision = 3, scale = 2)
    private BigDecimal ratings;

    @Column(columnDefinition = "TEXT")
    private String quote;

    @Column(name = "review_date", nullable = false, updatable = false)
    private LocalDateTime reviewDate = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (reviewDate == null) reviewDate = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Medicine getMedicine() { return medicine; }
    public void setMedicine(Medicine medicine) { this.medicine = medicine; }
    public BigDecimal getRatings() { return ratings; }
    public void setRatings(BigDecimal ratings) { this.ratings = ratings; }
    public String getQuote() { return quote; }
    public void setQuote(String quote) { this.quote = quote; }
    public LocalDateTime getReviewDate() { return reviewDate; }
    public void setReviewDate(LocalDateTime reviewDate) { this.reviewDate = reviewDate; }
}

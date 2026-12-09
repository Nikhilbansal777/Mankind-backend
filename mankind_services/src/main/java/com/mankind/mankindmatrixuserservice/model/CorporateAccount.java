package com.mankind.mankindmatrixuserservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name = "corporate_accounts")
@Getter
@Setter
public class CorporateAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String corporateName;

    @Convert(converter = JoiningDateConverter.class)
    @Column(name = "date_of_joined")
    private LocalDate dateOfJoining;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "number_of_orders_placed", nullable = false)
    private int numberOfOrdersPlaced = 0;

    @Column(name = "purchases", precision = 15, scale = 2)
    private BigDecimal purchases = BigDecimal.ZERO;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Converter
    public static class JoiningDateConverter
            implements AttributeConverter<LocalDate, LocalDateTime> {

        @Override
        public LocalDateTime convertToDatabaseColumn(LocalDate date) {
            return date == null ? null : date.atStartOfDay();
        }

        @Override
        public LocalDate convertToEntityAttribute(LocalDateTime timestamp) {
            return timestamp == null ? null : timestamp.toLocalDate();
        }
    }
}

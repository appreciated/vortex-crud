package com.github.appreciated.vortex_forge.test.jpa.ui.history;

import com.github.appreciated.vortex_forge.jpa.service.annoations.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "history_items")
public class JpaHistoryItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @NumericIdField
    private Integer id;
    @TextField
    private String title;
    @SelectField("status")
    private String status;
    @DateField
    private LocalDate due;
    @ManyToOne
    @JoinColumn(name = "parent_id")
    @ReferenceField(value = "title", orderField = "title", searchFields = "status", minSearchLength = 3)
    private JpaHistoryItem parent;
    @PasswordField
    private String secret;
    private String internal;
    private LocalDateTime deletedAt;
}

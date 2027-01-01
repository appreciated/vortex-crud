package com.github.appreciated.vortex_forge.test.jpa.ui.history;

import com.github.appreciated.vortex_forge.jpa.service.annoations.TextField;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "history_log")
public class JpaHistoryLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private String tableName;
    private String recordId;
    private String type;
    @Column(columnDefinition = "TEXT")
    private String changes;
    private LocalDateTime changedAt;
    @TextField
    private String changedBy;
    private String apiKey;
}

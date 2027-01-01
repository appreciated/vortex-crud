package com.github.appreciated.vortex_forge.test.jpa.ui.calendar;

import com.github.appreciated.vortex_forge.jpa.service.annoations.DateField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.NumericIdField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.ReferenceField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.TextField;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "calendar_days")
public class JpaDayEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @NumericIdField
    private Long id;

    @TextField
    private String title;

    @ManyToOne
    @JoinColumn(name = "event_id")
    @ReferenceField("title")
    private JpaEventEntity event;

    @DateField
    private LocalDate firstDay;

    @DateField
    private LocalDate lastDay;
}

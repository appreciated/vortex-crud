package com.github.appreciated.vortex_forge.test.jpa.ui.kanban;


import com.github.appreciated.vortex_forge.jpa.service.annoations.IntegerNumberField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.NumericIdField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.SelectField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.TextField;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@Getter
@Setter
@Entity
@EqualsAndHashCode
@Table(name = "kanban_tasks")
public class JpaKanbanTestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @NumericIdField
    private Integer id;

    @TextField
    private String title;

    @TextField
    private String description;

    @SelectField("enum-options")
    private String status;

    @Column(name = "row_index")
    @IntegerNumberField
    private Integer rowIndex;
}

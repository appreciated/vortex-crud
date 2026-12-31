package com.github.appreciated.vortex_forge.test.jpa.unit;

import com.github.appreciated.vortex_forge.jpa.service.annoations.IntegerNumberField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.TextField;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "test_table")
public class TestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @TextField
    @Column(name = "name", nullable = false)
    private String name;

    @IntegerNumberField
    @Column(name = "age", nullable = false)
    private Integer age;

    private boolean active;

    @ManyToOne
    @JoinColumn(name = "parent_id")
    private TestEntity parent;
}

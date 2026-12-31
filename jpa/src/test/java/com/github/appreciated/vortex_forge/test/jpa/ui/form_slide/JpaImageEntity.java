package com.github.appreciated.vortex_forge.test.jpa.ui.form_slide;

import com.github.appreciated.vortex_forge.core.file_provider.LocalImageResourceProvider;
import com.github.appreciated.vortex_forge.jpa.service.annoations.ImageField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.NumericIdField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.TextField;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "images")
public class JpaImageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @NumericIdField
    private Integer id;

    @TextField
    @NotBlank(message = "This field is required")
    @Column(nullable = false)
    private String title;

    @ImageField(LocalImageResourceProvider.class)
    @Column
    private String url;
}

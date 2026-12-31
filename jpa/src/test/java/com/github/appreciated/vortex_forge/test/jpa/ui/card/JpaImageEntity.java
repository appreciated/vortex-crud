package com.github.appreciated.vortex_forge.test.jpa.ui.card;

import com.github.appreciated.vortex_forge.core.file_provider.LocalImageResourceProvider;
import com.github.appreciated.vortex_forge.jpa.service.annoations.ImageField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.NumericIdField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.TextField;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "card_images")
public class JpaImageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @NumericIdField
    private Integer id;

    @TextField
    private String title;

    @ImageField(LocalImageResourceProvider.class)
    private String url;
}

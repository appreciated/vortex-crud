package com.github.appreciated.vortex_forge.test.jpa.ui.global_route_action;

import com.github.appreciated.vortex_forge.core.file_provider.LocalPdfResourceProvider;
import com.github.appreciated.vortex_forge.jpa.service.annoations.MultiSelectValueField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.PdfField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.DateField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.IntegerNumberField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.SelectField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.TextAreaField;
import com.github.appreciated.vortex_forge.jpa.service.annoations.TextField;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.Set;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "global_route_action_test")
public class JpaGlobalRouteActionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @TextField
    @Column(name = "name")
    private String name;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "global_route_action_test_tags", joinColumns = @JoinColumn(name = "entity_id"))
    @Column(name = "tag_value")
    @MultiSelectValueField("tags")
    private Set<String> tags;

    @PdfField(LocalPdfResourceProvider.class)
    @Column(name = "pdf_doc")
    private String pdfDoc;

    @Column(name = "notes", columnDefinition = "TEXT")
    @TextAreaField
    private String notes;

    @SelectField("status")
    private String status;

    @DateField
    @Column(name = "due_date")
    private LocalDate dueDate;

    @IntegerNumberField
    private Integer amount;
}

package com.github.appreciated.vortex_crud.demo.projectmanagement;

import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.security.core.view.LoginView;
import com.vaadin.flow.component.AttachEvent;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Signs every visitor in with the seeded demo account. Don't copy this into a real application. */
public class DemoLoginView<ModelClass, FieldType, RepositoryType> extends LoginView<ModelClass, FieldType, RepositoryType> {

    public DemoLoginView(VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService,
                         ReflectionService<FieldType> reflectionService, PasswordEncoder passwordEncoder) {
        super(configService, reflectionService, passwordEncoder);
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        signIn("max@mustermann.de", "password");
    }
}

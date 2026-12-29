package com.github.appreciated.vortex_crud.performance;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.security.core.service.ApiKey;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;

/**
 * Signs in the user who can open the most pages. Only loaded for examples with users.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
class SignIn {

    /** The examples use it for all users, and some of them fill it in automatically. */
    static final String PASSWORD = "password";

    static String signIn(ApplicationContext context, Application application) {
        IdentityAndAccessManagement iam = application.identityAndAccessManagement();
        VortexCrudDataStore users = iam.dataStoreInstance();
        ReflectionService reflection = context.getBean(ReflectionService.class);
        VortexCrudRbacPermissionChecker checker = context.getBean(VortexCrudRbacPermissionChecker.class);

        Object best = null;
        long mostPages = -1;
        for (Object user : users.getRecordsFromTable(0, 20)) {
            authenticate(reflection.getString(user, iam.username().field()));
            long pages = application.routes().values().stream()
                    .filter(route -> checker.hasUserReadAccessToRoute((com.github.appreciated.vortex_crud.core.config.model.AccessControlled) route)).count();
            if (pages > mostPages) {
                mostPages = pages;
                best = user;
            }
        }
        reflection.setValue(best, iam.password().field(), new BCryptPasswordEncoder().encode(PASSWORD));
        String username = reflection.getString(best, iam.username().field());
        authenticate(username);
        users.updateRecordById(best);
        return username;
    }

    /** Null if the example has no API. */
    static String apiKey(ApplicationContext context, Application application, String username) {
        IdentityAndAccessManagement iam = application.identityAndAccessManagement();
        if (iam == null || iam.apiKeys() == null) {
            return null;
        }
        ReflectionService reflection = context.getBean(ReflectionService.class);
        Object user = iam.dataStoreInstance().getRecordsFromTableWhereColumnEquals(iam.username().field(), username, 0, 1).getFirst();
        return ApiKey.create(iam.apiKeys(), reflection, reflection.getId(user), "Performance test");
    }

    private static void authenticate(String username) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
    }
}

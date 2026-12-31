package com.github.appreciated.vortex_forge.security.userstore.local.test;

import com.github.appreciated.vortex_forge.security.core.config.VortexRoleProvider;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TestRole implements VortexRoleProvider {
    private Integer id;
    private String name;

    @Override
    public String getRole() {
        return name;
    }
}

package com.github.appreciated.vortex_forge.test.jooq.unit;

import com.github.appreciated.vortex_forge.jooq.service.LowerCaseEnumConverter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LowerCaseEnumConverterTest {

    private enum Status { OPEN, IN_PROGRESS }

    @Test
    void storesConstantsInLowerCase() {
        var converter = new LowerCaseEnumConverter<>(Status.class);

        assertEquals("in_progress", converter.to(Status.IN_PROGRESS));
        assertEquals(Status.IN_PROGRESS, converter.from("in_progress"));
        assertNull(converter.from("unknown"));
        assertNull(converter.from(null));
        assertNull(converter.to(null));
    }
}

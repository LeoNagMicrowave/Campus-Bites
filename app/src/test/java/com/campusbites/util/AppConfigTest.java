package com.campusbites.util;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AppConfigTest {
    @Test void readsConfiguredDomainsFromProperties() throws Exception {
        try (var input = new ByteArrayInputStream(
                "school.domains= campus.test, students.campus.test  \n".getBytes(StandardCharsets.UTF_8))) {
            assertEquals("campus.test, students.campus.test", AppConfig.readSchoolDomains(input));
        }
    }

    @Test void missingConfigurationDoesNotInventASchoolDomain() throws Exception {
        assertEquals("", AppConfig.readSchoolDomains(null));
        assertEquals("", AppConfig.readSchoolDomains(new ByteArrayInputStream(new byte[0])));
    }

    @Test void packagedConfigurationCanBeLoaded() {
        assertNotNull(AppConfig.class.getResource("/campusbites.properties"));
        assertNotNull(AppConfig.schoolDomains());
    }
}

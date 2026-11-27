package com.campusbites.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Configuration packaged with the application, independent of Windows settings. */
public final class AppConfig {
    private AppConfig() {}

    public static String schoolDomains() {
        try (InputStream input = AppConfig.class.getResourceAsStream("/campusbites.properties")) {
            return readSchoolDomains(input);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read campusbites.properties.", ex);
        }
    }

    static String readSchoolDomains(InputStream input) throws IOException {
        if (input == null) return "";
        Properties properties = new Properties();
        properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        return properties.getProperty("school.domains", "").trim();
    }
}

package com.shervin_hms_project.hms.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PersonNamesTest {

    @Test
    void buildsDisplayNameFromTheParts() {
        assertEquals("Ricardo M. Santos", PersonNames.fullName("Ricardo", "Manuel", null, "Santos", null));
        assertEquals("Ricardo M. Santos Jr.", PersonNames.fullName("Ricardo", null, "M", "Santos", "Jr."));
        assertEquals("Ricardo M. Santos", PersonNames.fullName("Ricardo", null, "M.", "Santos", " "));
        assertEquals("Teresita Uy", PersonNames.fullName("Teresita", null, null, "Uy", null));
    }
}

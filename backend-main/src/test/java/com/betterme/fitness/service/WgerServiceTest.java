package com.betterme.fitness.service;

import com.betterme.fitness.dto.FitnessViews.Catalog;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** No Spring and no internet: port 1 refuses connections immediately. */
class WgerServiceTest {
    @Test
    void unreachableLibraryIsReportedNotInvented() {
        WgerService service = new WgerService("http://127.0.0.1:1");
        Catalog c = service.catalog(null, null, null, 0);
        assertFalse(c.available());
        assertTrue(c.items().isEmpty());
        assertNotNull(c.message());
        assertNull(service.starter("full-body", 3));
        assertTrue(service.knowsStarter("full-body"));
        assertFalse(service.knowsStarter("nope"));
        assertEquals(4, service.starters().size());
    }
}

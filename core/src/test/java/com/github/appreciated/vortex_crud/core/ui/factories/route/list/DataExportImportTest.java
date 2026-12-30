package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DataExportImportTest {

    @Test
    void csvEscapesCommasQuotesAndNewlines() {
        assertEquals("plain", DataExportSupport.csvEscape("plain"));
        assertEquals("\"a,b\"", DataExportSupport.csvEscape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", DataExportSupport.csvEscape("say \"hi\""));
        assertEquals("\"line1\nline2\"", DataExportSupport.csvEscape("line1\nline2"));
    }

    @Test
    void parsesRfc4180CsvWithQuotedFields() {
        String csv = "name,notes,budget\n"
                + "\"Alpha, Inc.\",\"Quoted \"\"note\"\"\",250000\n"
                + "Beta,Simple,100\n";
        List<Map<String, String>> rows = DataImportDialog.parseCsv(csv);
        assertEquals(2, rows.size());
        assertEquals("Alpha, Inc.", rows.get(0).get("name"));
        assertEquals("Quoted \"note\"", rows.get(0).get("notes"));
        assertEquals("250000", rows.get(0).get("budget"));
        assertEquals("Beta", rows.get(1).get("name"));
    }

    @Test
    void parsesJsonArray() {
        String json = "[{\"name\":\"Alpha\",\"budget\":250000},{\"name\":\"Beta\",\"budget\":null}]";
        List<Map<String, String>> rows = DataImportDialog.parseJson(json);
        assertEquals(2, rows.size());
        assertEquals("Alpha", rows.get(0).get("name"));
        assertEquals("250000", rows.get(0).get("budget"));
        assertEquals("", rows.get(1).get("budget"));
    }
}

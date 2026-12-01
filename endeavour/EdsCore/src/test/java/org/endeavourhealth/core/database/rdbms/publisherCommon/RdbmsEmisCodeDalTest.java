package org.endeavourhealth.core.database.rdbms.publisherCommon;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * VHP (2026-12-01): the most-recent-date lookups behind ClinicalCodeTransformer / DrugCodeTransformer must give null,
 * not a NullPointerException, on an empty table (as after a reset or on a new install).
 */
public class RdbmsEmisCodeDalTest {

    private Connection connection;

    @Before
    public void setUp() throws Exception {
        connection = DriverManager.getConnection("jdbc:h2:mem:emiscode;MODE=MySQL;DB_CLOSE_DELAY=-1");
        try (Statement s = connection.createStatement()) {
            s.execute("CREATE TABLE emis_clinical_code (code_id BIGINT PRIMARY KEY, dt_last_updated DATETIME)");
            s.execute("CREATE TABLE emis_drug_code (code_id BIGINT PRIMARY KEY, dt_last_updated DATETIME)");
        }
    }

    @After
    public void tearDown() throws Exception {
        try (Statement s = connection.createStatement()) {
            s.execute("DROP ALL OBJECTS");
        }
        connection.close();
    }

    @Test
    public void emptyTablesGiveNoDate() throws Exception {
        assertNull(RdbmsEmisCodeDal.readMostRecentDate(connection, "emis_clinical_code"));
        assertNull(RdbmsEmisCodeDal.readMostRecentDate(connection, "emis_drug_code"));
    }

    @Test
    public void rowsWithoutADateGiveNoDate() throws Exception {
        try (Statement s = connection.createStatement()) {
            s.execute("INSERT INTO emis_clinical_code (code_id, dt_last_updated) VALUES (1, NULL)");
        }
        assertNull(RdbmsEmisCodeDal.readMostRecentDate(connection, "emis_clinical_code"));
    }

    @Test
    public void theLatestDateIsReturned() throws Exception {
        try (Statement s = connection.createStatement()) {
            s.execute("INSERT INTO emis_drug_code (code_id, dt_last_updated) VALUES"
                    + " (1, '2026-11-01 10:00:00'), (2, '2026-11-20 09:30:00'), (3, NULL)");
        }
        Date latest = RdbmsEmisCodeDal.readMostRecentDate(connection, "emis_drug_code");
        assertEquals(Timestamp.valueOf("2026-11-20 09:30:00").getTime(), latest.getTime());
    }
}

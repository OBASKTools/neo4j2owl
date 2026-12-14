package ebi.spot.neo4j2owl.importer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuoteNameTest {

    @Test
    void quotesAndEscapesBackticks() {
        assertEquals("`has_part`", N2OCSVWriter.quoteName("has_part"));
        assertEquals("`GOTAX:0010073`", N2OCSVWriter.quoteName("GOTAX:0010073"));
        assertEquals("`a``b`", N2OCSVWriter.quoteName("a`b"));
    }
}

package ebi.spot.neo4j2owl;

import ebi.spot.neo4j2owl.importer.N2OCSVWriter;
import ebi.spot.neo4j2owl.importer.N2OImportResult;
import ebi.spot.neo4j2owl.importer.N2OImportService;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the relationship LOAD CSV Cypher for both values of create_relationship_per_row.
 * The ontology has two has_part axioms between the same pair of classes, one of them carrying
 * a cell_ratio axiom annotation, so the relationship CSV has two rows for one edge.
 */
class RelationshipImportModeTest {

    private static final String ONTOLOGY =
            "Prefix(:=<http://example.org/>)\n" +
            "Prefix(obo:=<http://purl.obolibrary.org/obo/>)\n" +
            "Prefix(rdfs:=<http://www.w3.org/2000/01/rdf-schema#>)\n" +
            "Ontology(<http://example.org/test.owl>\n" +
            "Declaration(Class(obo:CL_0000001))\n" +
            "Declaration(Class(obo:CL_0000002))\n" +
            "Declaration(ObjectProperty(obo:BFO_0000051))\n" +
            "Declaration(AnnotationProperty(obo:STATO_0000001))\n" +
            "AnnotationAssertion(rdfs:label obo:CL_0000001 \"cell a\")\n" +
            "AnnotationAssertion(rdfs:label obo:CL_0000002 \"cell b\")\n" +
            "AnnotationAssertion(rdfs:label obo:BFO_0000051 \"has part\")\n" +
            "AnnotationAssertion(rdfs:label obo:STATO_0000001 \"cell ratio\")\n" +
            "SubClassOf(obo:CL_0000001 ObjectSomeValuesFrom(obo:BFO_0000051 obo:CL_0000002))\n" +
            "SubClassOf(Annotation(obo:STATO_0000001 \"0.5\") obo:CL_0000001 ObjectSomeValuesFrom(obo:BFO_0000051 obo:CL_0000002))\n" +
            ")\n";

    @TempDir
    Path dir;

    // N2OConfig is a global singleton: start from defaults (other tests leave their config
    // behind) and leave defaults for the tests that run after this one.
    @BeforeEach
    @AfterEach
    void resetConfig() {
        N2OConfig.resetConfig();
    }

    @Test
    void defaultMergesAndAccumulatesProperties() throws Exception {
        String cypher = hasPartCypher("allow_entities_without_labels: true\n");

        assertTrue(cypher.contains("MERGE (s)-[r:`has_part`]->(e)"), cypher);
        assertFalse(cypher.contains("CREATE"), cypher);
        // Non-built-in properties are accumulated, so rows for the same edge do not overwrite each other.
        assertTrue(cypher.contains("SET r.cell_ratio = apoc.coll.toSet(coalesce(r.cell_ratio,[]) + [value IN split(cl.cell_ratio,\"~|~|~\")"), cypher);
        // Built-in properties are overwritten.
        assertTrue(cypher.contains("SET r.iri = cl.iri"), cypher);
        assertFalse(cypher.contains("apoc.coll.toSet(coalesce(r.iri"), cypher);
    }

    @Test
    void createPerRowCreatesOneEdgePerRow() throws Exception {
        String cypher = hasPartCypher("allow_entities_without_labels: true\ncreate_relationship_per_row: true\n");

        assertTrue(cypher.contains("CREATE (s)-[r:`has_part`]->(e)"), cypher);
        assertFalse(cypher.contains("MERGE"), cypher);
        assertFalse(cypher.contains("apoc.coll.toSet"), cypher);
        assertTrue(cypher.contains("SET r.cell_ratio = [value IN split(cl.cell_ratio,\"~|~|~\")"), cypher);
    }

    @Test
    void nonBooleanValueKeepsDefault() throws Exception {
        String cypher = hasPartCypher("allow_entities_without_labels: true\ncreate_relationship_per_row: \"yes\"\n");

        assertTrue(cypher.contains("MERGE (s)-[r:`has_part`]->(e)"), cypher);
        assertTrue(cypher.contains("apoc.coll.toSet"), cypher);
    }

    private String hasPartCypher(String config) throws Exception {
        write("test.owl", ONTOLOGY);
        write("test-config.yaml", config);
        File importDir = dir.toFile();

        N2OImportService service = new N2OImportService();
        service.prepareConfig("file://test-config.yaml", importDir);
        N2OCSVWriter writer = service.prepareCSVFilesForImport("file://test.owl", importDir, new N2OImportResult());

        String rows = new String(Files.readAllBytes(dir.resolve("relationship_has_part.csv")), StandardCharsets.UTF_8);
        assertEquals(3, rows.trim().split("\n").length, "expected a header and two rows for the same edge:\n" + rows);

        // The same transaction files the dumps pipeline hands to updateprod.
        File transactions = dir.resolve("transactions").toFile();
        writer.exportN2OImportConfig(transactions);
        String json = new String(Files.readAllBytes(transactions.toPath().resolve("relationship_has_part.csv.neo4j")), StandardCharsets.UTF_8);
        return new JSONObject(json).getJSONArray("statements").getJSONObject(0).getString("statement");
    }

    private void write(String name, String content) throws IOException {
        Files.write(dir.resolve(name), content.getBytes(StandardCharsets.UTF_8));
    }
}

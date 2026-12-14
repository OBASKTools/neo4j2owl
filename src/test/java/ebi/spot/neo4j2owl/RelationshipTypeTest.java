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
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Issue #8: an IRI-valued annotation (uberon's never_in_taxon) carried an oboInOwl:id axiom
 * annotation "GOTAX:0010073". With loose safe labels that annotation's key is "id", which was
 * also the key holding the relationship type, so the edge was typed GOTAX:0010073 and the
 * unquoted type broke the Cypher.
 */
class RelationshipTypeTest {

    private static final String ONTOLOGY =
            "Prefix(:=<http://example.org/>)\n" +
            "Prefix(obo:=<http://purl.obolibrary.org/obo/>)\n" +
            "Prefix(oboInOwl:=<http://www.geneontology.org/formats/oboInOwl#>)\n" +
            "Prefix(rdfs:=<http://www.w3.org/2000/01/rdf-schema#>)\n" +
            "Ontology(<http://example.org/test.owl>\n" +
            "Declaration(Class(obo:UBERON_0001255))\n" +
            "Declaration(Class(obo:NCBITaxon_8782))\n" +
            "Declaration(AnnotationProperty(obo:RO_0002161))\n" +
            "Declaration(AnnotationProperty(oboInOwl:id))\n" +
            "AnnotationAssertion(rdfs:label obo:UBERON_0001255 \"urinary bladder\")\n" +
            "AnnotationAssertion(rdfs:label obo:NCBITaxon_8782 \"Aves\")\n" +
            "AnnotationAssertion(rdfs:label obo:RO_0002161 \"never in taxon\")\n" +
            "AnnotationAssertion(rdfs:label oboInOwl:id \"id\")\n" +
            "AnnotationAssertion(Annotation(oboInOwl:id \"GOTAX:0010073\") obo:RO_0002161 obo:UBERON_0001255 obo:NCBITaxon_8782)\n" +
            ")\n";

    @TempDir
    Path dir;

    @BeforeEach
    @AfterEach
    void resetConfig() {
        N2OConfig.resetConfig();
    }

    @Test
    void idAxiomAnnotationDoesNotReplaceRelationshipType() throws Exception {
        write("test.owl", ONTOLOGY);
        write("test-config.yaml", "allow_entities_without_labels: true\nsafe_label: loose\n");
        File importDir = dir.toFile();

        N2OImportService service = new N2OImportService();
        service.prepareConfig("file://test-config.yaml", importDir);
        N2OCSVWriter writer = service.prepareCSVFilesForImport("file://test.owl", importDir, new N2OImportResult());

        String[] files = importDir.list();
        assertNotNull(files);
        for (String f : files) {
            assertFalse(f.contains("GOTAX"), "relationship typed by the oboInOwl:id value: " + Arrays.toString(files));
        }
        Path csv = dir.resolve("relationship_never_in_taxon.csv");
        assertTrue(Files.exists(csv), "expected relationship_never_in_taxon.csv in " + Arrays.toString(files));

        // The oboInOwl:id annotation is kept as an ordinary relationship property.
        List<String> rows = Files.readAllLines(csv, StandardCharsets.UTF_8);
        assertEquals(2, rows.size(), String.join("\n", rows));
        List<String> header = Arrays.asList(rows.get(0).split(","));
        assertTrue(header.contains("id"), rows.get(0));
        assertTrue(rows.get(1).contains("GOTAX:0010073"), rows.get(1));

        File transactions = dir.resolve("transactions").toFile();
        writer.exportN2OImportConfig(transactions);
        String json = new String(Files.readAllBytes(transactions.toPath().resolve("relationship_never_in_taxon.csv.neo4j")), StandardCharsets.UTF_8);
        String cypher = new JSONObject(json).getJSONArray("statements").getJSONObject(0).getString("statement");
        assertTrue(cypher.contains("MERGE (s)-[r:`never_in_taxon`]->(e)"), cypher);
        assertTrue(cypher.contains("r.id"), cypher);
    }

    @Test
    void nodeLabelsAreQuoted() throws Exception {
        write("test.owl", ONTOLOGY);
        write("test-config.yaml", "allow_entities_without_labels: true\nsafe_label: loose\n");
        File importDir = dir.toFile();

        N2OImportService service = new N2OImportService();
        service.prepareConfig("file://test-config.yaml", importDir);
        N2OCSVWriter writer = service.prepareCSVFilesForImport("file://test.owl", importDir, new N2OImportResult());
        File transactions = dir.resolve("transactions").toFile();
        writer.exportN2OImportConfig(transactions);
        String json = new String(Files.readAllBytes(transactions.toPath().resolve("nodes_Class.csv.neo4j")), StandardCharsets.UTF_8);
        String cypher = new JSONObject(json).getJSONArray("statements").getJSONObject(0).getString("statement");
        assertTrue(cypher.endsWith("SET n :`Class`"), cypher);
    }

    private void write(String name, String content) throws IOException {
        Files.write(dir.resolve(name), content.getBytes(StandardCharsets.UTF_8));
    }
}

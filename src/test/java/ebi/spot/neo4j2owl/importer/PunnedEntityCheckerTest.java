package ebi.spot.neo4j2owl.importer;

import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A punned IRI (declared as both a class and an individual, like NCBITaxon_9606 in CL_KG)
 * must still resolve as a class in the neo_node_labelling expressions, whichever of the two
 * entities the signature lists last. With the old single name -> entity map, the individual
 * could replace the class and "NCBITaxon:9606" failed to parse.
 */
class PunnedEntityCheckerTest {

    private final OWLDataFactory df = OWLManager.getOWLDataFactory();
    private final IRI iri = IRI.create("http://purl.obolibrary.org/obo/NCBITaxon_9606");
    private final OWLClass cls = df.getOWLClass(iri);
    private final OWLNamedIndividual ind = df.getOWLNamedIndividual(iri);
    private final OWLObjectProperty prop = df.getOWLObjectProperty(IRI.create("http://purl.obolibrary.org/obo/RO_0002162"));

    private N2OEntityChecker checker(List<OWLEntity> signature) {
        return new N2OEntityChecker(signature, e -> e.getIRI().toString()
                .replace("http://purl.obolibrary.org/obo/", "").replace("_", ":"));
    }

    @Test
    void classWinsWhenIndividualComesLast() {
        N2OEntityChecker c = checker(Arrays.asList(cls, ind, prop));
        assertEquals(cls, c.getOWLClass("NCBITaxon:9606"));
        assertEquals(cls, c.getOWLClass(iri.toString()));
        assertEquals(prop, c.getOWLObjectProperty("RO:0002162"));
    }

    @Test
    void classWinsWhenIndividualComesFirst() {
        N2OEntityChecker c = checker(Arrays.asList(ind, cls, prop));
        assertEquals(cls, c.getOWLClass("NCBITaxon:9606"));
    }

    @Test
    void individualOnlyIsNotAClass() {
        N2OEntityChecker c = checker(Arrays.asList(ind));
        assertNull(c.getOWLClass("NCBITaxon:9606"));
    }
}

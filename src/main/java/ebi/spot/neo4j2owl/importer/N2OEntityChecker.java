package ebi.spot.neo4j2owl.importer;

import org.semanticweb.owlapi.expression.OWLEntityChecker;
import org.semanticweb.owlapi.model.*;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Resolves names (IRIs and CURIEs) in the neo_node_labelling class expressions.
 *
 * Classes and object properties are kept in separate maps. A punned IRI (for example
 * NCBITaxon_9606 declared as both a class and an individual) has one entity per type in
 * the signature; with a single name -> entity map the one seen last replaced the other,
 * depending on hash order, and a class name could then fail to parse.
 */
public class N2OEntityChecker implements OWLEntityChecker {

    private final Map<String, OWLClass> classes = new HashMap<>();
    private final Map<String, OWLObjectProperty> objectProperties = new HashMap<>();

    N2OEntityChecker(Iterable<OWLEntity> signature, Function<OWLEntity, String> curie) {
        for (OWLEntity e : signature) {
            if (e.isOWLClass()) {
                add(classes, e.asOWLClass(), curie);
            } else if (e.isOWLObjectProperty()) {
                add(objectProperties, e.asOWLObjectProperty(), curie);
            }
        }
    }

    private static <T extends OWLEntity> void add(Map<String, T> map, T e, Function<OWLEntity, String> curie) {
        map.put(e.getIRI().toString(), e);
        String c = curie.apply(e);
        if (c != null) {
            map.put(c, e);
        }
    }

    @Override
    public OWLObjectProperty getOWLObjectProperty(String name) {
        return objectProperties.get(name);
    }

    @Override
    public OWLNamedIndividual getOWLIndividual(String name) {
        return null;
    }

    @Override
    public OWLDatatype getOWLDatatype(String name) {
        return null;
    }

    @Override
    public OWLDataProperty getOWLDataProperty(String name) {
        return null;
    }

    @Override
    public OWLClass getOWLClass(String name) {
        return classes.get(name);
    }

    @Override
    public OWLAnnotationProperty getOWLAnnotationProperty(String name) {
        return null;
    }
}

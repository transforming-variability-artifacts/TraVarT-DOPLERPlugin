package edu.kit.travart.dopler.transformation;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.TestUtils;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The cardinality of an enumeration decision and of a UVL group have the same meaning. */
class CardinalityTest {

    private static final String HEADER = "ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if\n";

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    @ParameterizedTest
    @CsvSource({
        "1:1, alternative",
        "1:3, or",
        "1:4, or",
        "0:1, [0..1]",
        "0:2, [0..2]",
        "0:3, [0..3]",
        "0:4, [0..3]",
        "1:2, [1..2]",
        "2:2, [2..2]",
        "2:3, [2..3]",
        "3:3, [3..3]"
    })
    void enumerationToGroup(String cardinality, String group) throws Exception {
        String decision = "Extras;Which Extras?;Enumeration;A | B | C;" + cardinality + ";;true";
        Assertions.assertEquals(
                "features STANDARD_MODEL_NAME " + group + " A B C", toText(toUvl(HEADER + decision, STRATEGY.ONE_WAY)));
        Assertions.assertEquals(
                "features Extras " + group + " A B C", toText(toUvl(HEADER + decision, STRATEGY.ROUNDTRIP)));
    }

    @ParameterizedTest
    @CsvSource({
        "alternative, 1:1",
        "or, 1:3",
        "[0..1], 0:1",
        "[0..2], 0:2",
        "[1..2], 1:2",
        "[2], 2:2",
        "[1..5], 1:3",
        "[2..5], 2:3"
    })
    void groupToEnumeration(String group, String cardinality) throws Exception {
        for (STRATEGY strategy : STRATEGY.values()) {
            String csv = toCsv("features\n\tCar\n\t\t" + group + "\n\t\t\tA\n\t\t\tB\n\t\t\tC\n", strategy);
            Assertions.assertTrue(csv.contains(";Enumeration;A | B | C;" + cardinality + ";"), csv);
        }
    }

    /** Decisions below a feature of the group are visible if its value is selected. */
    @Test
    void featuresBelowTheGroup() throws Exception {
        String model = """
                features
                    Car
                        [0..2]
                            A
                                optional
                                    D
                            B
                                [0..1]
                                    E
                                    F
                            String C
                constraints
                    D => B
                """;
        String csv = toCsv(model, STRATEGY.ONE_WAY);
        Assertions.assertTrue(csv.contains("D;D?;Boolean;false | true;;"), csv);
        Assertions.assertTrue(csv.contains(";Car.A"), csv);
        Assertions.assertTrue(csv.contains(";Enumeration;E | F;0:1;;Car.B"), csv);
        Assertions.assertTrue(csv.contains(";String;;;;Car.C"), csv);

        String back = toText(toUvl(csv, STRATEGY.ONE_WAY));
        Assertions.assertEquals(
                "features STANDARD_MODEL_NAME [0..2] A optional D B [0..1] E F String C " + "constraints D => B", back);
    }

    @Test
    void roundtripThereAndBack() throws Exception {
        String model = "features\n\tCar\n\t\t[0..2]\n\t\t\tA\n\t\t\tB\n\t\t\tC\n";
        FeatureModel back = toUvl(toCsv(model, STRATEGY.ROUNDTRIP), STRATEGY.ROUNDTRIP);
        Assertions.assertTrue(toText(back).contains("[0..2] A B C"), toText(back));
    }

    private String toCsv(String uvl, STRATEGY strategy) throws Exception {
        FeatureModel model = new UVLModelFactory().parse(uvl);
        return plugin.getSerializer().serialize(plugin.getTransformer().transform(model, "Car", strategy, false));
    }

    private FeatureModel toUvl(String csv, STRATEGY strategy) throws Exception {
        Dopler decisionModel = plugin.getDeserializer().deserialize(csv, new CsvFormat());
        return plugin.getTransformer().transform(decisionModel, "Car", strategy, false);
    }

    private static String toText(FeatureModel model) {
        return TestUtils.toLineWithoutMetadata(model);
    }
}

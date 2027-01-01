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
import org.junit.jupiter.params.provider.EnumSource;

/** The root of a feature model is always selected. So only a mandatory feature can replace the standard root. */
class StandardRootTest {

    private static final String HEADER = "ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if\n";
    private static final String STANDARD_ROOT = "features STANDARD_MODEL_NAME";

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void singleOptionalFeatureStaysOptional(STRATEGY strategy) throws Exception {
        Assertions.assertEquals(
                STANDARD_ROOT + " optional Radio", toUvl("Radio;Radio?;Boolean;true | false;;;true", strategy));
    }

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void emptyModel(STRATEGY strategy) throws Exception {
        Assertions.assertEquals(STANDARD_ROOT, toUvl("", strategy));
    }

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void singleMandatoryFeatureBecomesTheRoot(STRATEGY strategy) throws Exception {
        Assertions.assertEquals("features Real Speed", toUvl("Speed;How much Speed?;Double;;;;true", strategy));
    }

    @ParameterizedTest
    @CsvSource({
        "ONE_WAY, features STANDARD_MODEL_NAME alternative Electric Gas",
        "ROUNDTRIP, features Engine alternative Electric Gas"
    })
    void singleEnumeration(STRATEGY strategy, String expected) throws Exception {
        Assertions.assertEquals(expected, toUvl("Engine;Which Engine?;Enumeration;Gas | Electric;1:1;;true", strategy));
    }

    /** One way creates no decision for the root and for mandatory features. */
    @Test
    void oneWayThereAndBack() throws Exception {
        Assertions.assertEquals(
                STANDARD_ROOT + " optional Radio", thereAndBack("mandatory\n\t\t\tEngine\n\t\toptional\n\t\t\tRadio"));
        Assertions.assertEquals(STANDARD_ROOT, thereAndBack("mandatory\n\t\t\tEngine"));
    }

    private String thereAndBack(String groups) throws Exception {
        FeatureModel model = new UVLModelFactory().parse("features\n\tCar\n\t\t" + groups + "\n");
        Dopler decisionModel = plugin.getTransformer().transform(model, "Car", STRATEGY.ONE_WAY, false);
        return toText(plugin.getTransformer().transform(decisionModel, "Car", STRATEGY.ONE_WAY, false));
    }

    private String toUvl(String decisions, STRATEGY strategy) throws Exception {
        Dopler decisionModel = plugin.getDeserializer().deserialize(HEADER + decisions, new CsvFormat());
        return toText(plugin.getTransformer().transform(decisionModel, "Car", strategy, false));
    }

    private static String toText(FeatureModel model) {
        return TestUtils.toLineWithoutMetadata(model);
    }
}

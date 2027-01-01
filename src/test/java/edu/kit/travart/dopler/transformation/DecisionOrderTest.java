package edu.kit.travart.dopler.transformation;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import de.vill.main.UVLModelFactory;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The decisions are written in the order of the feature tree, level by level, so the file is the same in every run. */
class DecisionOrderTest {

    private static final String MODEL = """
            features
                Car
                    mandatory
                        Engine
                            alternative
                                Petrol
                                Electric
                    optional
                        Radio {price 200}
                            or
                                Bluetooth
                                USB
                        Towbar
            constraints
                Towbar => Petrol
            """;

    @ParameterizedTest
    @CsvSource({
        "ONE_WAY, Engine Radio Towbar Radio*",
        "ROUNDTRIP, Car# Engine# Engine* Radio Towbar Radio* Radio#price#Attribute"
    })
    void orderOfTheFeatureTree(STRATEGY strategy, String expected) throws Exception {
        DoplerPluginImpl plugin = new DoplerPluginImpl();
        Dopler model = plugin.getTransformer().transform(new UVLModelFactory().parse(MODEL), "Test", strategy, false);
        String ids = String.join(
                " ",
                plugin.getSerializer()
                        .serialize(model)
                        .lines()
                        .skip(1)
                        .map(line -> line.substring(0, line.indexOf(';')))
                        .toList());
        Assertions.assertEquals(expected, ids);
    }
}

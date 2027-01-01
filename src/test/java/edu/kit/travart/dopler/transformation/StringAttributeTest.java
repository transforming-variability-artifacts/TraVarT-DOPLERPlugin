package edu.kit.travart.dopler.transformation;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A string attribute has the same value after the way from UVL to DOPLER and back. */
class StringAttributeTest {

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    @ParameterizedTest
    @ValueSource(
            strings = {
                "two words",
                "a/b, c: d!",
                "a.b",
                "a = b",
                "a ( b",
                "a ) b",
                "a; b",
                "a { b",
                "a } b",
                "a ? b",
                "a | b",
                "a \"b\" c"
            })
    void valueIsKept(String value) throws Exception {
        String uvl = """
                features
                    Car
                        optional
                            Radio {description '%s'}
                """.formatted(value);
        Dopler decisionModel =
                plugin.getTransformer().transform(new UVLModelFactory().parse(uvl), "Car", STRATEGY.ROUNDTRIP, false);
        Assertions.assertEquals(
                "if (Radio) {Radio#description#Attribute = '%s';}".formatted(value),
                table(decisionModel).get("Radio")[5]);
        String csv = plugin.getSerializer().serialize(decisionModel);
        FeatureModel back = plugin.getTransformer()
                .transform(
                        plugin.getDeserializer().deserialize(csv, new CsvFormat()), "Car", STRATEGY.ROUNDTRIP, false);
        Assertions.assertEquals(
                value,
                back.getFeatureMap()
                        .get("Radio")
                        .getAttributes()
                        .get("description")
                        .getValue());
    }

    private Map<String, String[]> table(Dopler model) throws Exception {
        return Arrays.stream(plugin.getPrinter().toTable(model)).collect(Collectors.toMap(row -> row[0], row -> row));
    }
}

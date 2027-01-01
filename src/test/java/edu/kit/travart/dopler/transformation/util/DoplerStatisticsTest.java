package edu.kit.travart.dopler.transformation.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.common.IPlugin;
import at.jku.cps.travart.core.io.UVLDeserializer;
import at.jku.cps.travart.core.io.UVLSerializer;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.Test;

class DoplerStatisticsTest {

    /** Three decisions, one of them with three options. The second rule is stored at two decisions. */
    private static final String MODEL = """
            ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if
            Color;Which Color?;Enumeration;Red | Blue | Green;1:1;;true
            Radio;Radio?;Boolean;false | true;;"if (Radio) {Color = Red;}if (!Radio) {Speaker = false;}";true
            Speaker;Speaker?;Boolean;false | true;;"if (!Radio) {Speaker = false;}";Radio
            """;

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();
    private final DoplerStatistics statistics = DoplerStatistics.getInstance();

    private Dopler read(String model) throws Exception {
        return plugin.getDeserializer().deserialize(model, new CsvFormat());
    }

    @Test
    void countsEveryOptionAsElement() throws Exception {
        assertEquals(5, statistics.getVariabilityElementsCount(read(MODEL)));
    }

    @Test
    void countsRuleOfSeveralDecisionsOnce() throws Exception {
        assertEquals(2, statistics.getConstraintsCount(read(MODEL)));
    }

    @Test
    void writingAndReadingKeepsTheNumbers() throws Exception {
        String uvl = """
                features
                    Root
                        optional
                            A
                            B
                            C
                            D
                constraints
                    A & B => C
                    A | B | D
                    C => !D
                """;
        Dopler model = plugin.getTransformer()
                .transform(
                        new UVLDeserializer().deserialize(uvl, UVLSerializer.UVL_FORMAT),
                        "Test",
                        IModelTransformer.STRATEGY.ONE_WAY,
                        false);
        assertEquals(3, statistics.getConstraintsCount(model));

        Dopler reread = read(plugin.getSerializer().serialize(model));
        assertEquals(3, statistics.getConstraintsCount(reread));
        assertEquals(statistics.getVariabilityElementsCount(model), statistics.getVariabilityElementsCount(reread));
    }

    @Test
    void logsAllStatistics() throws Exception {
        Map<String, String> values = new HashMap<>();
        Logger logger = (Logger) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {Logger.class}, (proxy, method, args) -> {
                    values.put(((String) args[0]).replace(": {}", ""), String.valueOf(args[1]));
                    return null;
                });
        statistics.logModelStatistics(logger, read(MODEL));
        assertEquals("3", values.get("#Decisions"));
        assertEquals("2", values.get("#Boolean decisions"));
        assertEquals("1", values.get("#Enumeration decisions"));
        assertEquals("2", values.get("#Constraints"));
    }
}

package edu.kit.travart.dopler.transformation;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Another plugin can use the feature model directly, without writing and reading it. So all links have to be right. */
class ModelLinksTest {

    private static final String MODEL = """
            ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if
            Towbar;?;Boolean;true | false;;"if (Towbar) {Engine = Petrol;}";true
            Radio;?;Boolean;true | false;;;true
            Radio*;?;Enumeration;USB | Bluetooth;1:2;;Radio
            Engine;?;Enumeration;Petrol | Electric | Diesel;1:1;;true
            Range;?;Double;;;;Engine.Electric
            """;

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void parentsAndFeatureMap(STRATEGY strategy) throws Exception {
        Dopler decisionModel = plugin.getDeserializer().deserialize(MODEL, new CsvFormat());
        FeatureModel model = plugin.getTransformer().transform(decisionModel, "Car", strategy, false);

        Assertions.assertNull(model.getRootFeature().getParentGroup());
        Map<String, Feature> features = new HashMap<>();
        checkFeature(model.getRootFeature(), features);
        Assertions.assertEquals(features.keySet(), model.getFeatureMap().keySet());
        features.forEach((name, feature) ->
                Assertions.assertSame(feature, model.getFeatureMap().get(name)));
    }

    private static void checkFeature(Feature feature, Map<String, Feature> features) {
        features.put(feature.getFeatureName(), feature);
        for (Group group : feature.getChildren()) {
            Assertions.assertSame(feature, group.getParentFeature(), () -> "below " + feature.getFeatureName());
            for (Feature child : group.getFeatures()) {
                Assertions.assertSame(group, child.getParentGroup(), child::getFeatureName);
                checkFeature(child, features);
            }
        }
    }
}

package edu.kit.travart.dopler.transformation.util;

import at.jku.cps.travart.core.common.IStatistics;
import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.basic.Rule;
import edu.kit.dopler.model.decisions.Decision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import java.util.stream.Collectors;
import org.apache.logging.log4j.Logger;

/** Counts the elements and the rules of a decision model. */
public class DoplerStatistics implements IStatistics<Dopler> {

    private static DoplerStatistics instance;

    private DoplerStatistics() {}

    /** Returns the only object of this class. */
    public static DoplerStatistics getInstance() {
        if (instance == null) {
            instance = new DoplerStatistics();
        }
        return instance;
    }

    @Override
    public int getVariabilityElementsCount(Dopler model) {
        // TODO Is is the right way to calculate size for DOPLER decision models?
        // Previously: Only #decisions + #assets
        // Try to calculate the number of branches
        return model.getDecisions().stream()
                        .mapToInt(e -> {
                            if (e instanceof EnumerationDecision) {
                                return ((EnumerationDecision) e)
                                        .getEnumeration()
                                        .getEnumerationLiterals()
                                        .size();
                            } else {
                                return 1;
                            }
                        })
                        .sum()
                + model.getAssets().size();
    }

    /**
     * Counts the rules. A rule that is stored at several decisions counts once. Visibility conditions are not
     * counted, because they describe the hierarchy of the decisions, like the tree of a feature model.
     */
    @Override
    public int getConstraintsCount(Dopler model) {
        return (int) model.getDecisions().stream()
                .flatMap(decision -> decision.getRules().stream())
                .map(DoplerStatistics::toText)
                .distinct()
                .count();
    }

    /** Rules have no equals method, and a model that was read from a file has one object per decision and rule. */
    private static String toText(Rule rule) {
        return rule.getCondition() + " -> "
                + rule.getActions().stream().map(Object::toString).sorted().collect(Collectors.joining(", "));
    }

    @Override
    public void logModelStatistics(Logger logger, Dopler model) {
        logger.info("#Decisions: {}", model.getDecisions().size());
        for (Decision.DecisionType type : Decision.DecisionType.values()) {
            logger.info(
                    "#" + type + " decisions: {}",
                    model.getDecisions().stream()
                            .filter(decision -> type == decision.getDecisionType())
                            .count());
        }
        logger.info("#Assets: {}", model.getAssets().size());
        logger.info("#Elements (options of enumerations counted one by one): {}", getVariabilityElementsCount(model));
        logger.info("#Constraints: {}", getConstraintsCount(model));
    }
}

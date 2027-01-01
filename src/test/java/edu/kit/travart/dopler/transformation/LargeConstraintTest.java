/*******************************************************************************
 * SPDX-License-Identifier: MPL-2.0
 * <p>
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 * <p>
 * Contributors:
 *    @author Kevin Feichtinger
 * <p>
 * Copyright 2027 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.transformation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The DNF of these constraints does not fit into the memory. */
@Timeout(60)
class LargeConstraintTest {

    private static final Path ATTRIBUTE_CONSTRAINTS =
            Path.of("src/test/resources/oneway/feature/to/decision/ll3/AttributeConstraints.csv");

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    /** One of the constraints has a DNF with about 49 billion conjunctions. */
    @Test
    void wayBackWithNumbers() throws Exception {
        String csv = Files.readString(ATTRIBUTE_CONSTRAINTS);
        Dopler original = plugin.getDeserializer().deserialize(csv, new CsvFormat());
        String uvl = plugin.getTransformer()
                .transform(original, "Car", STRATEGY.ONE_WAY, false)
                .toString();
        assertTrue(toDopler(uvl, STRATEGY.ONE_WAY).contains("\nA;How much A?;Double;"));
    }

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void brackets(STRATEGY strategy) throws Exception {
        String features = IntStream.range(0, 50)
                .mapToObj(i -> "\n\t\t\tA" + i + "\n\t\t\tB" + i)
                .collect(Collectors.joining());
        String brackets = IntStream.range(0, 50)
                .mapToObj(i -> "(A" + i + " | B" + i + ")")
                .collect(Collectors.joining(" & "));
        String uvl = "features\n\tCar\n\t\toptional\n\t\t\tX" + features + "\nconstraints\n\tX => " + brackets + "\n";
        String csv = toDopler(uvl, strategy);
        String row =
                csv.lines().filter(line -> line.startsWith("X;")).findFirst().orElseThrow();
        assertEquals(50, row.split("if \\(").length - 1, row);
    }

    /** The condition has the structure of the constraint. */
    @Test
    void conditionWithNumbers() throws Exception {
        String csv = toDopler("""
                features
                    Car
                        optional
                            X
                            A
                            Real N
                constraints
                    X => N > 3 & (N < 10 | A)
                """, STRATEGY.ONE_WAY);
        assertTrue(csv.contains("if (!(!X || ((N > 3.0) && ((N < 10.0) || A)))) {A = true;A = false;}"), csv);
    }

    private String toDopler(String uvl, STRATEGY strategy) throws Exception {
        return plugin.getSerializer()
                .serialize(plugin.getTransformer().transform(new UVLModelFactory().parse(uvl), "Car", strategy, false));
    }
}

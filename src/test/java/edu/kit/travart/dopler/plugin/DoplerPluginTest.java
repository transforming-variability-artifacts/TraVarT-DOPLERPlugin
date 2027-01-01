/*******************************************************************************
 * SPDX-License-Identifier: MPL-2.0
 * <p>
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 * <p>
 * Contributors:
 *    @author Yannick Kraml
 *    @author Kevin Feichtinger
 * <p>
 * Copyright 2024 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.plugin;

import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.common.IPlugin;
import at.jku.cps.travart.core.common.IPrettyPrinter;
import at.jku.cps.travart.core.common.ISerializer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.TestUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class DoplerPluginTest {

    private static final Path TEST_DATA_PATH = Paths.get("src", "test", "resources", "plugin");

    private final IPlugin<Dopler> doplerPlugin = new DoplerPluginImpl();
    private final ISerializer<Dopler> serializer = doplerPlugin.getSerializer();
    private final IDeserializer<Dopler> deserializer = doplerPlugin.getDeserializer();
    private final IPrettyPrinter<Dopler> printer = doplerPlugin.getPrinter();

    private static Stream<Arguments> dataSourceMethod() throws IOException {
        List<Path> paths;
        try (Stream<Path> filePaths = Files.walk(TEST_DATA_PATH)) {
            paths = filePaths.toList();
        }

        return paths.stream().filter(path -> path.toString().endsWith(".csv")).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dataSourceMethod")
    void testSerialising(Path pathOfModel) throws Exception {
        String doplerModelAsString = Files.readString(pathOfModel);
        Dopler dopler = deserializer.deserialize(doplerModelAsString, new CsvFormat());
        String serialisedModel = serializer.serialize(dopler);
        Dopler deserializesModel = deserializer.deserialize(serialisedModel, new CsvFormat());
        String deserilisedModelAsString = printer.toText(deserializesModel);
        Assertions.assertEquals(
                TestUtils.sortDecisionModel(doplerModelAsString),
                TestUtils.sortDecisionModel(deserilisedModelAsString));
    }

    @Test
    void pluginHasStatistics() throws NotSupportedVariabilityTypeException {
        Dopler model = deserializer.deserialize("""
                ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if
                A;?;String;;;;true
                B;?;Double;;;;true
                """, new CsvFormat());
        Assertions.assertEquals(2, doplerPlugin.getStatistics().getVariabilityElementsCount(model));
    }

    @Test
    void testTablePrinting() throws NotSupportedVariabilityTypeException {
        String modelAsString = """
                ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if
                A;?;String;;;;true
                B;?;Double;;;;true
                C;?;Boolean;true | false;;;true
                D;?;Enumeration;X | Y | Z;1:4;;true""";

        Dopler model = deserializer.deserialize(modelAsString, new CsvFormat());

        String[][] table = printer.toTable(model);
        Arrays.sort(table, Comparator.comparing(row -> row[0]));

        Assertions.assertArrayEquals(new String[] {"A", "?", "String", "", "", "", "true"}, table[0]);
        Assertions.assertArrayEquals(new String[] {"B", "?", "Double", "", "", "", "true"}, table[1]);
        Assertions.assertArrayEquals(new String[] {"C", "?", "Boolean", "false | true", "", "", "true"}, table[2]);
        Assertions.assertArrayEquals(new String[] {"D", "?", "Enumeration", "X | Y | Z", "1:4", "", "true"}, table[3]);
    }
}

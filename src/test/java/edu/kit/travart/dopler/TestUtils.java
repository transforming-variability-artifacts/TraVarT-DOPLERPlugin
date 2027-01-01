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
package edu.kit.travart.dopler;

import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** This class contains some utility methods for the tests */
public final class TestUtils {

    private static final Pattern NEW_LINE_PATTERN = Pattern.compile("(\\\\r)?\\\\n");
    private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT
            .builder()
            .setDelimiter(';')
            .setHeader()
            .setSkipHeaderRecord(true)
            .get();
    private static final String ENUM_SEPARATOR = " | ";

    private TestUtils() {}

    /**
     * Sorts the given decision model
     *
     * @param model Model to sort
     *
     * @return Sorted model
     *
     * @throws IOException Gets thrown, if the model could not be transformed into the CSV format
     */
    public static String sortDecisionModel(String model) throws IOException {
        // Sometimes \r is used as line separator
        String sanitisedModel = NEW_LINE_PATTERN.matcher(model).replaceAll(System.lineSeparator());
        CSVParser parser = CSV_FORMAT.parse(new StringReader(sanitisedModel));

        List<CSVRecord> records = parser.getRecords();
        records.sort(Comparator.comparing(o -> o.get(0)));

        List<String> lines = new ArrayList<>();
        for (CSVRecord csvRecord : records) {
            List<String> line = new ArrayList<>();
            List<String> temp2 = csvRecord.stream().toList();
            for (String value : temp2) {

                // Sort enum values
                String newValue = value;
                if (value.contains(ENUM_SEPARATOR)) {
                    String[] enums = value.split(Pattern.quote(ENUM_SEPARATOR));
                    Arrays.sort(enums);
                    newValue = String.join(ENUM_SEPARATOR, enums);
                }

                if (newValue.contains(";") && !newValue.startsWith("\"")) {
                    line.add("\"" + newValue.replace(System.lineSeparator(), "") + "\"");
                } else {
                    line.add(newValue.replace(System.lineSeparator(), ""));
                }
            }

            lines.add(String.join(";", line));
        }

        lines.addFirst(String.join(";", stringArray()));
        return String.join(System.lineSeparator(), lines);
    }

    /**
     * Writes a feature model in one line, without the properties of the original decisions.
     *
     * @param model {@link FeatureModel} to write. The properties are removed from it
     *
     * @return the model with one space between all words
     */
    public static String toLineWithoutMetadata(FeatureModel model) {
        for (Feature feature : model.getFeatureMap().values()) {
            for (DecisionProperty property : DecisionProperty.values()) {
                feature.getAttributes().remove(property.getAttributeName());
            }
        }
        return model.toString().replaceAll("\\s+", " ").trim();
    }

    private static String[] stringArray() {
        return Arrays.stream(CsvHeader.values()).map(CsvHeader::toString).toArray(String[]::new);
    }

    private enum CsvHeader {
        ID("ID"),
        QUESTION("Question"),
        TYPE("Type"),
        RANGE("Range"),
        CARDINALITY("Cardinality"),
        RULES("Constraint/Rule"),
        VISIBLITY("Visible/relevant if");

        private final String header;

        CsvHeader(String header) {
            this.header = header;
        }

        @Override
        public String toString() {
            return header;
        }
    }
}
